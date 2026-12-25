package com.minus.signalmeter

import android.app.Application
import com.minus.signalmeter.data.ConnectionEntry
import com.minus.signalmeter.data.ConnectionLog
import com.minus.signalmeter.data.InternetLink
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.SpeedResult
import com.minus.signalmeter.data.lineAdvice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HistoryTest {
    @get:Rule val folder = TemporaryFolder()
    private val minute = 60_000L
    private val digi = InternetLink("cell:sim:50216", "CelcomDigi")

    private fun line(key: String, label: String, dbm: Int? = null) = ConnectionEntry(key, label, 0, 0, dbm)

    @Test fun logGroupsSwitchesAndSurvivesRestart() {
        val file = File(folder.root, "history.json")
        val log = ConnectionLog(file)
        val home = line("wifi:a", "Rumah 5G", -50)
        log.update(listOf(home), 1 * minute)
        // Same router on its other band, then a switch to mobile, then home again much later.
        log.update(listOf(line("wifi:b", "Rumah 5G", -60)), 2 * minute)
        log.update(listOf(line(digi.key, digi.label, -90)), 3 * minute)
        log.addSpeed(digi, SpeedResult(5.8, 4.2, 40))
        log.update(listOf(home), 60 * minute)
        assertEquals(listOf("Rumah 5G", "CelcomDigi", "Rumah 5G"), log.entries.value.map { it.label })
        assertEquals(1 * minute to 2 * minute, log.entries.value[2].let { it.start to it.end })

        val restored = ConnectionLog(file)
        assertEquals(log.entries.value, restored.entries.value)
        assertEquals(4.2, restored.entries.value[1].steadyMbps!!, 0.001)

        restored.clear()
        assertTrue(ConnectionLog(file).entries.value.isEmpty())
        file.writeText("not json")
        assertTrue(ConnectionLog(file).entries.value.isEmpty())
    }

    private fun sim(plmn: String, name: String, dbm: Int, link: Link = Link.CONNECTED) =
        ScannedDevice("cell:sim:$plmn", SignalType.CELL, name, "4G", dbm, link)

    private fun tested(key: String, label: String, steady: Double) = ConnectionEntry(key, label, 0, 0, null, steady, steady)

    private fun advice(devices: List<ScannedDevice>, vararg history: ConnectionEntry, current: InternetLink? = digi) =
        lineAdvice(current, devices, history.toList(), minute)

    @Test fun suggestsTheFasterTestedLine() {
        val devices = listOf(sim("50216", "CelcomDigi", -85, Link.INTERNET), sim("50212", "Maxis", -95))
        val result = advice(devices, tested("cell:sim:50216", "CelcomDigi", 4.0), tested("cell:sim:50212", "Maxis", 30.0))
        assertEquals("Try Maxis", result.title)
        assertTrue(result.better)
    }

    @Test fun suggestsAnUntestedLineWithStrongerSignal() {
        val devices = listOf(sim("50216", "CelcomDigi", -110, Link.INTERNET), sim("50212", "Maxis", -90))
        assertEquals("Try Maxis", advice(devices).title)
    }

    @Test fun suggestsOnlyWifiUsedBefore() {
        val wifi = ScannedDevice("wifi:a", SignalType.WIFI, "Cafe", "5 GHz", -55)
        val devices = listOf(sim("50216", "CelcomDigi", -85, Link.INTERNET), wifi)
        val slow = tested("cell:sim:50216", "CelcomDigi", 2.0)
        assertEquals("Strong signal, slow internet", advice(devices, slow).title)
        assertEquals("Try Cafe", advice(devices, slow, line("wifi:a", "Cafe")).title)
    }

    @Test fun explainsTheCurrentLine() {
        val weak = listOf(sim("50216", "CelcomDigi", -118, Link.INTERNET))
        val strong = listOf(sim("50216", "CelcomDigi", -80, Link.INTERNET))
        assertEquals("Move to a better spot", advice(weak, tested(digi.key, digi.label, 2.0)).title)
        assertEquals("Test CelcomDigi first", advice(strong).title)
        assertEquals("CelcomDigi is your best line here", advice(strong, tested(digi.key, digi.label, 40.0)).title)
        assertEquals("No line to suggest", advice(emptyList(), current = null).title)
    }
}
