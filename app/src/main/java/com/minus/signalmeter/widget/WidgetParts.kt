package com.minus.signalmeter.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.format.DateFormat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent
import com.minus.signalmeter.data.typeOf
import java.util.Date

internal val White = Color(0xFFF4F7FA)
internal val Muted = Color(0xFFB4C0CC)
private val Track = Color(0xFF26303B)

suspend fun updateWidgets(context: Context) {
    CompactWidget().updateAll(context)
    WideWidget().updateAll(context)
}

internal fun style(size: Int, color: Color = White, bold: Boolean = false, align: TextAlign = TextAlign.Start) =
    TextStyle(
        color = ColorProvider(color),
        fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        textAlign = align,
    )

internal fun Prefs.status(context: Context): String {
    val reading = reading ?: return "No reading yet"
    val time = DateFormat.getTimeFormat(context).format(Date(reading.atMillis))
    return if (reading.dbm == null) "Not found $time" else "${proximityPercent(readingLevel ?: reading.dbm)}% at $time"
}

internal fun Prefs.spoken(context: Context): String {
    val target = target ?: return "Signal meter. No device chosen."
    val label = targetLabel
    val dbm = reading?.dbm ?: return "$label. ${status(context)}"
    return "$label, $dbm dBm, ${reading.trend.label(typeOf(target.key))}, ${status(context)}"
}

private fun paint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeWidth = width
    this.color = color
}

internal fun arcBitmap(context: Context, size: Dp, level: Int?): Bitmap {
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

internal fun barBitmap(context: Context, width: Dp, level: Int?): Bitmap {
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
