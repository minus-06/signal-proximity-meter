package com.minus.signalmeter.ui

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.RadioStatus
import com.minus.signalmeter.data.blePermissions
import com.minus.signalmeter.data.locationPermissions

private enum class Ask(val title: String, val reason: String) {
    BLUETOOTH(
        "Find Bluetooth devices",
        "To hear nearby Bluetooth devices, Android needs your permission first. " +
            "Signal Meter only reads their names and signal strength, and never sends them anywhere.",
    ),
    LOCATION(
        "Read Wi-Fi and mobile signal",
        "Android treats nearby Wi-Fi networks and mobile towers as location data, so it asks for precise location. " +
            "The Mobile tab also shows where you are. Your location is only saved if you turn on last places, and it " +
            "only leaves the phone if you tap a map button. Without this, Bluetooth still works on Android 12 and newer.",
    ),
}

/** Shows only what is currently stopping a scan, each with the one action that fixes it. */
@Composable
fun AccessNotices(status: RadioStatus) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var asking by rememberSaveable { mutableStateOf<Ask?>(null) }
    var blocked by rememberSaveable { mutableStateOf<Ask?>(null) }
    var requested by rememberSaveable { mutableStateOf(Ask.BLUETOOTH) }

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val wanted = if (requested == Ask.BLUETOOTH) blePermissions else locationPermissions
        // Choosing "Approximate" grants coarse only, which is not enough for Wi-Fi scans.
        val denied = wanted.filter { result[it] == false }
        if (denied.isNotEmpty() && activity != null && denied.none { activity.shouldShowRequestPermissionRationale(it) }) {
            blocked = requested
        }
    }
    val enableBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    Column {
        val sharedPermission = Build.VERSION.SDK_INT < 31
        when {
            !status.blePermission && !sharedPermission ->
                Notice("Bluetooth scanning is off", "Allow") { asking = Ask.BLUETOOTH }
            status.blePermission && !status.bluetoothOn -> Notice("Bluetooth is off", "Turn on") {
                try {
                    enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (_: ActivityNotFoundException) {
                    context.open(Settings.ACTION_BLUETOOTH_SETTINGS)
                } catch (_: SecurityException) {
                    context.open(Settings.ACTION_BLUETOOTH_SETTINGS)
                }
            }
        }
        when {
            !status.locationPermission -> Notice(
                if (sharedPermission) "Scanning needs precise location" else "Wi-Fi and mobile need precise location",
                "Allow",
            ) { asking = Ask.LOCATION }
            !status.locationOn -> Notice("Location is off, so Wi-Fi and mobile are hidden", "Turn on") {
                context.open(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            }
            !status.wifiOn -> Notice("Wi-Fi is off", "Turn on") {
                context.open(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS)
            }
        }
    }

    asking?.let { ask ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(ask.title) },
            text = { Text(ask.reason) },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    requested = ask
                    permissions.launch(if (ask == Ask.BLUETOOTH) blePermissions else locationPermissions)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Not now") } },
        )
    }
    blocked?.let { ask ->
        AlertDialog(
            onDismissRequest = { blocked = null },
            title = { Text("Allow it in Settings") },
            text = {
                Text(
                    if (ask == Ask.BLUETOOTH) {
                        "Android won't ask again. In Settings, open Permissions and allow Nearby devices."
                    } else {
                        "Android won't ask again. In Settings, open Permissions, then Location, and turn on precise location."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    blocked = null
                    context.openAppSettings()
                }) { Text("Open Settings") }
            },
            dismissButton = { TextButton(onClick = { blocked = null }) { Text("Not now") } },
        )
    }
}

internal fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

internal fun Context.open(action: String) {
    try {
        startActivity(Intent(action).apply { if (this@open !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun Notice(message: String, action: String, onClick: () -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = onClick) { Text(action) }
        }
    }
}
