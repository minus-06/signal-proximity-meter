package com.minus.signalmeter.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.R
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.Trend
import com.minus.signalmeter.data.Zone

@Composable
fun MeterScreen(
    meter: MeterState,
    prefs: Prefs,
    onRename: (String) -> Unit,
    onSound: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onSmoothing: (Boolean) -> Unit,
    onPickDevice: () -> Unit,
    modifier: Modifier = Modifier,
    speedBadge: @Composable () -> Unit = {},
) {
    val target = meter.target
    if (target == null) {
        EmptyMeter(onPickDevice, modifier, speedBadge)
        return
    }
    KeepScreenOn(meter.live)
    var renaming by rememberSaveable { mutableStateOf(false) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    val zone = meter.level?.let(Zone::of)
    val accent by animateColorAsState(zone?.color ?: Soft, tween(250), label = "zone")

    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    meter.label,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(target.type.label, style = MaterialTheme.typography.bodyMedium, color = Soft)
            }
            speedBadge()
            IconButton(onClick = { renaming = true }) {
                Icon(Icons.Outlined.Edit, "Rename ${meter.label}")
            }
        }

        Gauge(meter, accent, prefs.showRaw, Modifier.weight(1f).fillMaxWidth())

        Text(
            zone?.label(target.type) ?: if (meter.secondsSinceSeen == null) "Searching" else "Signal lost",
            style = MaterialTheme.typography.headlineMedium,
            color = accent,
        )
        Text(
            when {
                meter.live -> "${meter.trend.arrow} ${meter.trend.label(target.type)}"
                meter.secondsSinceSeen != null -> "Last heard ${meter.secondsSinceSeen} s ago"
                else -> "Make sure the device is on and nearby"
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (meter.live && meter.trend == Trend.CLOSER) Paper else Soft,
            textAlign = TextAlign.Center,
        )
        if (meter.slowWifi) {
            Text(
                "Android refreshes this network about every 30 s. Connect to it for live readings.",
                style = MaterialTheme.typography.bodySmall,
                color = Soft,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        Sparkline(meter.history, accent, Modifier.fillMaxWidth().height(72.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("30 s ago", style = MaterialTheme.typography.bodySmall, color = Soft)
            Text("Now", style = MaterialTheme.typography.bodySmall, color = Soft)
        }

        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { explaining = true }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Info, null, Modifier.size(18.dp), tint = Soft)
            Spacer(Modifier.width(8.dp))
            Text("Relative signal, not distance", style = MaterialTheme.typography.bodyMedium, color = Soft)
        }

        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ControlButton("Beep", R.drawable.ic_sound, prefs.sound, onSound, Modifier.weight(1f))
            ControlButton("Vibrate", R.drawable.ic_vibrate, prefs.haptics, onHaptics, Modifier.weight(1f))
            ControlButton("Smooth", R.drawable.ic_smooth, prefs.smoothing, onSmoothing, Modifier.weight(1f))
        }
    }

    if (renaming) {
        RenameDialog(
            current = prefs.aliases[target.key].orEmpty(),
            original = target.name,
            onDismiss = { renaming = false },
            onSave = {
                renaming = false
                onRename(it)
            },
        )
    }
    if (explaining) {
        AlertDialog(
            onDismissRequest = { explaining = false },
            confirmButton = { TextButton(onClick = { explaining = false }) { Text("Got it") } },
            title = { Text("What this number means") },
            text = {
                Text(
                    "dBm shows how strongly your phone hears the device. Walls, your own body and other " +
                        "radios change it, so the same spot can read differently.\n\n" +
                        "Walk slowly and turn around now and then. Follow the direction where the number rises.",
                )
            },
        )
    }
}

@Composable
private fun EmptyMeter(onPickDevice: () -> Unit, modifier: Modifier, speedBadge: @Composable () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Gauge(MeterState(), Soft, false, Modifier.size(220.dp))
        Spacer(Modifier.height(16.dp))
        Text("Nothing locked yet", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Pick a Bluetooth device, Wi-Fi network or your mobile signal, then walk around and watch the signal rise.",
            color = Soft,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPickDevice, Modifier.heightIn(min = 52.dp)) { Text("Find a device") }
        Spacer(Modifier.height(8.dp))
        speedBadge()
    }
}

@Composable
internal fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}
