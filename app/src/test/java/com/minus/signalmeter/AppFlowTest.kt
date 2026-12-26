package com.minus.signalmeter

import android.Manifest
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.content.pm.PackageManager
import android.os.Looper
import android.os.SystemClock
import android.telephony.TelephonyManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.minus.signalmeter.data.BackgroundMode
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.data.toSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.CellIdentityLteBuilder
import org.robolectric.shadows.CellInfoLteBuilder
import org.robolectric.shadows.CellSignalStrengthLteBuilder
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

    private fun lte(registered: Boolean, mcc: String?, mnc: String?, rsrp: Int) = CellInfoLteBuilder.newBuilder()
        .setRegistered(registered)
        .setCellIdentity(CellIdentityLteBuilder.newBuilder().setMcc(mcc).setMnc(mnc).setCi(26437122).setPci(211).setEarfcn(1450).build())
        .setCellSignalStrength(CellSignalStrengthLteBuilder.newBuilder().setRsrp(rsrp).build())
        .build()

    @Test fun permissionThenScanLockAndWidget() {
        // One SIM's network and one neighbour, in the form the modem reports them.
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_TELEPHONY, true)
        val cells = listOf(lte(true, "502", "12", -88), lte(false, null, null, -112))
        shadowOf(app.getSystemService(TelephonyManager::class.java)).setCallbackCellInfos(cells)
        val found = cells.map { it.toSample(1)!! }
        assertEquals(listOf(OPERATORS["50212"], "Nearby 4G cell 211"), found.map { it.name })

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

        waitFor("mobile listed") {
            app.repository.devices.value.filter { it.type == SignalType.CELL }.map { it.dbm } == listOf(-88, -112)
        }

        // The connected SIM stays above a Bluetooth device with a much stronger signal.
        waitFor("connected first") {
            hear(-40)
            app.repository.devices.value.let { it.any { d -> d.type == SignalType.BLE } && it.first().link != Link.NONE }
        }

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

        val missing = CoroutineScope(Dispatchers.Default).async { app.repository.measureOnce() }
        waitFor("gave up") { missing.isCompleted }
        waitFor("widget says not found") { app.repository.prefs.value?.reading?.let { it.dbm == null } == true }
        waitFor("scan stopped after refresh") { scanner().scanCallbacks.isEmpty() }
        assertNull("Off must leave no service behind", shadowOf(app).nextStartedService)

        // Always on: the service keeps listening with the app closed, until it is turned off.
        runBlocking { app.store.setBackground(BackgroundMode.LIVE) }
        waitFor("mode saved") { app.repository.prefs.value?.background == BackgroundMode.LIVE }
        val service = Robolectric.buildService(BackgroundService::class.java).create().startCommand(0, 1)
        waitFor("background scan") { scanner().scanCallbacks.isNotEmpty() }
        waitFor("background reading") { hear(-50); app.repository.meter.value.live }
        assertNotNull(shadowOf(service.get()).lastForegroundNotification)

        service.get().onStartCommand(Intent().setAction(BackgroundService.TURN_OFF), 0, 2)
        waitFor("turned off") { app.repository.prefs.value?.background == BackgroundMode.OFF }
        waitFor("service stopped") { shadowOf(service.get()).isStoppedBySelf }
        service.destroy()
        waitFor("background scan stopped") { scanner().scanCallbacks.isEmpty() }

        // The earbuds disconnect while the app is closed: nothing is saved until the user turns it on.
        val locations = shadowOf(app.getSystemService(Context.LOCATION_SERVICE) as LocationManager)
        locations.setLastKnownLocation(
            LocationManager.GPS_PROVIDER,
            Location(LocationManager.GPS_PROVIDER).apply {
                latitude = 3.139
                longitude = 101.6869
                accuracy = 9f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            },
        )
        shadowOf(adapter.getRemoteDevice(address)).setName("WF-1000XM5")
        val gone = Intent(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            .putExtra(BluetoothDevice.EXTRA_DEVICE, adapter.getRemoteDevice(address))
        app.sendBroadcast(gone)
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(500)
        assertTrue(runBlocking { app.store.prefs.first() }.places.isEmpty())

        runBlocking { app.store.setRememberPlaces(true) }
        app.sendBroadcast(gone)
        waitFor("place saved") { app.repository.prefs.value?.places?.get("ble:$address")?.spot != null }
        val place = app.repository.prefs.value!!.places.getValue("ble:$address")
        assertEquals("WF-1000XM5", place.name)
        assertEquals(101.6869, place.spot!!.longitude, 0.0001)
        // A better position replaces the rough first one, and a worse one is ignored.
        fun fix(meters: Float) = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 3.14
            longitude = 101.6869
            accuracy = meters
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        fun savedAccuracy() = app.repository.prefs.value?.places?.get("ble:$address")?.spot?.accuracy
        waitFor("rough fix") { locations.simulateLocation(fix(46f)); savedAccuracy() == 46f }
        repeat(30) {
            locations.simulateLocation(fix(60f))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        }
        assertEquals(46f, savedAccuracy())
        waitFor("better fix") { locations.simulateLocation(fix(8f)); savedAccuracy() == 8f }

        // With the question turned on, disconnecting asks, a tap answers, and reconnecting clears the note.
        val notices = shadowOf(app.getSystemService(NotificationManager::class.java))
        assertTrue(notices.allNotifications.isEmpty())
        runBlocking { app.store.setAskWhere(true) }
        app.sendBroadcast(gone)
        waitFor("question") { notices.allNotifications.isNotEmpty() }
        assertEquals(3, notices.allNotifications.single().actions.size)
        notices.allNotifications.single().actions[1].actionIntent.send()
        waitFor("note saved") { app.repository.prefs.value?.places?.get("ble:$address")?.note == QUICK_PLACES[1] }
        app.sendBroadcast(Intent(gone).setAction(BluetoothDevice.ACTION_ACL_CONNECTED))
        waitFor("note cleared") { app.repository.prefs.value?.places?.get("ble:$address")?.note == null }
        waitFor("question gone") { notices.allNotifications.isEmpty() }
        assertTrue("Saving a place must not start a scan", scanner().scanCallbacks.isEmpty())
    }
}
