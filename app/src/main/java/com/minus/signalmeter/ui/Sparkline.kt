package com.minus.signalmeter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.HOT_FROM
import com.minus.signalmeter.RIGHT_HERE_FROM
import com.minus.signalmeter.WARM_FROM

@Composable
internal fun Sparkline(points: List<Pair<Float, Float>>, color: Color, modifier: Modifier) {
    Canvas(modifier.clearAndSetSemantics { contentDescription = "Signal over the last 30 seconds" }) {
        val low = minOf(points.minOfOrNull { it.second } ?: -90f, -90f)
        val high = maxOf(points.maxOfOrNull { it.second } ?: -45f, -45f)
        val pad = 4.dp.toPx()
        fun y(dbm: Float) = pad + (high - dbm) / (high - low) * (size.height - 2 * pad)
        listOf(WARM_FROM, HOT_FROM, RIGHT_HERE_FROM).map { it - 1f }.forEach {
            drawLine(Line, Offset(0f, y(it)), Offset(size.width, y(it)), 1.dp.toPx())
        }
        if (points.isEmpty()) return@Canvas
        val path = Path()
        points.forEachIndexed { i, (x, dbm) ->
            // Lift the pen across long gaps instead of drawing a line through missing data.
            val gap = i > 0 && x - points[i - 1].first > 0.2f
            if (i == 0 || gap) path.moveTo(x * size.width, y(dbm)) else path.lineTo(x * size.width, y(dbm))
        }
        drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val (x, dbm) = points.last()
        drawCircle(Paper, pad, Offset((x * size.width).coerceIn(pad, size.width - pad), y(dbm)))
    }
}
