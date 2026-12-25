package com.minus.signalmeter.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.MAX_DBM
import com.minus.signalmeter.data.MIN_DBM
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent

private const val START = 150f
private const val SWEEP = 240f

@Composable
internal fun Gauge(meter: MeterState, accent: Color, showRaw: Boolean, modifier: Modifier) {
    val percent = meter.level?.let(::proximityPercent)
    val fill by animateFloatAsState((percent ?: 0) / 100f, tween(220), label = "fill")
    val spoken = if (meter.dbm == null) "No signal" else "${meter.dbm} dBm, $percent percent"
    BoxWithConstraints(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        val side = minOf(maxWidth, maxHeight, 380.dp)
        // Text scales with the dial, so large system fonts cannot push it out of the arc.
        val density = LocalDensity.current
        fun textSize(fraction: Float) = with(density) { (side * fraction).toSp() }
        Canvas(Modifier.size(side)) { drawDial(fill, accent, percent != null) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                meter.dbm?.toString() ?: "--",
                style = TextStyle(
                    fontSize = textSize(0.27f),
                    lineHeight = textSize(0.29f),
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text("dBm", fontSize = textSize(0.065f), lineHeight = textSize(0.08f), color = Soft)
            Text(
                if (percent == null) " " else "$percent%",
                fontSize = textSize(0.1f),
                lineHeight = textSize(0.14f),
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            if (showRaw) {
                Text(
                    "raw ${meter.rawDbm ?: "--"}",
                    style = TextStyle(
                        fontSize = textSize(0.055f),
                        lineHeight = textSize(0.07f),
                        fontFeatureSettings = "tnum",
                    ),
                    color = Soft,
                )
            }
        }
    }
}

private fun DrawScope.drawDial(fill: Float, accent: Color, live: Boolean) {
    val stroke = size.minDimension * 0.085f
    val inset = stroke / 2
    val topLeft = Offset(inset, inset)
    val arc = Size(size.width - stroke, size.height - stroke)
    drawArc(Line, START, SWEEP, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
    if (live) {
        val sweep = (SWEEP * fill).coerceAtLeast(0.5f)
        drawArc(accent, START, sweep, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
    }
    // A thin inner scale shows where each zone begins and ends.
    val scaleStroke = stroke * 0.16f
    val scaleInset = stroke * 1.4f
    val scaleSize = Size(size.width - 2 * scaleInset, size.height - 2 * scaleInset)
    Zone.entries.forEachIndexed { i, zone ->
        val from = if (i == 0) 0f else edge(zone.floorDbm)
        val to = Zone.entries.getOrNull(i + 1)?.let { edge(it.floorDbm) } ?: 1f
        drawArc(
            zone.color, START + SWEEP * from + 1f, SWEEP * (to - from) - 2f, false,
            Offset(scaleInset, scaleInset), scaleSize, style = Stroke(scaleStroke),
        )
    }
}

private fun edge(dbm: Int) = (dbm - MIN_DBM).toFloat() / (MAX_DBM - MIN_DBM)
