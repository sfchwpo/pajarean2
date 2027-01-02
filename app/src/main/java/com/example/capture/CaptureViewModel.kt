package com.example.capture

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.geo.UtmConverter
import com.example.data.local.CaptureWithDetails
import com.example.data.local.CoordSource
import com.example.data.location.BestFixLocator
import com.example.data.media.CaptureExifMetadata
import com.example.data.media.MediaStoreHelper
import com.example.data.media.SavedMediaResult
import com.example.data.repository.BirdSurveyRepository
import com.example.data.repository.BoxDraft
import com.example.data.settings.SettingsProvider
import com.example.data.settings.SurveySettings
import com.example.detection.BirdDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface CapturePhase {
    data object Camera : CapturePhase
    data class Processing(val message: String) : CapturePhase
    data class Review(val captureId: Long) : CapturePhase
}

/** Half-size (normalized, of the shorter edge) for boxes added with a long-press. */
private const val MANUAL_BOX_FRACTION = 0.04f

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModel(
    private val app: Application,
    private val repository: BirdSurveyRepository,
    private val settingsProvider: SettingsProvider,
    private val mediaStoreHelper: MediaStoreHelper,
    private val detector: BirdDetector,
    val locator: BestFixLocator
) : ViewModel() {

    val settings: StateFlow<SurveySettings> = settingsProvider.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SurveySettings())

    private val _phase = MutableStateFlow<CapturePhase>(CapturePhase.Camera)
    val phase: StateFlow<CapturePhase> = _phase.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _pointCode = MutableStateFlow<String?>(null) // null until initialised from settings
    val pointCode: StateFlow<String?> = _pointCode.asStateFlow()

    private val _reviewBitmap = MutableStateFlow<Bitmap?>(null)
    val reviewBitmap: StateFlow<Bitmap?> = _reviewBitmap.asStateFlow()

    private var original: SavedMediaResult? = null
    private var saving = false
    private var pointCodeJob: Job? = null

    val capture: StateFlow<CaptureWithDetails?> = _phase
        .flatMapLatest { p -> if (p is CapturePhase.Review) repository.observeCapture(p.captureId) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            _pointCode.value = settingsProvider.settingsFlow.first().stickyPointCode
        }
    }

    fun reportError(msg: String) { _message.value = msg }

    fun clearMessage() { _message.value = null }

    fun onPointCodeChange(value: String) {
        _pointCode.value = value
        pointCodeJob?.cancel()
        pointCodeJob = viewModelScope.launch { settingsProvider.setStickyPointCode(value) }
    }

    /** Camera shutter: JPEG bytes + CameraX rotation. The original is persisted before anything else. */
    fun onShutter(jpegBytes: ByteArray, rotationDegrees: Int) {
        if (_phase.value !is CapturePhase.Camera) return
        val point = _pointCode.value.orEmpty()
        val fix = locator.currentBest()
        val now = System.currentTimeMillis()
        _phase.value = CapturePhase.Processing("Guardando original…")
        viewModelScope.launch {
            try {
                val saved = mediaStoreHelper.saveOriginalBytes(
                    withOrientation(jpegBytes, rotationDegrees), point, now
                )
                processSaved(saved, point, fix, now)
            } catch (e: Throwable) {
                fail(e)
            }
        }
    }

    /** Photo Picker result (no storage permission needed). */
    fun onGalleryPicked(uri: Uri) {
        if (_phase.value !is CapturePhase.Camera) return
        val point = _pointCode.value.orEmpty()
        val fix = locator.currentBest()
        val now = System.currentTimeMillis()
        _phase.value = CapturePhase.Processing("Guardando original…")
        viewModelScope.launch {
            try {
                val saved = mediaStoreHelper.saveOriginalFromUri(uri, point, now)
                processSaved(saved, point, fix, now)
            } catch (e: Throwable) {
                fail(e)
            }
        }
    }

    private suspend fun processSaved(
        saved: SavedMediaResult,
        point: String,
        fix: com.example.data.location.GpsFix?,
        now: Long
    ) {
        original = saved
        _phase.value = CapturePhase.Processing("Detectando aves…")
        val bitmap = withContext(Dispatchers.IO) { UprightBitmap.load(saved.internalFile) }
        val s = settings.value
        val boxes = try {
            detector.detect(bitmap, s.detectionSensitivity.confidenceThreshold)
        } catch (e: Throwable) {
            _message.value = "Detección no disponible; agregue las aves manualmente"
            emptyList()
        }
        val zone = fix?.let { UtmConverter.fromWgs84(it.latitude, it.longitude, s.utmZoneMode).zoneLabel }
        val id = repository.createDraftCapture(
            pointCode = point,
            originalPath = saved.internalFile.absolutePath,
            originalUri = saved.mediaStoreUri?.toString(),
            imageWidth = bitmap.width,
            imageHeight = bitmap.height,
            latitude = fix?.latitude,
            longitude = fix?.longitude,
            gpsAccuracyMeters = fix?.accuracyMeters,
            coordSource = if (fix != null) CoordSource.GPS else CoordSource.NONE,
            utmZone = zone ?: "19H",
            detectedBoxes = boxes,
            createdAtMillis = now
        )
        _reviewBitmap.value = bitmap
        _phase.value = CapturePhase.Review(id)
    }

    private fun fail(e: Throwable) {
        _message.value = "Error: ${e.message ?: e::class.java.simpleName}"
        _phase.value = CapturePhase.Camera
    }

    fun deleteBox(boxId: Long) = viewModelScope.launch { repository.softDeleteBox(boxId) }

    fun addBoxAt(xNorm: Float, yNorm: Float) {
        val review = _phase.value as? CapturePhase.Review ?: return
        val bmp = _reviewBitmap.value ?: return
        val detail = capture.value ?: return
        val groupId = detail.groups.minByOrNull { it.sortOrder }?.id
        // Fixed-size square (in pixels) centred on the press, expressed in normalized coordinates.
        val half = MANUAL_BOX_FRACTION * minOf(bmp.width, bmp.height)
        val hx = half / bmp.width
        val hy = half / bmp.height
        val cx = xNorm.coerceIn(hx, 1f - hx)
        val cy = yNorm.coerceIn(hy, 1f - hy)
        viewModelScope.launch {
            repository.addManualBox(review.captureId, groupId, BoxDraft(cx - hx, cy - hy, cx + hx, cy + hy, 1f, true))
        }
    }

    /** Blank clears the manual override (falls back to the box count). */
    fun setManualTotal(text: String) {
        val review = _phase.value as? CapturePhase.Review ?: return
        val n = text.filter { it.isDigit() }.take(6).toIntOrNull()
        viewModelScope.launch { repository.updateManualCount(review.captureId, n) }
    }

    /** +1 / -1 on the shown total (stored as the manual override; never below 0). */
    fun adjustTotal(delta: Int) {
        val review = _phase.value as? CapturePhase.Review ?: return
        val current = capture.value?.effectiveTotal ?: return
        viewModelScope.launch { repository.updateManualCount(review.captureId, (current + delta).coerceIn(0, 999_999)) }
    }

    fun discardReview() {
        // The draft stays in the database (auto-saved); just go back to the camera.
        _reviewBitmap.value = null
        _phase.value = CapturePhase.Camera
    }

    fun saveStamped() {
        val review = _phase.value as? CapturePhase.Review ?: return
        val detail = capture.value ?: return
        val photo = _reviewBitmap.value ?: return
        if (saving) return
        saving = true
        val s = settings.value
        _phase.value = CapturePhase.Processing("Generando imagen con sello…")
        viewModelScope.launch {
            try {
                val c = detail.capture
                val info = StampInfo(
                    capturedAtMillis = c.createdAtMillis,
                    pointCode = c.pointCode,
                    latitude = c.latitude,
                    longitude = c.longitude,
                    accuracyMeters = c.gpsAccuracyMeters,
                    total = detail.effectiveTotal,
                    showCoordinates = s.showCoordinatesInStamp,
                    coordinateFormat = s.coordinateFormat,
                    utmZoneMode = s.utmZoneMode,
                    boxes = detail.activeBoxes.map { StampBox(it.leftNorm, it.topNorm, it.rightNorm, it.bottomNorm) },
                    drawBoxes = s.drawBoxesOnStamp
                )
                val stamped = withContext(Dispatchers.Default) { StampRenderer.render(photo, info) }
                val result = try {
                    mediaStoreHelper.saveStampedBitmap(
                        bitmap = stamped,
                        pointCode = c.pointCode,
                        metadata = CaptureExifMetadata(
                            capturedAtMillis = c.createdAtMillis,
                            latitude = c.latitude,
                            longitude = c.longitude,
                            pointCode = c.pointCode,
                            totalCount = detail.effectiveTotal
                        ),
                        jpegQuality = s.jpegQuality
                    )
                } finally {
                    stamped.recycle()
                }
                repository.finalizeCapture(
                    captureId = review.captureId,
                    stampedPath = result.internalFile.absolutePath,
                    stampedUri = result.mediaStoreUri?.toString()
                )
                _message.value = "Captura guardada: Aves ${detail.effectiveTotal}"
                _reviewBitmap.value = null
                _phase.value = CapturePhase.Camera
            } catch (e: Throwable) {
                _message.value = "Error al guardar: ${e.message ?: e::class.java.simpleName}"
                _phase.value = review
            } finally {
                saving = false
            }
        }
    }

    /** Writes the CameraX rotation into the JPEG's EXIF orientation so every consumer sees it upright. */
    private suspend fun withOrientation(bytes: ByteArray, rotationDegrees: Int): ByteArray =
        withContext(Dispatchers.IO) {
            val tmp = File.createTempFile("shutter", ".jpg", app.cacheDir)
            try {
                tmp.writeBytes(bytes)
                val orientation = when (((rotationDegrees % 360) + 360) % 360) {
                    90 -> ExifInterface.ORIENTATION_ROTATE_90
                    180 -> ExifInterface.ORIENTATION_ROTATE_180
                    270 -> ExifInterface.ORIENTATION_ROTATE_270
                    else -> ExifInterface.ORIENTATION_NORMAL
                }
                val exif = ExifInterface(tmp.absolutePath)
                exif.setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                exif.saveAttributes()
                tmp.readBytes()
            } catch (e: Throwable) {
                bytes
            } finally {
                tmp.delete()
            }
        }

    override fun onCleared() {
        locator.stop()
    }

    class Factory(private val app: Application, private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CaptureViewModel(
            app, container.repository, container.settingsProvider, container.mediaStoreHelper,
            container.birdDetector, container.locator
        ) as T
    }
}
