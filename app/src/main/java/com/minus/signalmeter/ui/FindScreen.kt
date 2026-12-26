package com.minus.signalmeter.ui

import android.location.Location
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.R
import com.minus.signalmeter.data.DevicePlace
import com.minus.signalmeter.data.FindStatus
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.feedback.FindSound
import kotlin.math.roundToInt

/** Looks for one device: where it was last connected, and whether the phone can hear it now. */
@Composable
fun FindScreen(
    place: DevicePlace,
    label: String,
    status: FindStatus,
    here: Location?,
    sound: FindSound,
    onSound: (FindSound) -> Unit,
    onForget: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val found = status.connected || status.dbm != null
    var forgetting by rememberSaveable { mutableStateOf(false) }
    KeepScreenOn(true)
    LaunchedEffect(found) { if (found) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (status.connected) "Connected now" else "Last connected ${LocalContext.current.dateAndTime(place.seenAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Soft,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        if (status.dbm != null) {
            val zone = Zone.of(status.dbm)
            val meter = MeterState(target = Target(place.key, place.name), dbm = status.dbm, live = true)
            Gauge(meter, zone.color, false, Modifier.fillMaxWidth().height(240.dp))
            Message(
                if (zone == Zone.RIGHT_HERE) "It's right here" else zone.label(SignalType.BLE),
                "Walk slowly. The number rises as you get closer.",
                zone,
            )
        } else if (status.connected) {
            Message(
                "It's close by",
                "It's connected, so it's within Bluetooth range. It hides its signal while connected, so ring it instead.",
                Zone.RIGHT_HERE,
            )
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Message(
                "Listening for it",
                "No signal. Earbuds in a closed case go quiet, so your phone can't lead you to them. " +
                    if (place.note == null) "Start at the last place, where you were sitting or put things down." else "Start with your own note below.",
                null,
            )
        }
        Spacer(Modifier.height(16.dp))

        if (status.connected) {
            Button(
                onClick = { onSound(sound.copy(ring = !sound.ring)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text(if (sound.ring) "Stop ringing" else "Ring it") }
            Text(
                "Plays a loud beep through it. Check that nobody is wearing it, then turn up your media volume.",
                style = MaterialTheme.typography.bodySmall,
                color = Soft,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        } else {
            ControlButton("Beep faster as I get closer", R.drawable.ic_sound, sound.beep, { onSound(sound.copy(beep = it)) }, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(20.dp))

        PlaceCard(place, label, here)
        TextButton(onClick = { forgetting = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Forget this device") }
    }
    if (forgetting) {
        AlertDialog(
            onDismissRequest = { forgetting = false },
            title = { Text("Forget $label?") },
            text = { Text("Its last time and place are deleted. It's added again the next time it connects.") },
            confirmButton = { TextButton(onClick = onForget) { Text("Forget") } },
            dismissButton = { TextButton(onClick = { forgetting = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Message(title: String, detail: String, zone: Zone?) {
    Text(title, style = MaterialTheme.typography.headlineMedium, color = zone?.color ?: Paper, textAlign = TextAlign.Center)
    Spacer(Modifier.height(4.dp))
    Text(detail, style = MaterialTheme.typography.bodyLarge, color = Soft, textAlign = TextAlign.Center)
}

@Composable
private fun PlaceCard(place: DevicePlace, label: String, here: Location?) {
    val context = LocalContext.current
    val spot = place.spot
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            if (place.note != null) {
                Text("You said", style = MaterialTheme.typography.bodyMedium, color = Soft)
                Text(place.note, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
            }
            Text("Last place", style = MaterialTheme.typography.bodyMedium, color = Soft)
            if (spot == null) {
                Text("No location was saved", style = MaterialTheme.typography.titleLarge)
                Text("Finish the steps under Remember last places to save it next time.", color = Soft)
                return@Column
            }
            Text(if (here == null) "Finding where you are" else placeText(spot, here), style = MaterialTheme.typography.titleLarge)
            Text(
                "Saved ${context.dateAndTime(spot.at)}. It can be off by about ${spot.accuracy.roundToInt()} m.",
                style = MaterialTheme.typography.bodyMedium,
                color = Soft,
            )
            OutlinedButton(
                onClick = { context.openInMaps(spot, label) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
            ) { Text("Open in Maps") }
        }
    }
}
