package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.CoordinateFormat
import com.example.data.local.DetectionSensitivity
import com.example.data.local.ThemeMode
import com.example.data.local.UtmZoneMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.surveySettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "avescount_settings"
)

data class SurveySettings(
    val detectionSensitivity: DetectionSensitivity = DetectionSensitivity.MEDIUM,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.UTM,
    val utmZoneMode: UtmZoneMode = UtmZoneMode.FIXED_19,
    val showCoordinatesInStamp: Boolean = true,
    val gpsAmberThresholdMeters: Int = 30,
    val drawBoxesOnStamp: Boolean = false,
    val stickyPointCode: String = "",
    val jpegQuality: Int = 92,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

/**
 * Native Android DataStore + Flow equivalent of a Riverpod SettingsNotifier/Provider.
 * Persists all field-survey preferences offline on device.
 */
class SettingsProvider(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.surveySettingsDataStore)

    val settingsFlow: Flow<SurveySettings> = dataStore.data.map { prefs ->
        SurveySettings(
            detectionSensitivity = DetectionSensitivity.fromKey(prefs[KEY_SENSITIVITY]),
            coordinateFormat = CoordinateFormat.fromKey(prefs[KEY_COORD_FORMAT]),
            utmZoneMode = UtmZoneMode.fromKey(prefs[KEY_UTM_ZONE_MODE]),
            showCoordinatesInStamp = prefs[KEY_SHOW_COORDS_IN_STAMP] ?: true,
            gpsAmberThresholdMeters = (prefs[KEY_GPS_AMBER_THRESHOLD] ?: 30).coerceIn(10, 100),
            drawBoxesOnStamp = prefs[KEY_DRAW_BOXES_ON_STAMP] ?: false,
            stickyPointCode = prefs[KEY_STICKY_POINT_CODE].orEmpty(),
            jpegQuality = (prefs[KEY_JPEG_QUALITY] ?: 92).coerceIn(70, 100),
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE])
        )
    }

    suspend fun setDetectionSensitivity(sensitivity: DetectionSensitivity) {
        dataStore.edit { it[KEY_SENSITIVITY] = sensitivity.storageKey }
    }

    suspend fun setCoordinateFormat(format: CoordinateFormat) {
        dataStore.edit { it[KEY_COORD_FORMAT] = format.storageKey }
    }

    suspend fun setUtmZoneMode(mode: UtmZoneMode) {
        dataStore.edit { it[KEY_UTM_ZONE_MODE] = mode.storageKey }
    }

    suspend fun setShowCoordinatesInStamp(enabled: Boolean) {
        dataStore.edit { it[KEY_SHOW_COORDS_IN_STAMP] = enabled }
    }

    suspend fun setGpsAmberThresholdMeters(meters: Int) {
        dataStore.edit { it[KEY_GPS_AMBER_THRESHOLD] = meters.coerceIn(10, 100) }
    }

    suspend fun setDrawBoxesOnStamp(enabled: Boolean) {
        dataStore.edit { it[KEY_DRAW_BOXES_ON_STAMP] = enabled }
    }

    suspend fun setStickyPointCode(pointCode: String) {
        dataStore.edit { it[KEY_STICKY_POINT_CODE] = pointCode.trim() }
    }

    suspend fun setJpegQuality(quality: Int) {
        dataStore.edit { it[KEY_JPEG_QUALITY] = quality.coerceIn(70, 100) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.storageKey }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_SENSITIVITY = stringPreferencesKey("detection_sensitivity")
        private val KEY_COORD_FORMAT = stringPreferencesKey("coordinate_format")
        private val KEY_UTM_ZONE_MODE = stringPreferencesKey("utm_zone_mode")
        private val KEY_SHOW_COORDS_IN_STAMP = booleanPreferencesKey("show_coordinates_in_stamp")
        private val KEY_GPS_AMBER_THRESHOLD = intPreferencesKey("gps_amber_threshold_meters")
        private val KEY_DRAW_BOXES_ON_STAMP = booleanPreferencesKey("draw_boxes_on_stamp")
        private val KEY_STICKY_POINT_CODE = stringPreferencesKey("sticky_point_code")
        private val KEY_JPEG_QUALITY = intPreferencesKey("jpeg_quality")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
