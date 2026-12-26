package com.minus.signalmeter.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import com.minus.signalmeter.PLACE_GOOD_METERS
import com.minus.signalmeter.PLACE_WAIT_SECONDS
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

private const val RECENT_MS = 5 * 60_000L

fun LocationManager.bestProvider(): String? =
    listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).firstOrNull { it in allProviders }

/**
 * Reports a recent position at once, then each more accurate one. The first fix is often off by a
 * street, so this keeps listening for a while. Reports nothing if Android refuses.
 */
suspend fun Context.improvingSpot(onSpot: suspend (Spot) -> Unit) {
    val manager = getSystemService(LocationManager::class.java) ?: return
    if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) return
    lastKnown(manager)?.let { onSpot(it.toSpot()) }
    var best = Float.MAX_VALUE
    withTimeoutOrNull(PLACE_WAIT_SECONDS * 1000L) {
        locations(manager).firstOrNull {
            if (it.accuracy < best) {
                best = it.accuracy
                onSpot(it.toSpot())
            }
            best <= PLACE_GOOD_METERS
        }
    }
}

private fun lastKnown(manager: LocationManager): Location? = try {
    manager.allProviders.mapNotNull { manager.getLastKnownLocation(it) }.minByOrNull { it.ageMs() }?.takeIf { it.ageMs() < RECENT_MS }
} catch (_: SecurityException) {
    null
}

@SuppressLint("MissingPermission")
private fun locations(manager: LocationManager): Flow<Location> = callbackFlow {
    val listener = LocationListenerCompat { trySend(it) }
    try {
        manager.bestProvider()?.let {
            LocationManagerCompat.requestLocationUpdates(
                manager, it,
                LocationRequestCompat.Builder(1_000).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build(),
                listener, Looper.getMainLooper(),
            )
        }
    } catch (_: SecurityException) {
        close()
    }
    awaitClose { manager.removeUpdates(listener) }
}

private fun Location.ageMs() = SystemClock.elapsedRealtime() - elapsedRealtimeNanos / 1_000_000
private fun Location.toSpot() = Spot(latitude, longitude, accuracy, System.currentTimeMillis() - ageMs())
