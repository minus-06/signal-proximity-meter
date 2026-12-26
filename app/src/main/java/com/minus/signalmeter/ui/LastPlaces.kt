package com.minus.signalmeter.ui

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.DevicePlace
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.findStatus

fun Context.dateAndTime(millis: Long): String = DateUtils.formatDateTime(
    this, millis, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL,
)

/** Bluetooth devices with the time and place they were last connected. Tapping one starts looking for it. */
@Composable
fun LastPlaces(prefs: Prefs, devices: List<ScannedDevice>, onFind: (DevicePlace) -> Unit, setup: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = 28.dp)) {
        Text("Find my devices", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        prefs.places.values.sortedByDescending { it.seenAt }.forEach { place ->
            PlaceRow(place, prefs.aliases[place.key] ?: place.name, findStatus(place, devices).connected) { onFind(place) }
            HorizontalDivider()
        }
        if (prefs.rememberPlaces && prefs.places.isEmpty()) {
            Text("Connect a Bluetooth device once and it appears here.", color = Soft)
        }
        Spacer(Modifier.height(12.dp))
        setup()
    }
}

@Composable
private fun PlaceRow(place: DevicePlace, label: String, connected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Find $label", onClick = onClick).heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (connected) "Connected now" else "Last connected ${LocalContext.current.dateAndTime(place.seenAt)}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (connected) Zone.RIGHT_HERE.color else Soft,
            )
            if (place.note != null && !connected) {
                Text("You said: ${place.note}", style = MaterialTheme.typography.bodyMedium, color = Paper)
            } else if (place.spot == null) {
                Text("No location saved", style = MaterialTheme.typography.bodyMedium, color = Soft)
            }
        }
        Text("Find", style = MaterialTheme.typography.titleMedium)
    }
}
