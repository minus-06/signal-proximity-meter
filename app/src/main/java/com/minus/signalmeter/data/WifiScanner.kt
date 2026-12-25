package com.minus.signalmeter.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Android allows a foreground app four Wi-Fi scans every two minutes, so other networks only
 * refresh about every 30 seconds. The connected network has no such limit and is read each second.
 */
class WifiScanner(private val context: Context) {
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)

    /** False when the phone is old enough, or set up in Developer options, to scan freely. */
    val throttled: Boolean
        get() = when {
            Build.VERSION.SDK_INT >= 30 -> wifi?.isScanThrottleEnabled ?: true
            else -> Build.VERSION.SDK_INT >= 28
        }

    @Suppress("DEPRECATION")
    fun connectedKey(): String? = try {
        wifi?.connectionInfo?.bssid?.takeIf { it != HIDDEN_BSSID }?.let { "wifi:$it" }
    } catch (_: SecurityException) {
        null
    }

    fun samples(): Flow<Sample> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = sendResults { trySend(it) }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            ContextCompat.RECEIVER_EXPORTED,
        )
        launch {
            sendResults { trySend(it) }
            while (isActive) {
                requestScan()
                delay(if (throttled) 30_000L else 4_000L)
            }
        }
        launch {
            while (isActive) {
                connectedSample()?.let { trySend(it) }
                delay(1_000)
            }
        }
        awaitClose { context.unregisterReceiver(receiver) }
    }

    @Suppress("DEPRECATION")
    private fun requestScan() {
        try {
            wifi?.startScan()
        } catch (_: SecurityException) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendResults(send: (Sample) -> Unit) {
        val results = try {
            wifi?.scanResults.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
        results.forEach { send(it.toSample()) }
    }

    @Suppress("DEPRECATION")
    private fun ScanResult.toSample() = Sample(
        key = "wifi:$BSSID",
        type = SignalType.WIFI,
        name = SSID?.takeIf { it.isNotBlank() },
        detail = "${band(frequency)} · $BSSID",
        rssi = level,
        // Results can be cached; this is when the network was really heard.
        timeMs = timestamp / 1000,
    )

    @Suppress("DEPRECATION")
    private fun connectedSample(): Sample? {
        val info = try {
            wifi?.connectionInfo
        } catch (_: SecurityException) {
            null
        } ?: return null
        val bssid = info.bssid ?: return null
        if (bssid == HIDDEN_BSSID || info.rssi !in -126..20) return null
        return Sample(
            key = "wifi:$bssid",
            type = SignalType.WIFI,
            name = info.ssid?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != UNKNOWN_SSID },
            detail = "${band(info.frequency)} · $bssid",
            rssi = info.rssi,
            timeMs = SystemClock.elapsedRealtime(),
        )
    }

    private fun band(mhz: Int) = when {
        mhz < 3000 -> "2.4 GHz"
        mhz < 5925 -> "5 GHz"
        else -> "6 GHz"
    }

    private companion object {
        const val HIDDEN_BSSID = "02:00:00:00:00:00"
        const val UNKNOWN_SSID = "<unknown ssid>"
    }
}
