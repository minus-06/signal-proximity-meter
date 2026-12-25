package com.minus.signalmeter.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.APPS
import com.minus.signalmeter.SPEED_TEST_MAX_MB
import com.minus.signalmeter.SPEED_TEST_SECONDS
import com.minus.signalmeter.data.InternetLink
import com.minus.signalmeter.data.LineAdvice
import com.minus.signalmeter.data.SpeedResult
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.best
import com.minus.signalmeter.data.mbpsText

data class SpeedState(
    val running: Boolean = false,
    /** Half-second readings in Mbps, from the running test or the last one. */
    val samples: List<Double> = emptyList(),
    val result: SpeedResult? = null,
    /** The connection [result] was measured on. */
    val link: InternetLink? = null,
    val error: String? = null,
)

@Composable
fun SpeedScreen(
    speed: SpeedState,
    internet: InternetLink?,
    advice: LineAdvice,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onCompare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = speed.result
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Internet speed", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            if (internet == null) "You're offline" else "Using ${internet.label} now",
            style = MaterialTheme.typography.bodyMedium,
            color = Soft,
        )
        Spacer(Modifier.height(16.dp))

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            SpeedDial(
                mbps = if (speed.running) speed.samples.lastOrNull() ?: 0.0 else result?.downloadMbps,
                running = speed.running,
                caption = when {
                    !speed.running -> if (result == null) "Ready" else "Average download"
                    speed.samples.isEmpty() -> "Checking delay"
                    else -> "Downloading"
                },
            )
            if (speed.samples.isNotEmpty()) {
                SpeedChart(
                    speed.samples,
                    // A fast line reaches the data limit early, so the finished chart fits what was measured.
                    slots = if (speed.running) maxOf(SPEED_TEST_SECONDS * 2, speed.samples.size) else speed.samples.size,
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
            if (result != null && !speed.running) {
                Row(Modifier.fillMaxWidth()) {
                    Fact(result.steadiness, "${mbpsText(result.steadyMbps)} Mbps most of the time", Modifier.weight(1f))
                    Fact("${result.delayMs} ms", "delay, lower is better", Modifier.weight(1f))
                }
            }
        }
        speed.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = Zone.HOT.color, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(20.dp))
        val button = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        if (speed.running) {
            OutlinedButton(onClick = onStop, modifier = button) { Text("Stop") }
        } else {
            Button(onClick = onStart, modifier = button) { Text(if (result == null) "Test my internet" else "Test again") }
        }
        Text(
            "Each test uses up to $SPEED_TEST_MAX_MB MB of data.",
            style = MaterialTheme.typography.bodySmall,
            color = Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )

        if (!speed.running) {
            Spacer(Modifier.height(24.dp))
            AdviceCard(advice, onCompare)
        }
        AnimatedVisibility(
            visible = result != null && !speed.running,
            enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 6 },
            exit = ExitTransition.None,
        ) {
            if (result == null) return@AnimatedVisibility
            Column {
                Spacer(Modifier.height(24.dp))
                Text("What ${speed.link?.label ?: "it"} can handle", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                AppTable(result)
                Text(
                    "Highest is what your average speed allows. Most stable should play without stopping. YouTube " +
                        "follows its own advice; the others are estimates. Your plan or the app may set a lower limit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Soft,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Fact(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Soft, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AppTable(result: SpeedResult) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TableRow("App", "Highest", "Most stable", header = true)
            APPS.forEach { TableRow(it.name, it.best(result.downloadMbps), it.best(result.steadyMbps), header = false) }
        }
    }
}

@Composable
private fun TableRow(app: String, highest: String, stable: String, header: Boolean) {
    val style = if (header) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium
    val plain: Color = if (header) Soft else Paper
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(app, Modifier.weight(1.3f), style = style, color = plain)
        Text(highest, Modifier.weight(1f), style = style, color = plain)
        Text(stable, Modifier.weight(1f), style = style, color = if (header) Soft else Zone.RIGHT_HERE.color)
    }
}
