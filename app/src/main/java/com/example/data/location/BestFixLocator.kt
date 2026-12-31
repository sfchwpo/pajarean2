package com.example.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GpsFix(val latitude: Double, val longitude: Double, val accuracyMeters: Float)

/** Pure selection rule: best (lowest accuracy value) fix among those younger than the window. */
object BestFixSelector {
    const val WINDOW_NANOS = 10_000_000_000L

    data class Sample(val fix: GpsFix, val elapsedNanos: Long)

    fun prune(buffer: List<Sample>, nowNanos: Long): List<Sample> =
        buffer.filter { nowNanos - it.elapsedNanos <= WINDOW_NANOS }

    fun best(buffer: List<Sample>, nowNanos: Long): GpsFix? =
        prune(buffer, nowNanos).minByOrNull { it.fix.accuracyMeters }?.fix
}

/**
 * Offline GPS via platform LocationManager (no Play Services, no network provider).
 * Keeps the best fix from the last 10 seconds.
 */
class BestFixLocator(context: Context) {
    private val manager = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var buffer: List<BestFixSelector.Sample> = emptyList()
    private var listening = false

    private val _fix = MutableStateFlow<GpsFix?>(null)
    val fix: StateFlow<GpsFix?> = _fix.asStateFlow()

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!location.hasAccuracy()) return
            val sample = BestFixSelector.Sample(
                GpsFix(location.latitude, location.longitude, location.accuracy),
                location.elapsedRealtimeNanos
            )
            buffer = BestFixSelector.prune(buffer + sample, SystemClock.elapsedRealtimeNanos())
            _fix.value = BestFixSelector.best(buffer, SystemClock.elapsedRealtimeNanos())
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    /** Requires ACCESS_FINE_LOCATION to be granted. */
    @SuppressLint("MissingPermission")
    fun start() {
        if (listening) return
        runCatching {
            // Registering on a disabled provider is allowed; fixes arrive once the user enables GPS.
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener)
            listening = true
            manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { listener.onLocationChanged(it) }
        }
    }

    fun stop() {
        if (!listening) return
        runCatching { manager.removeUpdates(listener) }
        listening = false
    }

    /** Best fix younger than 10 s at this instant (expired fixes are dropped). */
    fun currentBest(): GpsFix? {
        val now = SystemClock.elapsedRealtimeNanos()
        buffer = BestFixSelector.prune(buffer, now)
        val best = BestFixSelector.best(buffer, now)
        _fix.value = best
        return best
    }
}
