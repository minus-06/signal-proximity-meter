package com.minus.signalmeter.data

import com.minus.signalmeter.DEFAULT_ALPHA

data class Target(val key: String, val name: String) {
    val type: SignalType get() = typeOf(key)
}

fun typeOf(key: String): SignalType = when {
    key.startsWith("wifi:") -> SignalType.WIFI
    key.startsWith("cell:") -> SignalType.CELL
    else -> SignalType.BLE
}

/** Last reading shown on the widgets. [dbm] is null when the device could not be found. */
data class WidgetReading(val dbm: Int?, val trend: Trend, val atMillis: Long)

data class Prefs(
    val target: Target? = null,
    val aliases: Map<String, String> = emptyMap(),
    /** Favourite device key to the name it had when it was starred. */
    val favorites: Map<String, String> = emptyMap(),
    val smoothing: Boolean = true,
    val alpha: Float = DEFAULT_ALPHA,
    val showRaw: Boolean = false,
    val sound: Boolean = false,
    val haptics: Boolean = false,
    val background: BackgroundMode = BackgroundMode.OFF,
    val rememberPlaces: Boolean = false,
    /** Ask in a notification where a device was put when it disconnects. */
    val askWhere: Boolean = false,
    /** Device key to where it was last connected. */
    val places: Map<String, DevicePlace> = emptyMap(),
    val reading: WidgetReading? = null,
) {
    /** The widget reading on the shared zone scale. */
    val readingLevel: Int? get() = reading?.dbm?.let { target?.type?.level(it) }
    val targetLabel: String? get() = target?.let { aliases[it.key] ?: it.name }
}
