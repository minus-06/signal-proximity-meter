package com.minus.signalmeter

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.RadioStatus
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.data.Trend
import com.minus.signalmeter.data.WidgetReading
import com.minus.signalmeter.ui.AccessNotices
import com.minus.signalmeter.ui.DevicesScreen
import com.minus.signalmeter.ui.MeterScreen
import com.minus.signalmeter.ui.SettingsScreen
import com.minus.signalmeter.ui.SignalTheme
import com.minus.signalmeter.widget.CompactContent
import com.minus.signalmeter.widget.WideContent
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.sin

/** Renders every screen and widget; pictures land in app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w393dp-h780dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val keys = Target("ble:C4:11:22:33:44:55", "Tile")
    private val prefs = Prefs(
        target = keys,
        aliases = mapOf(keys.key to "Keys"),
        favorites = mapOf(keys.key to "Tile", "ble:9" to "Earbuds"),
        sound = true,
    )
    private val meter = MeterState(
        target = keys, label = "Keys", dbm = -58, rawDbm = -61, trend = Trend.CLOSER,
        history = List(90) { it / 89f to -88f + it * 0.33f + sin(it / 5f) * 3 }, live = true, samples = 90, secondsSinceSeen = 0,
    )

    private fun save(view: View, name: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        rule.setContent { SignalTheme { Surface { Box { content() } } } }
        rule.waitForIdle()
        rule.runOnUiThread { save(rule.activity.window.decorView, name) }
    }

    @Composable private fun Meter(state: MeterState, p: Prefs = prefs) = MeterScreen(state, p, {}, {}, {}, {}, {})

    @Test fun meterHot() {
        shoot("meter_hot") { Meter(meter, prefs.copy(showRaw = true)) }
        rule.onNodeWithText("Hot").assertIsDisplayed()
        rule.onNodeWithText("Relative signal, not distance").assertIsDisplayed()
    }

    @Test fun meterLost() = shoot("meter_lost") {
        Meter(meter.copy(dbm = null, rawDbm = null, live = false, secondsSinceSeen = 14, history = meter.history.take(50)))
    }

    @Test fun meterEmpty() = shoot("meter_empty") { Meter(MeterState(), Prefs()) }

    @Test
    @Config(qualifiers = "w360dp-h560dp-xhdpi", fontScale = 1.3f)
    fun meterSmallPhoneLargeText() {
        shoot("meter_small") { Meter(meter.copy(dbm = -92, slowWifi = true), prefs.copy(showRaw = true)) }
        rule.onNodeWithText("Vibrate").assertIsDisplayed()
    }

    @Test fun devices() = shoot("devices") {
        val list = listOf(
            ScannedDevice("wifi:1", SignalType.WIFI, "Rumah 5G", "5 GHz · 10:20:30:40:50:60", -44),
            ScannedDevice(keys.key, SignalType.BLE, "Tile", "C4:11:22:33:44:55", -58),
            ScannedDevice("ble:3", SignalType.BLE, "Apple device", "5F:01:02:03:04:05", -71),
            ScannedDevice("ble:4", SignalType.BLE, null, "77:01:02:03:04:05", -83),
            ScannedDevice("wifi:5", SignalType.WIFI, null, "2.4 GHz · 11:20:30:40:50:60", -94),
        )
        DevicesScreen(list, prefs, RadioStatus(), {}, { _, _, _ -> }, notices = {
            AccessNotices(RadioStatus(blePermission = true, bluetoothOn = true))
        })
    }

    @Test fun settings() = shoot("settings") { SettingsScreen(prefs, true, true, {}, {}, {}, {}, {}, {}) }

    @Test fun widgets() {
        val read = prefs.copy(reading = WidgetReading(-58, Trend.CLOSER, 0))
        val lost = prefs.copy(reading = WidgetReading(null, Trend.STEADY, 0))
        widget("widget_2x2", DpSize(160.dp, 160.dp)) { CompactContent(read) }
        widget("widget_2x2_min", DpSize(110.dp, 110.dp)) { CompactContent(read) }
        widget("widget_2x2_lost", DpSize(160.dp, 160.dp)) { CompactContent(lost) }
        widget("widget_2x2_empty", DpSize(160.dp, 160.dp)) { CompactContent(Prefs()) }
        widget("widget_4x1", DpSize(330.dp, 76.dp)) { WideContent(read) }
        widget("widget_4x1_min", DpSize(250.dp, 48.dp)) { WideContent(read) }
        widget("widget_4x1_empty", DpSize(330.dp, 76.dp)) { WideContent(Prefs()) }
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun widget(name: String, size: DpSize, content: @Composable () -> Unit) {
        val remote = runBlocking { GlanceRemoteViews().compose(rule.activity, size, content = content) }.remoteViews
        rule.runOnUiThread {
            val density = rule.activity.resources.displayMetrics.density
            val w = (size.width.value * density).toInt()
            val h = (size.height.value * density).toInt()
            val host = FrameLayout(rule.activity)
            host.addView(remote.apply(rule.activity, host), FrameLayout.LayoutParams(w, h))
            host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            host.layout(0, 0, w, h)
            save(host, name)
        }
    }
}
