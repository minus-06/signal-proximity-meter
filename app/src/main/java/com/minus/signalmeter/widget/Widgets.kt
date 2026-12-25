package com.minus.signalmeter.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.minus.signalmeter.MainActivity
import com.minus.signalmeter.R
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent
import com.minus.signalmeter.data.typeOf
import com.minus.signalmeter.signalApp
import kotlinx.coroutines.flow.first
import java.util.Date

private val White = Color(0xFFF4F7FA)
private val Muted = Color(0xFFB4C0CC)
private val Track = Color(0xFF26303B)

suspend fun updateWidgets(context: Context) {
    CompactWidget().updateAll(context)
    WideWidget().updateAll(context)
}

class CompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CompactWidget()
}

class WideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WideWidget()
}

class CompactWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.signalApp.store
        val initial = store.prefs.first()
        provideContent {
            val prefs by store.prefs.collectAsState(initial)
            CompactContent(prefs)
        }
    }
}

class WideWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = context.signalApp.store
        val initial = store.prefs.first()
        provideContent {
            val prefs by store.prefs.collectAsState(initial)
            WideContent(prefs)
        }
    }
}

private fun style(size: Int, color: Color = White, bold: Boolean = false, align: TextAlign = TextAlign.Start) =
    TextStyle(
        color = ColorProvider(color),
        fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        textAlign = align,
    )

private fun Prefs.status(context: Context): String {
    val reading = reading ?: return "No reading yet"
    val time = DateFormat.getTimeFormat(context).format(Date(reading.atMillis))
    return if (reading.dbm == null) "Not found $time" else "${proximityPercent(readingLevel ?: reading.dbm)}% at $time"
}

private fun Prefs.spoken(context: Context): String {
    val target = target ?: return "Signal meter. No device chosen."
    val label = targetLabel
    val dbm = reading?.dbm ?: return "$label. ${status(context)}"
    return "$label, $dbm dBm, ${reading.trend.label(typeOf(target.key))}, ${status(context)}"
}

@Composable
fun CompactContent(prefs: Prefs) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dbm = prefs.reading?.dbm
    val gauge: Dp = minOf(size.width - 20.dp, size.height - 54.dp).coerceIn(48.dp, 220.dp)
    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics { contentDescription = prefs.spoken(context) }
            .clickable(actionStartActivity<MainActivity>()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            prefs.targetLabel ?: "Signal Meter",
            style = style(14, bold = true, align = TextAlign.Center),
            maxLines = 1,
        )
        Box(contentAlignment = Alignment.Center) {
            Image(ImageProvider(arcBitmap(context, gauge, prefs.readingLevel)), null, GlanceModifier.size(gauge))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val big = (gauge.value * 0.24f).toInt()
                Text(dbm?.toString() ?: "--", style = style(big, bold = true), maxLines = 1)
                Text(
                    if (dbm == null) "dBm" else "dBm ${prefs.reading.trend.arrow}",
                    style = style((gauge.value * 0.13f).toInt().coerceAtLeast(10), Muted, bold = true),
                    maxLines = 1,
                )
            }
        }
        Text(
            if (prefs.target == null) "Tap to pick a device" else prefs.status(context),
            style = style(12, Muted, align = TextAlign.Center),
            maxLines = 1,
        )
    }
}

@Composable
fun WideContent(prefs: Prefs) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dbm = prefs.reading?.dbm
    val roomy = size.height >= 64.dp
    val barWidth = (size.width - 172.dp).coerceIn(60.dp, 400.dp)
    Row(
        modifier = GlanceModifier.fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .padding(start = 16.dp, end = 6.dp)
            .semantics { contentDescription = prefs.spoken(context) }
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.width(barWidth), verticalAlignment = Alignment.CenterVertically) {
            Text(prefs.targetLabel ?: "Pick a device", style = style(14, bold = true), maxLines = 1)
            Spacer(GlanceModifier.height(4.dp))
            Image(
                ImageProvider(barBitmap(context, barWidth, prefs.readingLevel)),
                null,
                GlanceModifier.width(barWidth).height(8.dp),
            )
            if (roomy && prefs.target != null) {
                Spacer(GlanceModifier.height(2.dp))
                Text(prefs.status(context).substringAfter("% "), style = style(12, Muted), maxLines = 1)
            }
        }
        Column(
            GlanceModifier.defaultWeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (dbm == null) "--" else "$dbm ${prefs.reading.trend.arrow}",
                style = style(22, bold = true, align = TextAlign.Center),
                modifier = GlanceModifier.fillMaxWidth(),
                maxLines = 1,
            )
            Text(
                prefs.readingLevel?.let { "dBm · ${proximityPercent(it)}%" } ?: "dBm",
                style = style(11, Muted, align = TextAlign.Center),
                modifier = GlanceModifier.fillMaxWidth(),
                maxLines = 1,
            )
        }
        Box(
            modifier = GlanceModifier.size(48.dp).clickable(
                if (prefs.target == null) actionStartActivity<MainActivity>() else actionStartActivity<RefreshActivity>(),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = GlanceModifier.size(40.dp).background(ImageProvider(R.drawable.widget_button)),
                contentAlignment = Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_refresh), "Refresh reading", GlanceModifier.size(22.dp))
            }
        }
    }
}

private fun paint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeWidth = width
    this.color = color
}

private fun arcBitmap(context: Context, size: Dp, level: Int?): Bitmap {
    val px = (size.value * context.resources.displayMetrics.density).toInt().coerceIn(1, 640)
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val stroke = px * 0.1f
    val oval = RectF(stroke / 2, stroke / 2, px - stroke / 2, px - stroke / 2)
    val canvas = Canvas(bitmap)
    canvas.drawArc(oval, 150f, 240f, false, paint(Track.toArgb(), stroke))
    if (level != null) {
        val sweep = 240f * proximityPercent(level) / 100f
        canvas.drawArc(oval, 150f, sweep.coerceAtLeast(1f), false, paint(Zone.of(level).argb.toInt(), stroke))
    }
    return bitmap
}

private fun barBitmap(context: Context, width: Dp, level: Int?): Bitmap {
    val density = context.resources.displayMetrics.density
    val w = (width.value * density).toInt().coerceIn(1, 1200)
    val h = (8 * density).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val r = h / 2f
    canvas.drawLine(r, r, w - r, r, paint(Track.toArgb(), h.toFloat()))
    if (level != null) {
        val end = r + (w - 2 * r) * proximityPercent(level) / 100f
        canvas.drawLine(r, r, end, r, paint(Zone.of(level).argb.toInt(), h.toFloat()))
    }
    return bitmap
}
