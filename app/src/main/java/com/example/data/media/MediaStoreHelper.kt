package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.ExifInterface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

data class SavedMediaResult(
    val internalFile: File,
    val mediaStoreUri: Uri?,
    val displayName: String,
    val relativeFolder: String
)

data class CaptureExifMetadata(
    val capturedAtMillis: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val pointCode: String = "",
    val speciesSummary: String = "",
    val totalCount: Int = 0
)

/**
 * Android Scoped Storage MediaStore helper + internal draft durability manager.
 * - Zero READ_EXTERNAL_STORAGE / READ_MEDIA_IMAGES permissions required.
 * - Writes untouched originals to Pictures/AvesCount/Originals
 * - Writes stamped JPEGs (with EXIF metadata) to Pictures/AvesCount/Stamped
 * - Keeps durable app-private copies for instant draft auto-save and regeneration on edit.
 */
class MediaStoreHelper(private val context: Context) {

    val originalsRelativePath: String = "${Environment.DIRECTORY_PICTURES}/$APP_FOLDER/$ORIGINALS_SUBFOLDER"
    val stampedRelativePath: String = "${Environment.DIRECTORY_PICTURES}/$APP_FOLDER/$STAMPED_SUBFOLDER"

    val internalOriginalsDir: File
        get() = File(context.filesDir, "captures/originals").apply { mkdirs() }

    val internalStampedDir: File
        get() = File(context.filesDir, "captures/stamped").apply { mkdirs() }

    val internalExportsDir: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    fun buildFileName(prefix: String, pointCode: String, timestampMillis: Long): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date(timestampMillis))
        val safePoint = pointCode
            .trim()
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .trim('_')
            .take(24)
        return if (safePoint.isNotEmpty()) {
            "${prefix}_${safePoint}_${stamp}.jpg"
        } else {
            "${prefix}_${stamp}.jpg"
        }
    }

    /**
     * Immediately copies raw bytes from CameraX or Photo Picker URI into app-private draft storage
     * and optionally mirrors the untouched original into Pictures/AvesCount/Originals via MediaStore.
     */
    suspend fun saveOriginalFromUri(
        sourceUri: Uri,
        pointCode: String,
        timestampMillis: Long = System.currentTimeMillis(),
        exportToGallery: Boolean = true
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val displayName = buildFileName("ORIG", pointCode, timestampMillis)
        val internalFile = File(internalOriginalsDir, displayName)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            copyStreamToFile(input, internalFile)
        } ?: error("Unable to open image stream for URI: $sourceUri")

        val mediaUri = if (exportToGallery) {
            publishJpegToMediaStore(internalFile, displayName, originalsRelativePath, ORIGINALS_SUBFOLDER)
        } else {
            null
        }
        SavedMediaResult(internalFile, mediaUri, displayName, originalsRelativePath)
    }

    /**
     * Persists raw JPEG bytes directly (e.g. from shutter callback) without re-encoding.
     */
    suspend fun saveOriginalBytes(
        jpegBytes: ByteArray,
        pointCode: String,
        timestampMillis: Long = System.currentTimeMillis(),
        exportToGallery: Boolean = true
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val displayName = buildFileName("ORIG", pointCode, timestampMillis)
        val internalFile = File(internalOriginalsDir, displayName)
        FileOutputStream(internalFile).use { it.write(jpegBytes) }

        val mediaUri = if (exportToGallery) {
            publishJpegToMediaStore(internalFile, displayName, originalsRelativePath, ORIGINALS_SUBFOLDER)
        } else {
            null
        }
        SavedMediaResult(internalFile, mediaUri, displayName, originalsRelativePath)
    }

    /**
     * Saves a stamped Bitmap at full resolution (default 92% JPEG), embeds EXIF metadata into the
     * seekable local file first, then atomically commits it into Pictures/AvesCount/Stamped.
     */
    suspend fun saveStampedBitmap(
        bitmap: Bitmap,
        pointCode: String,
        metadata: CaptureExifMetadata,
        jpegQuality: Int = 92
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val displayName = buildFileName("STAMP", pointCode, metadata.capturedAtMillis)
        val internalFile = File(internalStampedDir, displayName)

        FileOutputStream(internalFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(70, 100), out)
        }
        writeExifMetadata(internalFile, metadata)

        val mediaUri = publishJpegToMediaStore(
            sourceFile = internalFile,
            displayName = displayName,
            relativePath = stampedRelativePath,
            legacySubfolder = STAMPED_SUBFOLDER
        )
        SavedMediaResult(internalFile, mediaUri, displayName, stampedRelativePath)
    }

    /**
     * Writes EXIF DateTime, optional WGS84 GPS tags, and survey summary comment into a local JPEG file.
     */
    fun writeExifMetadata(jpegFile: File, metadata: CaptureExifMetadata) {
        if (!jpegFile.exists()) return
        val exif = ExifInterface(jpegFile.absolutePath)
        val exifDate = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.ROOT)
            .format(Date(metadata.capturedAtMillis))
        exif.setAttribute(ExifInterface.TAG_DATETIME, exifDate)
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifDate)
        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, exifDate)

        if (metadata.latitude != null && metadata.longitude != null) {
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, decimalToExifDms(metadata.latitude))
            exif.setAttribute(
                ExifInterface.TAG_GPS_LATITUDE_REF,
                if (metadata.latitude >= 0.0) "N" else "S"
            )
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, decimalToExifDms(metadata.longitude))
            exif.setAttribute(
                ExifInterface.TAG_GPS_LONGITUDE_REF,
                if (metadata.longitude >= 0.0) "E" else "W"
            )
        }

        val description = buildString {
            append("AvesCount")
            if (metadata.pointCode.isNotBlank()) append(" | Punto ${metadata.pointCode}")
            append(" | Total: ${metadata.totalCount}")
            if (metadata.speciesSummary.isNotBlank()) append(" | ${metadata.speciesSummary}")
        }
        exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, description)
        exif.setAttribute(ExifInterface.TAG_USER_COMMENT, description)
        exif.saveAttributes()
    }

    /**
     * Writes CSV content into app-private exports/ and returns a shareable FileProvider Intent.
     */
    suspend fun createCsvShareIntent(
        csvContent: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): Intent = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date(timestampMillis))
        val csvFile = File(internalExportsDir, "avescount_survey_$stamp.csv")
        csvFile.writeText(csvContent, Charsets.UTF_8)

        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, csvFile)

        Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "AvesCount Survey Export ($stamp)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Publishes a local JPEG file into MediaStore Pictures/AvesCount/<subfolder>.
     * Uses IS_PENDING atomic commit on Android 10+ (API 29+) and public dir + scanner on API 24–28.
     */
    private fun publishJpegToMediaStore(
        sourceFile: File,
        displayName: String,
        relativePath: String,
        legacySubfolder: String
    ): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Failed to open MediaStore output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri
            } catch (_: Exception) {
                resolver.delete(uri, null, null)
                null
            }
        } else {
            @Suppress("DEPRECATION")
            val targetDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "$APP_FOLDER/$legacySubfolder"
            )
            runCatching {
                targetDir.mkdirs()
                val dest = File(targetDir, displayName)
                sourceFile.copyTo(dest, overwrite = true)
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(dest.absolutePath),
                    arrayOf("image/jpeg"),
                    null
                )
                Uri.fromFile(dest)
            }.getOrNull()
        }
    }

    private fun copyStreamToFile(input: InputStream, dest: File) {
        dest.parentFile?.mkdirs()
        FileOutputStream(dest).use { out -> input.copyTo(out) }
    }

    companion object {
        const val APP_FOLDER = "AvesCount"
        const val ORIGINALS_SUBFOLDER = "Originals"
        const val STAMPED_SUBFOLDER = "Stamped"

        fun decimalToExifDms(decimal: Double): String {
            val absVal = abs(decimal)
            val degrees = floor(absVal).toLong()
            val minutesFloat = (absVal - degrees) * 60.0
            val minutes = floor(minutesFloat).toLong()
            val secondsScaled = ((minutesFloat - minutes) * 60.0 * 10000.0).toLong()
            return "$degrees/1,$minutes/1,$secondsScaled/10000"
        }
    }
}
