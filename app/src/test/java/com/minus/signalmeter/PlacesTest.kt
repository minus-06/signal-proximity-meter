package com.minus.signalmeter

import android.app.Application
import android.location.Location
import com.minus.signalmeter.data.DevicePlace
import com.minus.signalmeter.data.FindStatus
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Spot
import com.minus.signalmeter.data.findStatus
import com.minus.signalmeter.data.isTwin
import com.minus.signalmeter.feedback.FindSound
import com.minus.signalmeter.ui.placeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlacesTest {
    private val spot = Spot(3.1390, 101.6869, 12f, 5)
    private val sony = DevicePlace("ble:AA", "WF-1000XM5", 10, spot)

    private fun heard(key: String, name: String?, dbm: Int?, link: Link = Link.NONE) =
        ScannedDevice(key, SignalType.BLE, name, "", dbm, link)

    @Test fun placeSurvivesStorage() {
        assertEquals(sony, DevicePlace.decode(sony.key, sony.encode()))
        assertEquals("top drawer", DevicePlace.decode("k", sony.copy(note = "top drawer").encode())!!.note)
        val noSpot = sony.copy(name = "Keys \"home\"", spot = null)
        assertEquals(noSpot, DevicePlace.decode(noSpot.key, noSpot.encode()))
        assertNull(DevicePlace.decode("x", "broken"))
    }

    @Test fun findsByAddressOrLowEnergyName() {
        assertEquals(FindStatus(), findStatus(sony, listOf(heard("ble:BB", "Speaker", -50), heard("ble:CC", null, -40))))
        assertEquals(FindStatus(dbm = -62), findStatus(sony, listOf(heard("ble:77", "LE_WF-1000XM5", -62))))
        assertEquals(FindStatus(connected = true), findStatus(sony, listOf(heard("ble:AA", "WF-1000XM5", null, Link.CONNECTED))))
        assertTrue(isTwin("LE_WF-1000XM5", "WF-1000XM5"))
        assertFalse(isTwin("WF-1000XM5", "WF-1000XM5"))
    }

    @Test fun soundFollowsWhatIsPossible() {
        val sound = FindSound("ble:AA")
        assertNull(sound.input(FindStatus()).level)
        assertEquals(-62, sound.input(FindStatus(dbm = -62)).level)
        assertTrue(sound.copy(ring = true).input(FindStatus(connected = true)).sound)
        // Ringing stops by itself when the earbuds disconnect, instead of blaring from the phone.
        assertNull(sound.copy(ring = true).input(FindStatus()).level)
    }

    @Test fun describesTheWayBack() {
        fun from(lat: Double, lon: Double) =
            placeText(spot, Location("gps").apply { latitude = lat; longitude = lon; accuracy = 5f })
        assertEquals("You're at this place", from(3.1391, 101.6869))
        assertEquals("About 330 m north of you", from(3.1360, 101.6869))
        assertEquals("About 2.2 km west of you", from(3.1390, 101.7069))
    }
}
