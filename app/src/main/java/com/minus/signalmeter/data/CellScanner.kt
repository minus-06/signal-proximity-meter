package com.minus.signalmeter.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.telephony.CellInfo
import android.telephony.TelephonyManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Reads the network behind each SIM, plus the neighbouring cells the modem can hear. */
class CellScanner(private val context: Context) {

    /** Collect only while [RadioStatus.cellReady]; permission can still be pulled mid-scan. */
    @SuppressLint("MissingPermission")
    fun samples(): Flow<Sample> = callbackFlow {
        val phone = context.getSystemService(TelephonyManager::class.java)
            ?.takeIf { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) }
        fun send(cells: List<CellInfo>) {
            val now = SystemClock.elapsedRealtime()
            cells.mapNotNull { it.toSample(now) }.forEach { trySend(it) }
        }
        launch {
            while (phone != null && isActive) {
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        phone.requestCellInfoUpdate(
                            context.mainExecutor,
                            object : TelephonyManager.CellInfoCallback() {
                                override fun onCellInfo(cells: MutableList<CellInfo>) = send(cells)
                            },
                        )
                    } else {
                        send(phone.allCellInfo.orEmpty())
                    }
                } catch (_: SecurityException) {
                    return@launch
                } catch (_: IllegalStateException) {
                }
                delay(2_000)
            }
        }
        awaitClose { }
    }
}
