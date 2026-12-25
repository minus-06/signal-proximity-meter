package com.minus.signalmeter.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import com.minus.signalmeter.MainActivity
import com.minus.signalmeter.R
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.proximityPercent
import com.minus.signalmeter.signalApp
import kotlinx.coroutines.flow.first

class WideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WideWidget()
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
