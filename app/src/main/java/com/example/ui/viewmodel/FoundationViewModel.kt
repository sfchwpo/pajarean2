package com.example.ui.viewmodel

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.geo.UtmConverter
import java.io.File
import com.example.data.local.CaptureWithDetails
import com.example.data.local.CoordSource
import com.example.data.local.CoordinateFormat
import com.example.data.local.DetectionSensitivity
import com.example.data.local.SpeciesCatalogEntry
import com.example.data.local.ThemeMode
import com.example.data.local.UtmZoneMode
import com.example.data.media.MediaStoreHelper
import com.example.data.repository.BirdSurveyRepository
import com.example.data.repository.BoxDraft
import com.example.data.settings.SettingsProvider
import com.example.data.settings.SurveySettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FoundationTab(val label: String) {
    OVERVIEW("Inicio"),
    CAMERA("Cámara"),
    DATABASE("Base de datos"),
    SETTINGS("Ajustes"),
    STORAGE("Almacenamiento")
}

@OptIn(ExperimentalCoroutinesApi::class)
class FoundationViewModel(
    private val repository: BirdSurveyRepository,
    private val settingsProvider: SettingsProvider,
    val mediaStoreHelper: MediaStoreHelper
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(FoundationTab.OVERVIEW)
    val selectedTab: StateFlow<FoundationTab> = _selectedTab.asStateFlow()

    private val _speciesQuery = MutableStateFlow("")
    val speciesQuery: StateFlow<String> = _speciesQuery.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _csvPreview = MutableStateFlow<String?>(null)
    val csvPreview: StateFlow<String?> = _csvPreview.asStateFlow()

    private val _isSavingDraft = MutableStateFlow(false)
    val isSavingDraft: StateFlow<Boolean> = _isSavingDraft.asStateFlow()

    val settings: StateFlow<SurveySettings> = settingsProvider.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SurveySettings()
        )

    val captures: StateFlow<List<CaptureWithDetails>> = repository.allCaptures
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val totalCaptures: StateFlow<Int> = repository.totalCaptureCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val draftCount: StateFlow<Int> = repository.draftCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val activeBoxCount: StateFlow<Int> = repository.activeBoxCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val filteredSpecies: StateFlow<List<SpeciesCatalogEntry>> = _speciesQuery
        .flatMapLatest { query -> repository.observeSpeciesSearch(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = repository.searchSpeciesSync("")
        )

    val catalogSize: Int get() = repository.catalogSize

    fun selectTab(tab: FoundationTab) {
        _selectedTab.value = tab
    }

    fun updateSpeciesQuery(query: String) {
        _speciesQuery.value = query
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showMessage(message: String) {
        _statusBanner.value = message
    }

    fun dismissCsvPreview() {
        _csvPreview.value = null
    }

    // Settings mutations persisted via DataStore Preferences
    fun setSensitivity(sensitivity: DetectionSensitivity) = viewModelScope.launch {
        settingsProvider.setDetectionSensitivity(sensitivity)
    }

    fun setCoordinateFormat(format: CoordinateFormat) = viewModelScope.launch {
        settingsProvider.setCoordinateFormat(format)
    }

    fun setUtmZoneMode(mode: UtmZoneMode) = viewModelScope.launch {
        settingsProvider.setUtmZoneMode(mode)
    }

    fun setShowCoordinatesInStamp(enabled: Boolean) = viewModelScope.launch {
        settingsProvider.setShowCoordinatesInStamp(enabled)
    }

    fun setGpsAmberThresholdMeters(meters: Int) = viewModelScope.launch {
        settingsProvider.setGpsAmberThresholdMeters(meters)
    }

    fun setDrawBoxesOnStamp(enabled: Boolean) = viewModelScope.launch {
        settingsProvider.setDrawBoxesOnStamp(enabled)
    }

    fun setStickyPointCode(code: String) = viewModelScope.launch {
        settingsProvider.setStickyPointCode(code)
    }

    fun setJpegQuality(quality: Int) = viewModelScope.launch {
        settingsProvider.setJpegQuality(quality)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        settingsProvider.setThemeMode(mode)
    }

    fun toggleThemeMode(currentlyDark: Boolean) = viewModelScope.launch {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        settingsProvider.setThemeMode(next)
    }

    fun resetSettings() = viewModelScope.launch {
        settingsProvider.resetToDefaults()
        _statusBanner.value = "Ajustes restablecidos a valores por defecto"
    }

    // SQLite schema verification helpers (real Room writes!)
    fun createSchemaTestDraft() = viewModelScope.launch {
        val currentSettings = settings.value
        val sampleLat = -33.047238
        val sampleLon = -71.612688
        val utm = UtmConverter.fromWgs84(sampleLat, sampleLon, currentSettings.utmZoneMode)
        val pointCode = currentSettings.stickyPointCode.ifBlank { "PMF-03" }
        val fileName = mediaStoreHelper.buildFileName("ORIG", pointCode, System.currentTimeMillis())

        val id = repository.createDraftCapture(
            pointCode = pointCode,
            originalPath = "${mediaStoreHelper.originalsRelativePath}/$fileName",
            imageWidth = 4000,
            imageHeight = 3000,
            latitude = sampleLat,
            longitude = sampleLon,
            gpsAccuracyMeters = 6.5f,
            coordSource = CoordSource.GPS,
            utmZone = utm.zoneLabel,
            detectedBoxes = listOf(
                BoxDraft(0.12f, 0.30f, 0.22f, 0.44f, 0.87f),
                BoxDraft(0.35f, 0.28f, 0.44f, 0.42f, 0.76f),
                BoxDraft(0.58f, 0.33f, 0.67f, 0.48f, 0.64f)
            )
        )
        _statusBanner.value = "Borrador #$id ($pointCode) guardado en SQLite"
    }

    fun applyManualOverride(detail: CaptureWithDetails, newTotal: Int) = viewModelScope.launch {
        repository.updateManualCount(detail.capture.id, newTotal)
        _statusBanner.value = "Total manual ajustado a $newTotal"
    }

    fun finalizeCapture(detail: CaptureWithDetails) = viewModelScope.launch {
        val stampedName = mediaStoreHelper.buildFileName("STAMP", detail.capture.pointCode, detail.capture.createdAtMillis)
        repository.finalizeCapture(
            captureId = detail.capture.id,
            stampedPath = "${mediaStoreHelper.stampedRelativePath}/$stampedName"
        )
        _statusBanner.value = "Registro #${detail.capture.id} finalizado (grupos vacíos limpiados)"
    }

    fun deleteCapture(captureId: Long) = viewModelScope.launch {
        repository.deleteCapture(captureId)
        _statusBanner.value = "Registro #$captureId eliminado"
    }

    fun recordRecentSpecies(entry: SpeciesCatalogEntry) = viewModelScope.launch {
        repository.recordRecentSpecies(entry.commonName, entry.scientificName)
        _statusBanner.value = "'${entry.commonName}' fijada en recientes"
    }

    fun previewCsvExport() {
        val csv = repository.buildCsvExport(captures.value)
        _csvPreview.value = csv
    }

    fun shareCsvExport(onIntentReady: (Intent) -> Unit) = viewModelScope.launch {
        val csv = repository.buildCsvExport(captures.value)
        val intent = mediaStoreHelper.createCsvShareIntent(csv)
        onIntentReady(intent)
    }

    /**
     * Auto-saves a freshly captured CameraX file immediately as a DRAFT in SQLite and mirrors
     * the untouched original JPEG to Pictures/AvesCount/Originals.
     */
    fun saveCapturedPhotoFile(photoFile: File, timestampMillis: Long) = viewModelScope.launch {
        _isSavingDraft.value = true
        try {
            val currentSettings = settings.value
            val pointCode = currentSettings.stickyPointCode.ifBlank { "PMF-03" }
            val saved = mediaStoreHelper.saveOriginalBytes(
                jpegBytes = photoFile.readBytes(),
                pointCode = pointCode,
                timestampMillis = timestampMillis,
                exportToGallery = true
            )
            // Remove duplicate intermediate file created by CameraX callback
            if (photoFile.absolutePath != saved.internalFile.absolutePath) {
                photoFile.delete()
            }
            val bounds = readImageBounds(saved.internalFile)
            val zoneLabel = "${currentSettings.utmZoneMode.fixedZone ?: 19}H"
            val id = repository.createDraftCapture(
                pointCode = pointCode,
                originalPath = saved.internalFile.absolutePath,
                originalUri = saved.mediaStoreUri?.toString(),
                imageWidth = bounds.first,
                imageHeight = bounds.second,
                coordSource = CoordSource.NONE,
                utmZone = zoneLabel,
                createdAtMillis = timestampMillis
            )
            _statusBanner.value = "Foto guardada como borrador #$id ($pointCode)"
            _selectedTab.value = FoundationTab.DATABASE
        } catch (e: Exception) {
            _statusBanner.value = "Error al guardar borrador: ${e.message ?: "intenta de nuevo"}"
        } finally {
            _isSavingDraft.value = false
        }
    }

    /**
     * Copies an image selected via the zero-permission Android Photo Picker directly into
     * draft storage + MediaStore Originals + SQLite captures.
     */
    fun importPhotoFromUri(uri: Uri) = viewModelScope.launch {
        _isSavingDraft.value = true
        try {
            val currentSettings = settings.value
            val pointCode = currentSettings.stickyPointCode.ifBlank { "PMF-03" }
            val timestamp = System.currentTimeMillis()
            val saved = mediaStoreHelper.saveOriginalFromUri(
                sourceUri = uri,
                pointCode = pointCode,
                timestampMillis = timestamp,
                exportToGallery = true
            )
            val bounds = readImageBounds(saved.internalFile)
            val zoneLabel = "${currentSettings.utmZoneMode.fixedZone ?: 19}H"
            val id = repository.createDraftCapture(
                pointCode = pointCode,
                originalPath = saved.internalFile.absolutePath,
                originalUri = saved.mediaStoreUri?.toString(),
                imageWidth = bounds.first,
                imageHeight = bounds.second,
                coordSource = CoordSource.NONE,
                utmZone = zoneLabel,
                createdAtMillis = timestamp
            )
            _statusBanner.value = "Foto importada como borrador #$id ($pointCode)"
            _selectedTab.value = FoundationTab.DATABASE
        } catch (e: Exception) {
            _statusBanner.value = "No se pudo importar la foto: ${e.message ?: "error"}"
        } finally {
            _isSavingDraft.value = false
        }
    }

    private fun readImageBounds(file: File): Pair<Int, Int> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        return (opts.outWidth.coerceAtLeast(0)) to (opts.outHeight.coerceAtLeast(0))
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FoundationViewModel(
                repository = container.repository,
                settingsProvider = container.settingsProvider,
                mediaStoreHelper = container.mediaStoreHelper
            ) as T
        }
    }
}
