package com.example.data.local

enum class CaptureStatus(val dbValue: String) {
    DRAFT("draft"),
    COMPLETED("completed");

    companion object {
        fun fromDb(value: String): CaptureStatus =
            entries.firstOrNull { it.dbValue == value } ?: DRAFT
    }
}

enum class CoordSource(val dbValue: String) {
    GPS("gps"),
    MANUAL("manual"),
    NONE("none");

    companion object {
        fun fromDb(value: String): CoordSource =
            entries.firstOrNull { it.dbValue == value } ?: NONE
    }
}

enum class CoordinateFormat(val storageKey: String, val displayLabel: String) {
    UTM("utm", "UTM"),
    DECIMAL_DEGREES("dd", "Grados decimales"),
    DMS("dms", "DMS");

    companion object {
        fun fromKey(key: String?): CoordinateFormat =
            entries.firstOrNull { it.storageKey == key } ?: UTM
    }
}

enum class UtmZoneMode(val storageKey: String, val displayLabel: String, val fixedZone: Int?) {
    FIXED_18("18", "Fija 18S", 18),
    FIXED_19("19", "Fija 19S", 19),
    AUTO("auto", "Automática (GPS)", null);

    companion object {
        fun fromKey(key: String?): UtmZoneMode =
            entries.firstOrNull { it.storageKey == key } ?: FIXED_19
    }
}

enum class DetectionSensitivity(
    val storageKey: String,
    val label: String,
    val confidenceThreshold: Float
) {
    LOW("low", "Baja (0.50)", 0.50f),
    MEDIUM("medium", "Media (0.35)", 0.35f),
    HIGH("high", "Alta (0.25)", 0.25f);

    companion object {
        fun fromKey(key: String?): DetectionSensitivity =
            entries.firstOrNull { it.storageKey == key } ?: MEDIUM
    }
}

enum class ThemeMode(val storageKey: String, val displayLabel: String) {
    LIGHT("light", "Claro (Sol)"),
    DARK("dark", "Oscuro"),
    SYSTEM("system", "Sistema");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}
