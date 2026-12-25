package com.minus.signalmeter.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.minus.signalmeter.data.SIM_KEY
import com.minus.signalmeter.data.ScannedDevice
import java.util.Locale
import kotlin.math.roundToInt

/** Follows the phone's precise position, only while this is on screen. */
@Composable
fun HereCard(devices: List<ScannedDevice>) {
    val context = LocalContext.current
    var here by remember { mutableStateOf<Location?>(null) }
    LifecycleStartEffect(Unit) {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = LocationListenerCompat { here = it }
        startLocation(manager, listener)
        onStopOrDispose { manager?.removeUpdates(listener) }
    }
    HereContent(
        here = here,
        sims = devices.filter { it.key.startsWith(SIM_KEY) },
        onTowers = { sim, location -> context.openTowerMap(sim.key.removePrefix(SIM_KEY), location) },
    )
}

@SuppressLint("MissingPermission")
private fun startLocation(manager: LocationManager?, listener: LocationListenerCompat) {
    val provider = listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { it in manager?.allProviders.orEmpty() } ?: return
    try {
        LocationManagerCompat.requestLocationUpdates(
            manager!!, provider,
            LocationRequestCompat.Builder(2_000).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build(),
            listener, Looper.getMainLooper(),
        )
    } catch (_: SecurityException) {
        // Permission was pulled while the screen was open; the notice above asks for it again.
    }
}

@Composable
fun HereContent(here: Location?, sims: List<ScannedDevice>, onTowers: (ScannedDevice, Location) -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            SelectionContainer {
                Text(
                    here?.let { "%.5f, %.5f".format(Locale.US, it.latitude, it.longitude) } ?: "Finding your location",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                here?.let { "Your location, accurate to about ${it.accuracy.roundToInt()} m" } ?: "Works best near a window or outdoors",
                style = MaterialTheme.typography.bodyMedium,
                color = Soft,
            )
            if (here != null && sims.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    sims.take(2).forEach { sim ->
                        OutlinedButton(onClick = { onTowers(sim, here) }, Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("${sim.name} towers", maxLines = 1)
                        }
                    }
                }
                Text(
                    "Opens the CellMapper website with your location to show nearby towers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Soft,
                )
            }
        }
    }
}

/** shortcut: opens on the 4G layer, where the map has most data; pass the live type if 5G matters. */
fun towerMapUrl(plmn: String, latitude: Double, longitude: Double): String =
    "https://www.cellmapper.net/map?MCC=${plmn.take(3)}&MNC=${plmn.drop(3).toInt()}&type=LTE" +
        "&latitude=$latitude&longitude=$longitude&zoom=15"

private fun Context.openTowerMap(plmn: String, here: Location) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(towerMapUrl(plmn, here.latitude, here.longitude))))
    } catch (_: ActivityNotFoundException) {
        // No browser installed.
    }
}
