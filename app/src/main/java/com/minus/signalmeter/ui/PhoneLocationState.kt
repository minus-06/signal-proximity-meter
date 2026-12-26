package com.minus.signalmeter.ui

import android.annotation.SuppressLint
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.minus.signalmeter.data.bestProvider

/** Follows the phone's precise position, only while the caller is on screen. */
@Composable
fun rememberPhoneLocation(): Location? {
    val context = LocalContext.current
    var here by remember { mutableStateOf<Location?>(null) }
    LifecycleStartEffect(Unit) {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = LocationListenerCompat { here = it }
        startLocation(manager, listener)
        onStopOrDispose { manager?.removeUpdates(listener) }
    }
    return here
}

@SuppressLint("MissingPermission")
private fun startLocation(manager: LocationManager?, listener: LocationListenerCompat) {
    val provider = manager?.bestProvider() ?: return
    try {
        LocationManagerCompat.requestLocationUpdates(
            manager, provider,
            LocationRequestCompat.Builder(2_000).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build(),
            listener, Looper.getMainLooper(),
        )
    } catch (_: SecurityException) {
        // Not allowed yet, or pulled while the screen was open; the screen offers to ask again.
    }
}
