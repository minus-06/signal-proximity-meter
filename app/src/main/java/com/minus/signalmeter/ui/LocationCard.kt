package com.minus.signalmeter.ui

import android.location.Location
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.OPERATORS
import com.minus.signalmeter.data.SIM_KEY
import com.minus.signalmeter.data.ScannedDevice
import java.util.Locale
import kotlin.math.roundToInt

/** Where the phone is, with tower maps to compare operators there. */
@Composable
fun HereCard(devices: List<ScannedDevice>) {
    HereContent(
        here = rememberPhoneLocation(),
        operators = operatorsToCompare(devices),
        onTowers = LocalContext.current::openTowerMap,
    )
}

/** Network code to name: this phone's own SIMs first, then the other operators in Tweaks.kt. */
fun operatorsToCompare(devices: List<ScannedDevice>): Map<String, String> {
    val own = devices.filter { it.key.startsWith(SIM_KEY) }.associate { it.key.removePrefix(SIM_KEY) to it.name.orEmpty() }
    return own + OPERATORS.entries.distinctBy { it.value }.filter { it.value !in own.values }.associate { it.toPair() }
}

@Composable
fun HereContent(here: Location?, operators: Map<String, String>, onTowers: (String, Location) -> Unit) {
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
            if (here != null) {
                Spacer(Modifier.height(8.dp))
                Text("Compare towers near you", style = MaterialTheme.typography.titleMedium)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    operators.forEach { (code, name) ->
                        OutlinedButton(onClick = { onTowers(code, here) }, Modifier.heightIn(min = 48.dp)) { Text(name) }
                    }
                }
                Text(
                    "Opens the CellMapper website with your location. More towers close by usually means better coverage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Soft,
                )
            }
        }
    }
}
