package com.minus.signalmeter.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.R
import com.minus.signalmeter.data.MAX_DBM
import com.minus.signalmeter.data.MIN_DBM
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.Trend
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent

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
) {
    val target = meter.target
    if (target == null) {
        EmptyMeter(onPickDevice, modifier)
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
private fun EmptyMeter(onPickDevice: () -> Unit, modifier: Modifier) {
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
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

private const val START = 150f
private const val SWEEP = 240f

@Composable
private fun Gauge(meter: MeterState, accent: Color, showRaw: Boolean, modifier: Modifier) {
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

@Composable
private fun Sparkline(points: List<Pair<Float, Float>>, color: Color, modifier: Modifier) {
    Canvas(modifier.clearAndSetSemantics { contentDescription = "Signal over the last 30 seconds" }) {
        val low = minOf(points.minOfOrNull { it.second } ?: -90f, -90f)
        val high = maxOf(points.maxOfOrNull { it.second } ?: -45f, -45f)
        val pad = 4.dp.toPx()
        fun y(dbm: Float) = pad + (high - dbm) / (high - low) * (size.height - 2 * pad)
        listOf(-85f, -68f, -50f).forEach {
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

@Composable
private fun ControlButton(
    label: String,
    @DrawableRes icon: Int,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (on) Paper else Panel,
        contentColor = if (on) Ink else Paper,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .toggleable(on, role = Role.Switch, onValueChange = onChange),
    ) {
        Column(
            Modifier.heightIn(min = 68.dp).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(painterResource(icon), null, Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
fun RenameDialog(current: String, original: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Name this device") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(30) },
                singleLine = true,
                label = { Text("Your name for it") },
                placeholder = { Text("Keys, Earbuds, Router") },
                supportingText = { Text("Leave empty to use $original") },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
