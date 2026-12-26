package com.minus.signalmeter

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.Location
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.minus.signalmeter.data.BackgroundMode
import com.minus.signalmeter.data.ConnectionEntry
import com.minus.signalmeter.data.DevicePlace
import com.minus.signalmeter.data.FindStatus
import com.minus.signalmeter.data.InternetLink
import com.minus.signalmeter.data.LineAdvice
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.RadioStatus
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.SpeedResult
import com.minus.signalmeter.data.Spot
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.data.Trend
import com.minus.signalmeter.data.WidgetReading
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.feedback.FindSound
import com.minus.signalmeter.ui.AccessNotices
import com.minus.signalmeter.ui.DevicesScreen
import com.minus.signalmeter.ui.FindScreen
import com.minus.signalmeter.ui.HereContent
import com.minus.signalmeter.ui.HistoryScreen
import com.minus.signalmeter.ui.LastPlaces
import com.minus.signalmeter.ui.MeterScreen
import com.minus.signalmeter.ui.PlacesSetup
import com.minus.signalmeter.ui.SettingsScreen
import com.minus.signalmeter.ui.SignalTheme
import com.minus.signalmeter.ui.SpeedBadge
import com.minus.signalmeter.ui.SpeedScreen
import com.minus.signalmeter.ui.SpeedState
import com.minus.signalmeter.ui.operatorsToCompare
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
        rule.onNodeWithText(Zone.of(-58).label(SignalType.BLE)).assertIsDisplayed()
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
            ScannedDevice("wifi:1", SignalType.WIFI, "Rumah 5G", "5 GHz · 10:20:30:40:50:60", -44, Link.INTERNET),
            ScannedDevice("cell:sim:50212", SignalType.CELL, "Maxis", "4G · cell 26437122", -88, Link.CONNECTED),
            ScannedDevice("ble:7", SignalType.BLE, "Earbuds Pro", "00:11", null, Link.CONNECTED),
            ScannedDevice(keys.key, SignalType.BLE, "Tile", "C4:11:22:33:44:55", -58),
            ScannedDevice("ble:3", SignalType.BLE, "Apple device", "5F:01:02:03:04:05", -71),
            ScannedDevice("ble:4", SignalType.BLE, null, "77:01:02:03:04:05", -83),
            ScannedDevice("wifi:5", SignalType.WIFI, null, "2.4 GHz · 11:20:30:40:50:60", -94),
        )
        DevicesScreen(list, prefs, RadioStatus(), {}, { _, _, _ -> }, notices = {
            AccessNotices(RadioStatus(blePermission = true, bluetoothOn = true))
        })
    }

    private val home = InternetLink("wifi:1", "Rumah 5G")
    private val samples = listOf(3.0, 22.0, 41.0, 52.0, 48.0, 18.0, 44.0, 55.0, 51.0, 47.0, 20.0, 49.0, 56.0, 50.0, 46.0, 52.0)
    private val tested = SpeedState(result = SpeedResult(46.2, 17.5, 23), link = home, samples = samples)
    private val tip = LineAdvice("Try Maxis", "It held 30 Mbps in its last test. Rumah 5G held 18 Mbps.", better = true)

    @Composable private fun Speed(state: SpeedState, link: InternetLink? = home) = SpeedScreen(state, link, tip, {}, {}, {})

    @Test fun speedRunning() {
        shoot("speed_running") { Speed(SpeedState(running = true, samples = samples.take(9))) }
        rule.onNodeWithText("Stop").assertIsDisplayed()
    }

    @Test fun history() {
        val now = 1_798_215_000_000
        val min = 60_000L
        val entries = listOf(
            ConnectionEntry("cell:sim:50216", "CelcomDigi", now - 24 * min, now, -86, 5.8, 4.1),
            ConnectionEntry("ble:7", "Earbuds Pro", now - 50 * min, now - 30 * min),
            ConnectionEntry("wifi:1", "Rumah 5G", now - 300 * min, now - 25 * min, -48, 92.0, 71.0),
        )
        shoot("history") { HistoryScreen(entries, BackgroundMode.OFF, {}, now = now) }
        rule.onNodeWithText("5.8 Mbps").assertIsDisplayed()
    }

    private val sony = DevicePlace("ble:AA", "WF-1000XM5", 1_798_190_000_000, Spot(3.1390, 101.6869, 12f, 1_798_190_000_000))
    private val nearby = Location("gps").apply { latitude = 3.1360; longitude = 101.6869; accuracy = 6f }

    private fun find(name: String, status: FindStatus, sound: FindSound = FindSound("ble:AA")) =
        shoot(name) { FindScreen(sony, "My Sony earbuds", status, nearby, sound, {}, {}, {}) }

    @Test fun findSilent() {
        find("find_silent", FindStatus())
        rule.onNodeWithText("About 330 m north of you").performScrollTo().assertIsDisplayed()
    }

    @Test fun findWithNote() {
        shoot("find_note") {
            FindScreen(sony.copy(note = "On my bed"), "My Sony earbuds", FindStatus(), nearby, FindSound("ble:AA"), {}, {}, {})
        }
        rule.onNodeWithText("On my bed").performScrollTo().assertIsDisplayed()
    }

    @Test fun findHeard() = find("find_heard", FindStatus(dbm = -47))

    @Test fun findConnected() {
        find("find_connected", FindStatus(connected = true), FindSound("ble:AA", ring = true))
        rule.onNodeWithText("Stop ringing").assertIsDisplayed()
    }

    @Test fun lastPlaces() {
        val saved = prefs.copy(
            rememberPlaces = true,
            aliases = mapOf("ble:AA" to "My Sony earbuds"),
            places = listOf(sony, DevicePlace("ble:7", "Galaxy Watch", 1_798_180_000_000)).associateBy { it.key },
        )
        val watch = listOf(ScannedDevice("ble:7", SignalType.BLE, "Galaxy Watch", "", null, Link.CONNECTED))
        val status = RadioStatus(blePermission = true, locationPermission = true, bluetoothOn = true, locationOn = true)
        shoot("last_places") {
            HistoryScreen(emptyList(), BackgroundMode.OFF, {}) {
                LastPlaces(saved, watch, {}) { PlacesSetup(true, true, status, {}, {}) }
            }
        }
        rule.onNodeWithText("My Sony earbuds").assertIsDisplayed()
        rule.onNodeWithText("Continue").performScrollTo().assertIsDisplayed()
    }

    @Test fun lastPlacesOff() = shoot("last_places_off") {
        HistoryScreen(emptyList(), BackgroundMode.OFF, {}) { LastPlaces(Prefs(), emptyList(), {}) { PlacesSetup(false, false, RadioStatus(), {}, {}) } }
    }

    @Test fun historyEmpty() = shoot("history_empty") { HistoryScreen(emptyList(), BackgroundMode.LIVE, {}) }

    @Test fun speed() {
        shoot("speed") { Speed(tested) }
        rule.onNodeWithText("Try Maxis").assertIsDisplayed()
        rule.onNodeWithText("What Rumah 5G can handle").performScrollTo().assertIsDisplayed()
        rule.runOnUiThread { save(rule.activity.window.decorView, "speed_scrolled") }
    }

    @Test fun speedBeforeTest() = shoot("speed_empty") {
        Speed(SpeedState(error = "The internet dropped or isn't working. Check your connection and try again."), null)
    }

    @Test
    @Config(qualifiers = "w360dp-h560dp-xhdpi", fontScale = 1.3f)
    fun meterWithSpeedOnSmallPhone() {
        shoot("meter_speed_small") { MeterScreen(meter, prefs, {}, {}, {}, {}, {}, speedBadge = { SpeedBadge(tested, home) {} }) }
        rule.onNodeWithText("46 Mbps").assertIsDisplayed()
        rule.onNodeWithText("Keys").assertIsDisplayed()
    }

    @Test fun meterWithSpeed() = shoot("meter_speed") {
        MeterScreen(meter, prefs, {}, {}, {}, {}, {}, speedBadge = { SpeedBadge(tested, home) {} })
    }

    @Test fun oldSpeedIsHiddenOnAnotherConnection() {
        shoot("badge") { SpeedBadge(tested, InternetLink("cell:sim:50212", "Maxis")) {} }
        rule.onNodeWithText("Test internet").assertIsDisplayed()
    }

    @Test fun mobile() {
        shoot("mobile") {
            val list = listOf(
                ScannedDevice("cell:sim:50212", SignalType.CELL, "Maxis", "4G · cell 26437122", -88),
                ScannedDevice("cell:sim:50218", SignalType.CELL, "U Mobile", "5G · cell 7340421", -101),
                ScannedDevice("cell:4G:211:1450", SignalType.CELL, "Nearby 4G cell 211", "Operator not shared", -112),
            )
            val here = Location("gps").apply { latitude = 3.13901; longitude = 101.68692; accuracy = 6f }
            DevicesScreen(list, prefs, RadioStatus(locationPermission = true, locationOn = true), {}, { _, _, _ -> }, here = {
                HereContent(here, operatorsToCompare(list)) { _, _ -> }
            })
        }
        rule.onAllNodesWithText("Mobile")[0].performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Compare towers near you").assertIsDisplayed()
        rule.runOnUiThread { save(rule.activity.window.decorView, "mobile") }
    }

    @Test fun meterMobile() {
        val sim = Target("cell:sim:50212", "Maxis")
        shoot("meter_mobile") { Meter(meter.copy(target = sim, label = "Maxis", dbm = -88), prefs.copy(target = sim)) }
        rule.onNodeWithText(Zone.of(SignalType.CELL.level(-88)).label(SignalType.CELL)).assertIsDisplayed()
        rule.onNodeWithText("↑ Getting stronger").assertIsDisplayed()
    }

    @Test fun settings() {
        shoot("settings") { SettingsScreen(prefs, true, true, {}, {}, {}, {}, {}, {}) }
        rule.onNodeWithText("Always on").performScrollTo()
        rule.runOnUiThread { save(rule.activity.window.decorView, "settings_scrolled") }
    }

    @Test fun widgets() {
        val read = prefs.copy(reading = WidgetReading(-58, Trend.CLOSER, 0))
        val lost = prefs.copy(reading = WidgetReading(null, Trend.STEADY, 0))
        widget("widget_2x2", DpSize(160.dp, 160.dp)) { CompactContent(read) }
        widget("widget_2x2_min", DpSize(110.dp, 110.dp)) { CompactContent(read) }
        widget("widget_2x2_lost", DpSize(160.dp, 160.dp)) { CompactContent(lost) }
        widget("widget_2x2_empty", DpSize(160.dp, 160.dp)) { CompactContent(Prefs()) }
        widget("widget_4x1", DpSize(330.dp, 76.dp)) { WideContent(read) }
        val sim = Prefs(target = Target("cell:sim:50212", "Maxis"), reading = WidgetReading(-88, Trend.CLOSER, 0))
        widget("widget_4x1_mobile", DpSize(330.dp, 76.dp)) { WideContent(sim) }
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
