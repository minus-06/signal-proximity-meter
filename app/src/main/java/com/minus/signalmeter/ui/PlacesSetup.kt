package com.minus.signalmeter.ui

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.RadioStatus
import com.minus.signalmeter.data.blePermissions
import com.minus.signalmeter.data.locationPermissions

/** The switch for saving last places, plus whatever is still missing for it, one step at a time. */
@Composable
fun PlacesSetup(
    on: Boolean,
    askWhere: Boolean,
    status: RadioStatus,
    onChange: (Boolean) -> Unit,
    onAskWhere: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val denied = result.filterValues { !it }.keys
        // Android opens its own page for "all the time"; for the rest, a silent refusal needs Settings.
        if (denied.isNotEmpty() && Manifest.permission.ACCESS_BACKGROUND_LOCATION !in denied &&
            activity != null && denied.none(activity::shouldShowRequestPermissionRationale)
        ) {
            context.openAppSettings()
        }
    }
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            SwitchRow(
                "Remember last places",
                "Saves where your phone is when a Bluetooth device connects or disconnects, even with the app closed. " +
                    "It stays on this phone.",
                on,
                onChange,
            )
            if (!on) return@Column
            SwitchRow(
                "Ask where I put it",
                "A notification asks when a device disconnects. Best for finding a closed case, because location can't tell rooms apart.",
                askWhere,
            ) {
                if (it && Build.VERSION.SDK_INT >= 33) ask.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                onAskWhere(it)
            }
            when {
                !status.blePermission -> Step("First, allow nearby devices.", "Allow") { ask.launch(blePermissions) }
                !status.locationPermission -> Step("Next, allow precise location.", "Allow") { ask.launch(locationPermissions) }
                !status.locationOn -> Step("Your phone's location is off.", "Turn on") {
                    context.open(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                }
                !status.backgroundLocation && Build.VERSION.SDK_INT >= 29 -> Step(
                    "Last step: choose \"Allow all the time\" for location. Without it, places are only saved while the app is open.",
                    "Continue",
                ) { ask.launch(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) }
                else -> Text(
                    "Ready. If nothing is saved while the app is closed, turn on Auto launch for Signal Meter in your phone's app settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Soft,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Step(text: String, action: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
    Button(onClick = onClick, modifier = Modifier.padding(vertical = 8.dp).heightIn(min = 48.dp)) { Text(action) }
}
