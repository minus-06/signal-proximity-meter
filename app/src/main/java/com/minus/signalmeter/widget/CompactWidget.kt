package com.minus.signalmeter.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import com.minus.signalmeter.MainActivity
import com.minus.signalmeter.R
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.signalApp
import kotlinx.coroutines.flow.first

class CompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CompactWidget()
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
