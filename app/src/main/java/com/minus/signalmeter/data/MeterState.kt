package com.minus.signalmeter.data

/** Later entries are listed first. */
enum class Link(val label: String) { NONE(""), CONNECTED("Connected"), INTERNET("Internet now") }

/** [dbm] is null for a connected device that hides its signal, as most earbuds do while in use. */
data class ScannedDevice(
    val key: String,
    val type: SignalType,
    val name: String?,
    val detail: String,
    val dbm: Int?,
    val link: Link = Link.NONE,
)

data class MeterState(
    val target: Target? = null,
    val label: String = "",
    /** The value shown on the gauge: smoothed, or raw when smoothing is off. */
    val dbm: Int? = null,
    val rawDbm: Int? = null,
    val trend: Trend = Trend.STEADY,
    /** x is 0..1 across the last 30 seconds (1 = now), y is on the shared zone scale. */
    val history: List<Pair<Float, Float>> = emptyList(),
    val live: Boolean = false,
    val samples: Int = 0,
    val secondsSinceSeen: Int? = null,
    /** The target is a Wi-Fi network that Android only lets us re-scan occasionally. */
    val slowWifi: Boolean = false,
) {
    /** [dbm] on the shared zone scale. */
    val level: Int? get() = dbm?.let { target?.type?.level(it) }
}
