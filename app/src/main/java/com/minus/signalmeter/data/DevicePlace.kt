package com.minus.signalmeter.data

import org.json.JSONException
import org.json.JSONObject

/** Where the phone was, from its own location. [at] is wall-clock milliseconds. */
data class Spot(val latitude: Double, val longitude: Double, val accuracy: Float, val at: Long)

/**
 * The last time a Bluetooth device connected to or left this phone. [spot] can be older than [seenAt].
 * [note] is the user's own words for where it is.
 */
data class DevicePlace(val key: String, val name: String, val seenAt: Long, val spot: Spot? = null, val note: String? = null) {
    fun encode(): String = JSONObject().put("name", name).put("seen", seenAt).putOpt("note", note).apply {
        spot?.let { put("lat", it.latitude).put("lon", it.longitude).put("acc", it.accuracy.toDouble()).put("at", it.at) }
    }.toString()

    companion object {
        fun decode(key: String, text: String): DevicePlace? = try {
            JSONObject(text).run {
                val spot = if (has("lat")) {
                    Spot(getDouble("lat"), getDouble("lon"), getDouble("acc").toFloat(), getLong("at"))
                } else {
                    null
                }
                DevicePlace(key, getString("name"), getLong("seen"), spot, if (has("note")) getString("note") else null)
            }
        } catch (_: JSONException) {
            null
        }
    }
}

/** What the phone can tell about a device right now. Both empty means it can't hear it at all. */
data class FindStatus(val connected: Boolean = false, val dbm: Int? = null)

fun findStatus(place: DevicePlace, devices: List<ScannedDevice>): FindStatus {
    val matches = devices.filter {
        it.type == SignalType.BLE && (it.key == place.key || (it.name != null && plainName(it.name) == plainName(place.name)))
    }
    return FindStatus(connected = matches.any { it.link != Link.NONE }, dbm = matches.mapNotNull { it.dbm }.maxOrNull())
}

/** True when [name] is the second, low-energy link of a device already [known]. */
fun isTwin(name: String, known: String) = name != known && name.startsWith("LE", ignoreCase = true) && plainName(name) == plainName(known)

/** Earbuds often broadcast under another address and a name like "LE_WF-1000XM5", so names must match too. */
private fun plainName(name: String) = name.trim().lowercase().removePrefix("le_").removePrefix("le-")
