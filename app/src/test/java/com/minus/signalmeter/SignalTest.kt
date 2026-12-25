package com.minus.signalmeter

import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalTracker
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Trend
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent
import com.minus.signalmeter.data.typeOf
import com.minus.signalmeter.feedback.Feedback
import com.minus.signalmeter.ui.DeviceFilter
import com.minus.signalmeter.ui.deviceRows
import com.minus.signalmeter.ui.towerMapUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalTest {
    @Test fun zoneEdges() {
        assertTrue("Tweaks.kt: zones must be in order", WARM_FROM < HOT_FROM && HOT_FROM < RIGHT_HERE_FROM)
        val expected = mapOf(
            WARM_FROM - 1 to Zone.COLD, WARM_FROM to Zone.WARM, HOT_FROM - 1 to Zone.WARM,
            HOT_FROM to Zone.HOT, RIGHT_HERE_FROM - 1 to Zone.HOT, RIGHT_HERE_FROM to Zone.RIGHT_HERE,
        )
        expected.forEach { (dbm, zone) -> assertEquals("$dbm", zone, Zone.of(dbm)) }
    }

    @Test fun mobileUsesItsOwnScale() {
        val zones = listOf(WARM_FROM - 1, WARM_FROM, HOT_FROM, RIGHT_HERE_FROM).map { it - MOBILE_OFFSET }
            .map { Zone.of(SignalType.CELL.level(it)).label(SignalType.CELL) }
        assertEquals(listOf("Weak", "Fair", "Good", "Excellent"), zones)
        assertEquals(SignalType.CELL, typeOf("cell:sim:50212"))
    }

    @Test fun towerMapKeepsOperatorAndPlace() {
        assertEquals(
            "https://www.cellmapper.net/map?MCC=502&MNC=152&type=LTE&latitude=3.139&longitude=101.6869&zoom=15",
            towerMapUrl("502152", 3.139, 101.6869),
        )
    }

    @Test fun percentIsClamped() {
        assertEquals(listOf(0, 0, 50, 100, 100), listOf(-120, -100, -65, -30, -10).map(::proximityPercent))
    }

    @Test fun emaSmoothsAndReseedsAfterGap() {
        val t = SignalTracker()
        t.add(-80, 0, 0.25f)
        t.add(-60, 100, 0.25f)
        assertEquals(-75f, t.last!!.smoothed, 0.001f)
        assertEquals(-60, t.last!!.raw)
        t.add(-50, 10_000, 0.25f)
        assertEquals(-50f, t.last!!.smoothed, 0.001f)
    }

    @Test fun trendFollowsMovement() {
        fun walk(step: Int) = SignalTracker().apply { repeat(12) { add(-70 + it * step, it * 500L, 0.25f) } }.trend()
        assertEquals(Trend.CLOSER, walk(1))
        assertEquals(Trend.FARTHER, walk(-1))
        assertEquals(Trend.STEADY, walk(0))
    }

    @Test fun historyKeepsThirtySeconds() {
        val t = SignalTracker()
        repeat(60) { t.add(-60, it * 1000L, 0.25f) }
        assertEquals(31, t.history(59_000).size)
    }

    @Test fun feedbackSpeedsUpAndZonesDoNotChatter() {
        assertTrue(Feedback.intervalMs(90) < Feedback.intervalMs(10))
        assertTrue(Feedback.pitchHz(90) > Feedback.pitchHz(10))
        assertEquals(Zone.WARM, Feedback.settle(Zone.WARM, HOT_FROM))
        assertEquals(Zone.HOT, Feedback.settle(Zone.WARM, HOT_FROM + 1))
        assertEquals(Zone.HOT, Feedback.settle(Zone.HOT, HOT_FROM - 1))
        assertEquals(Zone.WARM, Feedback.settle(Zone.HOT, HOT_FROM - 2))
    }

    @Test fun deviceListFiltersAndKeepsAwayFavorites() {
        val devices = listOf(
            ScannedDevice("wifi:1", SignalType.WIFI, "Home", "5 GHz · 1", -50),
            ScannedDevice("ble:2", SignalType.BLE, null, "AA:BB", -70),
        )
        val prefs = Prefs(aliases = mapOf("ble:2" to "Keys"), favorites = mapOf("ble:3" to "Earbuds"))
        fun titles(f: DeviceFilter, q: String = "") = deviceRows(devices, prefs, f, q).map { it.title }
        assertEquals(listOf("Home", "Keys"), titles(DeviceFilter.ALL))
        assertEquals(listOf("Keys"), titles(DeviceFilter.ALL, "aa:"))
        assertEquals(listOf("Earbuds"), titles(DeviceFilter.FAVORITES))
    }
}
