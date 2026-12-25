package com.minus.signalmeter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.Prefs
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    prefs: Prefs,
    canPin: Boolean,
    canRefreshPeriodically: Boolean,
    onSmoothing: (Boolean) -> Unit,
    onAlpha: (Float) -> Unit,
    onShowRaw: (Boolean) -> Unit,
    onPeriodic: (Boolean) -> Unit,
    onPinCompact: () -> Unit,
    onPinWide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Reading", style = MaterialTheme.typography.titleLarge)
        SwitchRow("Smooth readings", "Averages out sudden jumps", prefs.smoothing, onSmoothing)
        var alpha by remember(prefs.alpha) { mutableFloatStateOf(prefs.alpha) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Smoothing factor (α)", style = MaterialTheme.typography.titleMedium)
            Text(String.format(Locale.US, "%.2f", alpha), style = MaterialTheme.typography.titleMedium)
        }
        Slider(
            value = alpha,
            // Steps of 0.05, so the 0.25 default is always reachable.
            onValueChange = { alpha = (it * 20).roundToInt() / 20f },
            onValueChangeFinished = { onAlpha(alpha) },
            valueRange = 0.05f..1f,
            enabled = prefs.smoothing,
            modifier = Modifier.semantics { contentDescription = "Smoothing factor" },
        )
        Text(
            "Lower is steadier but slower. Higher reacts faster but jumps more.",
            style = MaterialTheme.typography.bodyMedium,
            color = Soft,
        )
        SwitchRow("Show raw dBm", "Adds the unsmoothed number to the meter", prefs.showRaw, onShowRaw)

        HorizontalDivider(Modifier.padding(vertical = 16.dp))

        Text("Home-screen widgets", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            if (canPin) {
                "Widgets show the last reading and the time it was taken. Tap Refresh on the 4×1 for a new one."
            } else {
                "Long-press your home screen, choose Widgets, then Signal Meter."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Soft,
        )
        if (canPin) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onPinCompact, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Add 2×2") }
                OutlinedButton(onClick = onPinWide, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Add 4×1") }
            }
        }
        if (canRefreshPeriodically) {
            SwitchRow(
                "Refresh every 15 minutes",
                "Bluetooth devices only, while the screen is on. Uses a little battery.",
                prefs.periodicRefresh,
                onPeriodic,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(on, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = Soft)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = on, onCheckedChange = null)
    }
}
