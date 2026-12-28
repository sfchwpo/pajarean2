package com.example.data.geo

import com.example.data.local.CoordinateFormat
import com.example.data.local.UtmZoneMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class UtmCoordinate(
    val zoneNumber: Int,
    val zoneLetter: Char,
    val easting: Double,
    val northing: Double
) {
    val zoneLabel: String get() = "$zoneNumber$zoneLetter"

    fun formatForStamp(accuracyMeters: Float? = null): String {
        val base = String.format(
            Locale.ROOT,
            "UTM %s  E %d  N %d",
            zoneLabel,
            easting.roundToLong(),
            northing.roundToLong()
        )
        return if (accuracyMeters != null) {
            "$base  ±${accuracyMeters.roundToLong()} m"
        } else {
            base
        }
    }
}

/**
 * Pure offline WGS84 <-> UTM Transverse Mercator projector (GRS80/WGS84 ellipsoid).
 * Zero network dependencies; supports Fixed Zone 18, Fixed Zone 19 (default central Chile), or Auto.
 */
object UtmConverter {
    private const val SEMI_MAJOR_AXIS = 6378137.0 // WGS84 a
    private const val FLATTENING = 1.0 / 298.257223563
    private const val ECC_SQ = 2.0 * FLATTENING - FLATTENING * FLATTENING
    private const val ECC_PRIME_SQ = ECC_SQ / (1.0 - ECC_SQ)
    private const val SCALE_FACTOR = 0.9996
    private const val FALSE_EASTING = 500000.0
    private const val FALSE_NORTHING_SOUTH = 10000000.0

    fun autoZoneNumber(longitude: Double): Int =
        (floor((longitude + 180.0) / 6.0).toInt() + 1).coerceIn(1, 60)

    fun latitudeBandLetter(latitude: Double): Char {
        val bands = "CDEFGHJKLMNPQRSTUVWX"
        val index = floor((latitude + 80.0) / 8.0).toInt()
        return when {
            index < 0 -> 'C'
            index >= bands.length -> 'X'
            else -> bands[index]
        }
    }

    fun fromWgs84(
        latitude: Double,
        longitude: Double,
        zoneMode: UtmZoneMode = UtmZoneMode.FIXED_19
    ): UtmCoordinate {
        val zoneNumber = zoneMode.fixedZone ?: autoZoneNumber(longitude)
        val zoneLetter = latitudeBandLetter(latitude)

        val latRad = latitude * PI / 180.0
        val lonRad = longitude * PI / 180.0
        val centralMeridianRad = ((zoneNumber - 1) * 6 - 180 + 3) * PI / 180.0

        val sinLat = sin(latRad)
        val cosLat = cos(latRad)
        val tanLat = tan(latRad)

        val n = SEMI_MAJOR_AXIS / sqrt(1.0 - ECC_SQ * sinLat * sinLat)
        val t = tanLat * tanLat
        val c = ECC_PRIME_SQ * cosLat * cosLat
        val a = cosLat * (lonRad - centralMeridianRad)

        val e4 = ECC_SQ * ECC_SQ
        val e6 = e4 * ECC_SQ

        val m = SEMI_MAJOR_AXIS * (
            (1.0 - ECC_SQ / 4.0 - 3.0 * e4 / 64.0 - 5.0 * e6 / 256.0) * latRad -
                (3.0 * ECC_SQ / 8.0 + 3.0 * e4 / 32.0 + 45.0 * e6 / 1024.0) * sin(2.0 * latRad) +
                (15.0 * e4 / 256.0 + 45.0 * e6 / 1024.0) * sin(4.0 * latRad) -
                (35.0 * e6 / 3072.0) * sin(6.0 * latRad)
            )

        val easting = FALSE_EASTING + SCALE_FACTOR * n * (
            a +
                (1.0 - t + c) * a * a * a / 6.0 +
                (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * ECC_PRIME_SQ) * a * a * a * a * a / 120.0
            )

        var northing = SCALE_FACTOR * (
            m + n * tanLat * (
                a * a / 2.0 +
                    (5.0 - t + 9.0 * c + 4.0 * c * c) * a * a * a * a / 24.0 +
                    (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * ECC_PRIME_SQ) * a * a * a * a * a * a / 720.0
                )
            )
        if (latitude < 0.0) {
            northing += FALSE_NORTHING_SOUTH
        }

        return UtmCoordinate(zoneNumber, zoneLetter, easting, northing)
    }

    fun formatCoordinate(
        latitude: Double,
        longitude: Double,
        format: CoordinateFormat,
        zoneMode: UtmZoneMode,
        accuracyMeters: Float? = null,
        isManual: Boolean = false
    ): String {
        val core = when (format) {
            CoordinateFormat.UTM -> fromWgs84(latitude, longitude, zoneMode).formatForStamp(
                accuracyMeters = if (isManual) null else accuracyMeters
            )
            CoordinateFormat.DECIMAL_DEGREES -> {
                val base = String.format(Locale.ROOT, "%.6f, %.6f", latitude, longitude)
                if (!isManual && accuracyMeters != null) "$base  ±${accuracyMeters.roundToLong()} m" else base
            }
            CoordinateFormat.DMS -> {
                val base = "${toDms(latitude, isLat = true)}  ${toDms(longitude, isLat = false)}"
                if (!isManual && accuracyMeters != null) "$base  ±${accuracyMeters.roundToLong()} m" else base
            }
        }
        return if (isManual) "$core  (Coord. manuales)" else core
    }

    private fun toDms(value: Double, isLat: Boolean): String {
        val hemi = when {
            isLat && value >= 0 -> 'N'
            isLat -> 'S'
            value >= 0 -> 'E'
            else -> 'W'
        }
        val absVal = abs(value)
        val deg = floor(absVal).toInt()
        val minFloat = (absVal - deg) * 60.0
        val min = floor(minFloat).toInt()
        val sec = (minFloat - min) * 60.0
        return String.format(Locale.ROOT, "%d°%02d'%04.1f\"%c", deg, min, sec, hemi)
    }
}
