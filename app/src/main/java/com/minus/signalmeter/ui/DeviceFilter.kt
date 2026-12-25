package com.minus.signalmeter.ui

import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.typeOf

/** A list row; [dbm] is null when there is no signal reading to show. */
data class DeviceRow(
    val key: String,
    val type: SignalType,
    val title: String,
    val originalName: String,
    val detail: String,
    val dbm: Int?,
    val favorite: Boolean,
    val link: Link = Link.NONE,
)

enum class DeviceFilter(val label: String) { ALL("All"), BLE("BLE"), WIFI("Wi-Fi"), CELL("Mobile"), FAVORITES("Favorites") }

/** Keeps the scanner's order, connected and then strongest first; favourites out of range go last. */
fun deviceRows(devices: List<ScannedDevice>, prefs: Prefs, filter: DeviceFilter, query: String): List<DeviceRow> {
    val nearby = devices.map {
        val original = it.name ?: if (it.type == SignalType.WIFI) "Hidden network" else it.detail
        DeviceRow(
            key = it.key,
            type = it.type,
            title = prefs.aliases[it.key] ?: original,
            originalName = original,
            detail = when {
                it.dbm == null -> "Signal hidden"
                original == it.detail -> "No name shared"
                else -> it.detail
            },
            dbm = it.dbm,
            favorite = it.key in prefs.favorites,
            link = it.link,
        )
    }
    val nearbyKeys = nearby.map { it.key }.toSet()
    val away = prefs.favorites.filterKeys { it !in nearbyKeys }.map { (key, name) ->
        DeviceRow(key, typeOf(key), prefs.aliases[key] ?: name, name, "Not in range", null, true)
    }
    val rows = when (filter) {
        DeviceFilter.ALL -> nearby
        DeviceFilter.BLE -> nearby.filter { it.type == SignalType.BLE }
        DeviceFilter.WIFI -> nearby.filter { it.type == SignalType.WIFI }
        DeviceFilter.CELL -> nearby.filter { it.type == SignalType.CELL }
        DeviceFilter.FAVORITES -> nearby.filter { it.favorite } + away
    }
    val q = query.trim()
    return if (q.isEmpty()) {
        rows
    } else {
        rows.filter { row -> listOf(row.title, row.originalName, row.detail).any { it.contains(q, ignoreCase = true) } }
    }
}
