package com.minus.signalmeter.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.APPS
import com.minus.signalmeter.data.InternetLink
import com.minus.signalmeter.data.best
import com.minus.signalmeter.data.mbpsText

/** Shortcut on the Meter tab. A result from another connection is not shown, because it no longer applies. */
@Composable
fun SpeedBadge(speed: SpeedState, internet: InternetLink?, onOpen: () -> Unit) {
    val result = speed.result?.takeIf { speed.link?.key == internet?.key }
    val app = APPS.firstOrNull()
    TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) {
        if (result == null) {
            Text("Test internet")
        } else {
            Column(horizontalAlignment = Alignment.End) {
                Text("${mbpsText(result.downloadMbps)} Mbps", style = MaterialTheme.typography.titleMedium)
                if (app != null) {
                    Text("${app.name} ${app.best(result.steadyMbps)}", style = MaterialTheme.typography.bodySmall, color = Soft)
                }
            }
        }
    }
}
