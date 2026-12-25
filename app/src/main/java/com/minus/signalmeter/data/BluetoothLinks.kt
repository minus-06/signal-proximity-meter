package com.minus.signalmeter.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Bluetooth devices connected to this phone: earbuds, speakers, cars, watches. Device key to name. */
class BluetoothLinks(private val context: Context) {

    /** Collect only while [RadioStatus.bleReady]; permission can still be pulled meanwhile. */
    @SuppressLint("MissingPermission")
    fun connected(): Flow<Map<String, String?>> = callbackFlow {
        val manager = context.getSystemService(BluetoothManager::class.java)
        val adapter = manager?.adapter
        val audio = ConcurrentHashMap<Int, BluetoothProfile>()
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                audio[profile] = proxy
            }

            override fun onServiceDisconnected(profile: Int) {
                audio.remove(profile)
            }
        }
        val profiles = listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET) +
            if (Build.VERSION.SDK_INT >= 33) listOf(BluetoothProfile.LE_AUDIO) else emptyList()
        profiles.forEach { adapter?.getProfileProxy(context, listener, it) }
        launch {
            while (isActive) {
                try {
                    val devices: List<BluetoothDevice> =
                        manager?.getConnectedDevices(BluetoothProfile.GATT).orEmpty() +
                            audio.values.flatMap { it.connectedDevices }
                    trySend(devices.associate { "ble:${it.address}" to it.name })
                } catch (_: SecurityException) {
                    trySend(emptyMap())
                }
                delay(2_000)
            }
        }
        awaitClose { audio.forEach { (profile, proxy) -> adapter?.closeProfileProxy(profile, proxy) } }
    }
}
