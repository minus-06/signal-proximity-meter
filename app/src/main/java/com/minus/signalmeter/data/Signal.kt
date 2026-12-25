package com.minus.signalmeter.data

import kotlin.math.roundToInt

const val MIN_DBM = -100
const val MAX_DBM = -30
const val HISTORY_MS = 30_000L

/**
 * Zones and percent use one -100..-30 scale. Mobile signal is measured differently (RSRP) and runs
 * about 30 dB lower for the same quality, so [level] shifts it onto that scale. Always show plain dBm.
 */
enum class SignalType(val label: String, val offset: Int = 0) {
    BLE("BLE"), WIFI("Wi-Fi"), CELL("Mobile", 30);

    fun level(dbm: Int): Int = dbm + offset
}

enum class Trend(val arrow: String, private val label: String, private val cellLabel: String) {
    CLOSER("↑", "Getting closer", "Getting stronger"),
    STEADY("→", "Steady", "Steady"),
    FARTHER("↓", "Moving away", "Getting weaker");

    fun label(type: SignalType) = if (type == SignalType.CELL) cellLabel else label
}

/** Zones are picked from the rounded dBm, so the label always agrees with the number shown. */
enum class Zone(private val label: String, private val cellLabel: String, val floorDbm: Int, val argb: Long) {
    COLD("Cold", "Weak", Int.MIN_VALUE, 0xFF8FB4E3),
    WARM("Warm", "Fair", -84, 0xFFFFCB3D),
    HOT("Hot", "Good", -67, 0xFFFF8F45),
    RIGHT_HERE("Right here", "Excellent", -49, 0xFF2FE6A0);

    fun label(type: SignalType) = if (type == SignalType.CELL) cellLabel else label

    companion object {
        fun of(dbm: Int): Zone = entries.last { dbm >= it.floorDbm }
    }
}

/** Relative strength on the -100..-30 dBm scale. This is not a distance. */
fun proximityPercent(dbm: Int): Int =
    ((dbm - MIN_DBM) * 100f / (MAX_DBM - MIN_DBM)).roundToInt().coerceIn(0, 100)

/** One radio reading. [timeMs] is on the elapsedRealtime clock. */
data class Sample(
    val key: String,
    val type: SignalType,
    val name: String?,
    val detail: String,
    val rssi: Int,
    val timeMs: Long,
)

data class HistoryPoint(val timeMs: Long, val raw: Int, val smoothed: Float)

/** Smooths readings for one device and remembers enough of them for the trend and sparkline. */
class SignalTracker {
    private val points = ArrayDeque<HistoryPoint>()

    val last: HistoryPoint? get() = points.lastOrNull()
    val size: Int get() = points.size

    fun add(rssi: Int, timeMs: Long, alpha: Float) {
        val previous = last
        // After a gap the old average is meaningless, so start again from the new reading.
        val smoothed = if (previous == null || timeMs - previous.timeMs > RESEED_GAP_MS) {
            rssi.toFloat()
        } else {
            previous.smoothed + alpha * (rssi - previous.smoothed)
        }
        points.addLast(HistoryPoint(timeMs, rssi, smoothed))
        while (timeMs - points.first().timeMs > TREND_WINDOW_MS) points.removeFirst()
    }

    /** Compares the newest reading with the one from about three seconds earlier. */
    fun trend(): Trend {
        val now = last ?: return Trend.STEADY
        val before = points.lastOrNull { now.timeMs - it.timeMs >= TREND_LOOKBACK_MS } ?: return Trend.STEADY
        return trendOf(before.smoothed, now.smoothed)
    }

    fun history(nowMs: Long): List<HistoryPoint> = points.filter { nowMs - it.timeMs <= HISTORY_MS }

    companion object {
        private const val RESEED_GAP_MS = 5_000L
        private const val TREND_WINDOW_MS = 90_000L
        private const val TREND_LOOKBACK_MS = 3_000L

        fun trendOf(before: Float, after: Float): Trend = when {
            after - before >= 2f -> Trend.CLOSER
            after - before <= -2f -> Trend.FARTHER
            else -> Trend.STEADY
        }
    }
}
