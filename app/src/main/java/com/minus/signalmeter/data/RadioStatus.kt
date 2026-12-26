package com.minus.signalmeter.data

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/** What is allowed and switched on right now. */
data class RadioStatus(
    val blePermission: Boolean = false,
    val locationPermission: Boolean = false,
    val bluetoothOn: Boolean = false,
    val wifiOn: Boolean = false,
    val locationOn: Boolean = false,
    /** Location is allowed even while the app is closed. */
    val backgroundLocation: Boolean = false,
) {
    /** Before Android 12, Bluetooth scans also need the phone's location switch. */
    val bleReady: Boolean
        get() = blePermission && bluetoothOn && (Build.VERSION.SDK_INT >= 31 || locationOn)
    val cellReady: Boolean get() = locationPermission && locationOn
    val wifiReady: Boolean get() = cellReady && wifiOn
}

val blePermissions: Array<String> =
    if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        locationPermissions
    }

val locationPermissions: Array<String>
    get() = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun Context.has(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

fun Context.radioStatus(): RadioStatus {
    val bluetooth = getSystemService(BluetoothManager::class.java)?.adapter
    val wifi = applicationContext.getSystemService(WifiManager::class.java)
    val location = getSystemService(LocationManager::class.java)
    return RadioStatus(
        blePermission = blePermissions.all { has(it) },
        locationPermission = has(Manifest.permission.ACCESS_FINE_LOCATION),
        bluetoothOn = bluetooth?.isEnabled == true,
        wifiOn = wifi?.isWifiEnabled == true,
        locationOn = location != null && LocationManagerCompat.isLocationEnabled(location),
        backgroundLocation = Build.VERSION.SDK_INT < 29 || has(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
    )
}
