package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AvesCountDatabase
import com.example.data.local.BirdSurveyDao
import com.example.data.local.CaptureEntity
import com.example.data.local.CaptureStatus
import com.example.data.local.CaptureWithDetails
import com.example.data.local.CoordSource
import com.example.data.local.DEFAULT_GROUP_PREFIX
import com.example.data.local.DetectionBoxEntity
import com.example.data.local.RecentSpeciesEntity
import com.example.data.local.SpeciesCatalog
import com.example.data.local.SpeciesCatalogEntry
import com.example.data.local.SpeciesGroupEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BoxDraft(
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val confidence: Float = 1.0f,
    val isManual: Boolean = false
)

/**
 * Single source of truth for offline bird survey SQLite data.
 * Enforces auto-save drafts, manual override priority, "Sin asignar" balancing,
 * empty-group pruning & default renumbering, and CSV export formatting.
 */
class BirdSurveyRepository(
    private val database: AvesCountDatabase?,
    private val dao: BirdSurveyDao,
    private val speciesCatalog: SpeciesCatalog
) {
    val allCaptures: Flow<List<CaptureWithDetails>> = dao.observeAllCapturesWithDetails()
    val totalCaptureCount: Flow<Int> = dao.observeTotalCaptureCount()
    val draftCount: Flow<Int> = dao.observeDraftCount()
    val activeBoxCount: Flow<Int> = dao.observeActiveBoxCount()
    val recentSpecies: Flow<List<RecentSpeciesEntity>> = dao.observeRecentSpecies(limit = 12)

    fun observeCapture(captureId: Long): Flow<CaptureWithDetails?> =
        dao.observeCaptureWithDetails(captureId)

    fun observeSpeciesSearch(query: String): Flow<List<SpeciesCatalogEntry>> =
        recentSpecies.combine(kotlinx.coroutines.flow.flowOf(query)) { recents, q ->
            speciesCatalog.search(
                query = q,
                recentNames = recents.map { it.commonName }
            )
        }

    fun searchSpeciesSync(query: String, recentNames: List<String> = emptyList()): List<SpeciesCatalogEntry> =
        speciesCatalog.search(query, recentNames)

    val catalogSize: Int get() = speciesCatalog.size

    private suspend fun <T> runAtomic(block: suspend () -> T): T {
        return if (database != null) {
            database.withTransaction { block() }
        } else {
            block()
        }
    }

    /**
     * Auto-save capture immediately on shutter press (status = DRAFT) with default group "Especie 1".
     */
    suspend fun createDraftCapture(
        pointCode: String,
        originalPath: String,
        originalUri: String? = null,
        imageWidth: Int = 0,
        imageHeight: Int = 0,
        latitude: Double? = null,
        longitude: Double? = null,
        gpsAccuracyMeters: Float? = null,
        coordSource: CoordSource = if (latitude != null && longitude != null) CoordSource.GPS else CoordSource.NONE,
        utmZone: String = "19H",
        detectedBoxes: List<BoxDraft> = emptyList(),
        notes: String = "",
        createdAtMillis: Long = System.currentTimeMillis()
    ): Long = runAtomic {
        val captureId = dao.insertCapture(
            CaptureEntity(
                createdAtMillis = createdAtMillis,
                updatedAtMillis = createdAtMillis,
                pointCode = pointCode.trim(),
                status = CaptureStatus.DRAFT.dbValue,
                originalPath = originalPath,
                originalUri = originalUri,
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                latitude = latitude,
                longitude = longitude,
                gpsAccuracyMeters = gpsAccuracyMeters,
                coordSource = coordSource.dbValue,
                utmZone = utmZone,
                countDetected = detectedBoxes.count { !it.isManual },
                countManual = null,
                notes = notes
            )
        )

        val defaultGroupId = dao.insertGroup(
            SpeciesGroupEntity(
                captureId = captureId,
                label = "$DEFAULT_GROUP_PREFIX 1",
                scientificName = null,
                isDefaultNumbered = true,
                sortOrder = 0
            )
        )

        if (detectedBoxes.isNotEmpty()) {
            dao.insertBoxes(
                detectedBoxes.map { box ->
                    DetectionBoxEntity(
                        captureId = captureId,
                        groupId = defaultGroupId,
                        leftNorm = box.leftNorm.coerceIn(0f, 1f),
                        topNorm = box.topNorm.coerceIn(0f, 1f),
                        rightNorm = box.rightNorm.coerceIn(0f, 1f),
                        bottomNorm = box.bottomNorm.coerceIn(0f, 1f),
                        confidence = box.confidence,
                        isManual = box.isManual,
                        isDeleted = false,
                        createdAtMillis = createdAtMillis
                    )
                }
            )
        }
        captureId
    }

    suspend fun updatePointCode(captureId: Long, pointCode: String) {
        dao.updatePointCode(captureId, pointCode.trim(), System.currentTimeMillis())
    }

    suspend fun updateManualCount(captureId: Long, manualCount: Int?) {
        val sanitized = manualCount?.coerceAtLeast(0)
        dao.updateManualCount(captureId, sanitized, System.currentTimeMillis())
    }

    suspend fun updateCoordinates(
        captureId: Long,
        lat: Double?,
        lon: Double?,
        accuracyMeters: Float?,
        coordSource: CoordSource,
        utmZone: String
    ) {
        dao.updateCoordinates(
            captureId = captureId,
            lat = lat,
            lon = lon,
            accuracyMeters = accuracyMeters,
            coordSource = coordSource.dbValue,
            utmZone = utmZone,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun addManualBox(
        captureId: Long,
        groupId: Long?,
        box: BoxDraft
    ): Long = dao.insertBox(
        DetectionBoxEntity(
            captureId = captureId,
            groupId = groupId,
            leftNorm = box.leftNorm.coerceIn(0f, 1f),
            topNorm = box.topNorm.coerceIn(0f, 1f),
            rightNorm = box.rightNorm.coerceIn(0f, 1f),
            bottomNorm = box.bottomNorm.coerceIn(0f, 1f),
            confidence = 1.0f,
            isManual = true,
            isDeleted = false
        )
    )

    suspend fun softDeleteBox(boxId: Long) = dao.setBoxDeleted(boxId, isDeleted = true)

    suspend fun restoreBox(boxId: Long) = dao.setBoxDeleted(boxId, isDeleted = false)

    suspend fun createGroupAndAssign(
        captureId: Long,
        boxIds: List<Long>,
        label: String,
        scientificName: String? = null,
        isDefaultNumbered: Boolean = false
    ): Long = runAtomic {
        val existingGroups = dao.getGroupsForCapture(captureId)
        val nextSortOrder = (existingGroups.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val groupId = dao.insertGroup(
            SpeciesGroupEntity(
                captureId = captureId,
                label = label.trim(),
                scientificName = scientificName?.trim()?.takeIf { it.isNotEmpty() },
                isDefaultNumbered = isDefaultNumbered,
                sortOrder = nextSortOrder
            )
        )
        if (boxIds.isNotEmpty()) {
            dao.assignBoxesToGroup(boxIds, groupId)
        }
        if (!isDefaultNumbered) {
            recordRecentSpecies(label.trim(), scientificName.orEmpty())
        }
        groupId
    }

    suspend fun assignBoxesToExistingGroup(boxIds: List<Long>, groupId: Long) {
        if (boxIds.isNotEmpty()) {
            dao.assignBoxesToGroup(boxIds, groupId)
        }
    }

    suspend fun renameGroup(
        group: SpeciesGroupEntity,
        newLabel: String,
        newScientificName: String? = group.scientificName,
        isDefaultNumbered: Boolean = false
    ) {
        val clean = newLabel.trim()
        if (clean.isEmpty()) return
        dao.updateGroup(
            group.copy(
                label = clean,
                scientificName = newScientificName?.trim()?.takeIf { it.isNotEmpty() },
                isDefaultNumbered = isDefaultNumbered
            )
        )
        if (!isDefaultNumbered) {
            recordRecentSpecies(clean, newScientificName.orEmpty())
        }
    }

    suspend fun recordRecentSpecies(commonName: String, scientificName: String) {
        val now = System.currentTimeMillis()
        val existing = dao.getRecentSpeciesByName(commonName)
        if (existing != null) {
            dao.upsertRecentSpecies(
                existing.copy(
                    scientificName = scientificName.ifBlank { existing.scientificName },
                    lastUsedMillis = now,
                    useCount = existing.useCount + 1
                )
            )
        } else {
            dao.upsertRecentSpecies(
                RecentSpeciesEntity(
                    commonName = commonName,
                    scientificName = scientificName,
                    lastUsedMillis = now,
                    useCount = 1
                )
            )
        }
    }

    /**
     * Spec rule: Remove empty groups on save, renumber remaining default-numbered groups from 1
     * ("Especie 1", "Especie 2", ...), and mark the capture COMPLETED with stamped file refs.
     */
    suspend fun finalizeCapture(
        captureId: Long,
        stampedPath: String? = null,
        stampedUri: String? = null
    ) = runAtomic {
        val groups = dao.getGroupsForCapture(captureId).sortedBy { it.sortOrder }
        val activeBoxes = dao.getBoxesForCapture(captureId).filter { !it.isDeleted }
        val countByGroup = activeBoxes.groupingBy { it.groupId }.eachCount()

        val surviving = mutableListOf<SpeciesGroupEntity>()
        groups.forEach { group ->
            val boxCount = countByGroup[group.id] ?: 0
            if (boxCount == 0) {
                dao.deleteGroupById(group.id)
            } else {
                surviving += group
            }
        }

        // Renumber remaining default-numbered groups sequentially from 1
        var nextDefaultNumber = 1
        surviving.forEachIndexed { index, group ->
            val updated = if (group.isDefaultNumbered) {
                group.copy(
                    label = "$DEFAULT_GROUP_PREFIX ${nextDefaultNumber++}",
                    sortOrder = index
                )
            } else {
                group.copy(sortOrder = index)
            }
            if (updated != group) {
                dao.updateGroup(updated)
            }
        }

        dao.markCaptureStatus(
            captureId = captureId,
            status = CaptureStatus.COMPLETED.dbValue,
            stampedPath = stampedPath,
            stampedUri = stampedUri,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteCapture(captureId: Long) = dao.deleteCaptureById(captureId)

    /**
     * Builds an RFC-4180 CSV export of all captures, species breakdown, WGS84 coordinates, and source.
     */
    fun buildCsvExport(captures: List<CaptureWithDetails>): String {
        val dateFmt = SimpleDateFormat("dd-MM-yyyy", Locale.ROOT)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.ROOT)
        val sb = StringBuilder()
        sb.appendLine(
            "id,date,time,point_code,status,latitude_wgs84,longitude_wgs84,accuracy_m,coord_source,utm_zone,count_detected,count_manual,total_count,species_breakdown,original_path,stamped_path"
        )
        captures.forEach { detail ->
            val c = detail.capture
            val dt = Date(c.createdAtMillis)
            val speciesSummary = detail.speciesSummary.joinToString("; ") { "${it.label}=${it.count}" }
            val fields = listOf(
                c.id.toString(),
                dateFmt.format(dt),
                timeFmt.format(dt),
                c.pointCode,
                c.status,
                c.latitude?.let { String.format(Locale.ROOT, "%.7f", it) }.orEmpty(),
                c.longitude?.let { String.format(Locale.ROOT, "%.7f", it) }.orEmpty(),
                c.gpsAccuracyMeters?.let { String.format(Locale.ROOT, "%.1f", it) }.orEmpty(),
                c.coordSource,
                c.utmZone,
                c.countDetected.toString(),
                c.countManual?.toString().orEmpty(),
                detail.effectiveTotal.toString(),
                speciesSummary,
                c.originalPath,
                c.stampedPath.orEmpty()
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
