package com.minus.signalmeter.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val WAIT_MS = 8_000L
private const val RECENT_MS = 5 * 60_000L

fun LocationManager.bestProvider(): String? =
    listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).firstOrNull { it in allProviders }

/** One reading of where the phone is, or a recent one if a new one takes too long. Null if Android refuses. */
@SuppressLint("MissingPermission")
suspend fun Context.currentSpot(): Spot? {
    val manager = getSystemService(LocationManager::class.java) ?: return null
    val provider = manager.bestProvider() ?: return null
    if (!has(Manifest.permission.ACCESS_FINE_LOCATION)) return null
    return try {
        val fresh = withTimeoutOrNull(WAIT_MS) {
            suspendCancellableCoroutine<Location?> { waiting ->
                val cancel = CancellationSignal()
                waiting.invokeOnCancellation { cancel.cancel() }
                LocationManagerCompat.getCurrentLocation(manager, provider, cancel, Runnable::run) {
                    if (waiting.isActive) waiting.resume(it)
                }
            }
        }
        (fresh ?: manager.allProviders.mapNotNull(manager::getLastKnownLocation).minByOrNull { it.ageMs() })
            ?.takeIf { it.ageMs() < RECENT_MS }
            ?.let { Spot(it.latitude, it.longitude, it.accuracy, System.currentTimeMillis() - it.ageMs()) }
    } catch (_: SecurityException) {
        null
    }
}

private fun Location.ageMs() = SystemClock.elapsedRealtime() - elapsedRealtimeNanos / 1_000_000
