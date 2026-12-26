package com.minus.signalmeter

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat
import com.minus.signalmeter.data.recordPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android wakes this for a moment when a Bluetooth device connects or disconnects, even with the app
 * closed. Only the system can send these two actions.
 */
class BluetoothPlaceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED && intent.action != BluetoothDevice.ACTION_ACL_DISCONNECTED) return
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        val name = try {
            device.name
        } catch (_: SecurityException) {
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                context.recordPlace("ble:${device.address}", name, connected = intent.action == BluetoothDevice.ACTION_ACL_CONNECTED)
            } finally {
                pending.finish()
            }
        }
    }
}
