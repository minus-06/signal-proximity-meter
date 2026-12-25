package com.minus.signalmeter.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.Zone

/** The test as it unfolds: half-second readings, filling up over [slots]. Dips here mean an unsteady line. */
@Composable
fun SpeedChart(samples: List<Double>, slots: Int, modifier: Modifier = Modifier) {
    val drawn by animateFloatAsState(samples.size.toFloat() / slots, tween(500, easing = LinearEasing), label = "drawn")
    val color = Zone.RIGHT_HERE.color
    Canvas(modifier.clearAndSetSemantics { contentDescription = "Speed during the test" }) {
        drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        if (samples.isEmpty()) return@Canvas
        val pad = 3.dp.toPx()
        val top = samples.max().coerceAtLeast(1.0)
        fun x(i: Int) = size.width * i / slots
        fun y(mbps: Double) = (size.height - (mbps / top) * (size.height - pad)).toFloat()
        val line = Path().apply {
            moveTo(0f, size.height)
            samples.forEachIndexed { i, mbps -> lineTo(x(i + 1), y(mbps)) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(x(samples.size), size.height)
            close()
        }
        clipRect(right = size.width * drawn) {
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(line, color, style = Stroke(pad, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
