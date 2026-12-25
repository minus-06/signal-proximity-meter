package com.minus.signalmeter.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.mbpsText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

private const val START = 150f
private const val SWEEP = 240f
private val MARKS = listOf(1, 5, 20, 100, 500)

/** Each tenfold jump in speed moves the needle about the same distance, up to 1000 Mbps. */
private fun position(mbps: Double): Float = (log10(1 + mbps) / log10(1001.0)).toFloat().coerceIn(0f, 1f)

private fun speedColor(mbps: Double): Color = when {
    mbps < 1 -> Zone.COLD
    mbps < 5 -> Zone.WARM
    mbps < 20 -> Zone.HOT
    else -> Zone.RIGHT_HERE
}.color

/** [mbps] is null before the first test. Dots stream along the inner ring while data is coming in. */
@Composable
fun SpeedDial(mbps: Double?, running: Boolean, caption: String, modifier: Modifier = Modifier) {
    // New readings arrive twice a second; gliding for that long keeps the needle moving without stops.
    val glide = tween<Float>(500, easing = LinearEasing)
    val fill by animateFloatAsState(position(mbps ?: 0.0), glide, label = "fill")
    val shown by animateFloatAsState((mbps ?: 0.0).toFloat(), glide, label = "number")
    val color by animateColorAsState(if (mbps == null) Soft else speedColor(mbps), tween(400), label = "color")
    val flow = if (running) {
        rememberInfiniteTransition(label = "flow").animateFloat(
            0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart), label = "dots",
        ).value
    } else {
        0f
    }
    val measurer = rememberTextMeasurer()
    val spoken = if (mbps == null) "Not tested yet" else "${mbpsText(mbps)} megabits per second. $caption"

    // The dial is open at the bottom, so the space under it is given back to the screen.
    val dial = modifier.height(232.dp).wrapContentHeight(Alignment.Top, unbounded = true).size(280.dp)
    Box(dial.clearAndSetSemantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 22.dp.toPx()
            fun ring(color: Color, sweep: Float, inset: Float, style: Stroke) = drawArc(
                color, START, sweep, false, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = style,
            )
            val main = Stroke(stroke, cap = StrokeCap.Round)
            ring(Line, SWEEP, stroke / 2, main)
            if (mbps != null) {
                // A wide, faint copy underneath makes the arc glow.
                if (running) ring(color.copy(alpha = 0.25f), SWEEP * fill, stroke / 2, Stroke(stroke * 1.5f, cap = StrokeCap.Round))
                ring(color, (SWEEP * fill).coerceAtLeast(0.5f), stroke / 2, main)
                val angle = (START + SWEEP * fill) * PI / 180
                val radius = size.width / 2 - stroke / 2
                drawCircle(
                    Paper, stroke * 0.28f,
                    Offset(center.x + (radius * cos(angle)).toFloat(), center.y + (radius * sin(angle)).toFloat()),
                )
            }
            if (running) {
                val gap = 14.dp.toPx()
                val dots = PathEffect.dashPathEffect(floatArrayOf(0.1f, gap), -flow * gap)
                ring(color, SWEEP, stroke * 1.45f, Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = dots))
            }
            MARKS.forEach {
                val angle = (START + SWEEP * position(it.toDouble())) * PI / 180
                val text = measurer.measure("$it", TextStyle(color = Soft, fontSize = 13.dp.toSp(), fontWeight = FontWeight.Medium))
                val radius = size.width / 2 - stroke * 2.45f
                drawText(
                    text,
                    topLeft = Offset(
                        center.x + (radius * cos(angle)).toFloat() - text.size.width / 2,
                        center.y + (radius * sin(angle)).toFloat() - text.size.height / 2,
                    ),
                )
            }
        }
        Column(Modifier.padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (mbps == null) "--" else mbpsText(shown.toDouble()),
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
            )
            Text("Mbps", style = MaterialTheme.typography.titleMedium, color = Soft)
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = color)
        }
    }
}
