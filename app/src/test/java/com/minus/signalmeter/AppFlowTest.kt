package com.minus.signalmeter

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanResult
import android.content.Context
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Target
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBluetoothLeScanner
import java.time.Duration

/** Starts the real app and feeds it simulated Bluetooth packets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppFlowTest {
    private val app: SignalApp = ApplicationProvider.getApplicationContext()
    private val adapter: BluetoothAdapter = app.getSystemService(BluetoothManager::class.java).adapter
    private val address = "C4:11:22:33:44:55"

    private fun scanner(): ShadowBluetoothLeScanner = Shadow.extract(adapter.bluetoothLeScanner)

    private fun waitFor(what: String, check: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            if (check()) return
            Thread.sleep(50)
        }
        throw AssertionError("Timed out: $what")
    }

    @Suppress("DEPRECATION")
    private fun hear(rssi: Int) = scanner().scanCallbacks.forEach {
        it.onScanResult(1, ScanResult(adapter.getRemoteDevice(address), null, rssi, 0))
    }

    @Test fun permissionThenScanLockAndWidget() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("prefs") { app.repository.prefs.value != null }
        assertTrue(app.repository.devices.value.isEmpty())

        shadowOf(app).grantPermissions(
            Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_WIFI_STATE, Manifest.permission.CHANGE_WIFI_STATE,
        )
        shadowOf(adapter).setEnabled(true)
        shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager).setLocationEnabled(true)
        waitFor("scan start") { scanner().scanCallbacks.isNotEmpty() }

        waitFor("device listed") { hear(-70); app.repository.devices.value.any { it.type == SignalType.BLE } }
        runBlocking { app.store.lock(Target("ble:$address", "Tile")); app.store.setHaptics(true); app.store.setSound(true) }
        waitFor("meter live") { hear(-55); app.repository.meter.value.let { it.live && (it.dbm ?: 0) in -58..-55 } }

        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        waitFor("widget reading") { app.repository.prefs.value?.reading?.dbm?.let { it in -58..-55 } == true }
        waitFor("scan stopped in background") { scanner().scanCallbacks.isEmpty() }

        // What the widget's Refresh button runs: once with the device nearby, once without.
        val near = CoroutineScope(Dispatchers.Default).async { app.repository.measureOnce() }
        waitFor("refreshed") { hear(-45); near.isCompleted }
        assertTrue(runBlocking { near.await() })
        waitFor("widget sees closer") { app.repository.prefs.value?.reading?.dbm?.let { it > -52 } == true }
        assertEquals("↑", app.repository.prefs.value!!.reading!!.trend.arrow)

        val gone = CoroutineScope(Dispatchers.Default).async { app.repository.measureOnce() }
        waitFor("gave up") { gone.isCompleted }
        waitFor("widget says not found") { app.repository.prefs.value?.reading?.let { it.dbm == null } == true }
    }
}
