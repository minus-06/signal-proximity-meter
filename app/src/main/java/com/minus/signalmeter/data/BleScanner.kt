package com.minus.signalmeter.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanRecord
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BleScanner(private val context: Context) {

    /**
     * Collect only while [RadioStatus.bleReady]; permission can still be pulled mid-scan. Naming one
     * [address] saves battery, and Android then keeps scanning with the screen off.
     */
    @SuppressLint("MissingPermission")
    fun samples(address: String? = null): Flow<Sample> = callbackFlow {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                // 127 is the Bluetooth stack's "no reading available".
                if (result.rssi !in -127..20) return
                val address = result.device.address
                trySend(
                    Sample(
                        key = "ble:$address",
                        type = SignalType.BLE,
                        name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                            ?: cachedName(result)
                            ?: makerName(result.scanRecord),
                        detail = address,
                        rssi = result.rssi,
                        timeMs = SystemClock.elapsedRealtime(),
                    ),
                )
            }
        }
        val settings = ScanSettings.Builder()
            .setScanMode(if (address == null) ScanSettings.SCAN_MODE_LOW_LATENCY else ScanSettings.SCAN_MODE_BALANCED)
            .build()
        val filters = address?.let { listOf(ScanFilter.Builder().setDeviceAddress(it).build()) }

        fun stop() {
            try {
                adapter?.bluetoothLeScanner?.stopScan(callback)
            } catch (_: SecurityException) {
            } catch (_: IllegalStateException) {
            }
        }

        launch {
            while (isActive) {
                try {
                    adapter?.bluetoothLeScanner?.startScan(filters, settings, callback)
                } catch (_: SecurityException) {
                    return@launch
                } catch (_: IllegalStateException) {
                }
                // Android quietly downgrades scans that run for many minutes, so renew it.
                delay(RENEW_MS)
                stop()
                delay(300)
            }
        }
        awaitClose { stop() }
    }

    @SuppressLint("MissingPermission")
    private fun cachedName(result: ScanResult): String? = try {
        result.device.name?.takeIf { it.isNotBlank() }
    } catch (_: SecurityException) {
        null
    }

    private fun makerName(record: ScanRecord?): String? {
        val data = record?.manufacturerSpecificData ?: return null
        if (data.size() == 0) return null
        val id = data.keyAt(0)
        return MAKERS[id]?.let { "$it device" } ?: "Maker ID 0x%04X".format(id)
    }

    private companion object {
        const val RENEW_MS = 5 * 60_000L

        /** Bluetooth SIG company identifiers. */
        val MAKERS = mapOf(
            0x0006 to "Microsoft",
            0x004C to "Apple",
            0x0059 to "Nordic",
            0x0075 to "Samsung",
            0x0087 to "Garmin",
            0x009E to "Bose",
            0x00E0 to "Google",
            0x012D to "Sony",
            0x0157 to "Huami",
            0x01DA to "Logitech",
            0x027D to "Huawei",
            0x038F to "Xiaomi",
        )
    }
}
