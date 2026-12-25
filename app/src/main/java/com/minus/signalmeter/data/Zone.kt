package com.minus.signalmeter.data

import com.minus.signalmeter.COLD_COLOR
import com.minus.signalmeter.HOT_COLOR
import com.minus.signalmeter.HOT_FROM
import com.minus.signalmeter.RIGHT_HERE_COLOR
import com.minus.signalmeter.RIGHT_HERE_FROM
import com.minus.signalmeter.WARM_COLOR
import com.minus.signalmeter.WARM_FROM
import kotlin.math.roundToInt

const val MIN_DBM = -100
const val MAX_DBM = -30

/** Zones are picked from the rounded dBm, so the label always agrees with the number shown. */
enum class Zone(private val label: String, private val cellLabel: String, val floorDbm: Int, val argb: Long) {
    COLD("Cold", "Weak", Int.MIN_VALUE, COLD_COLOR),
    WARM("Warm", "Fair", WARM_FROM, WARM_COLOR),
    HOT("Hot", "Good", HOT_FROM, HOT_COLOR),
    RIGHT_HERE("Right here", "Excellent", RIGHT_HERE_FROM, RIGHT_HERE_COLOR);

    fun label(type: SignalType) = if (type == SignalType.CELL) cellLabel else label

    companion object {
        fun of(dbm: Int): Zone = entries.last { dbm >= it.floorDbm }
    }
}

/** Relative strength on the -100..-30 dBm scale. This is not a distance. */
fun proximityPercent(dbm: Int): Int =
    ((dbm - MIN_DBM) * 100f / (MAX_DBM - MIN_DBM)).roundToInt().coerceIn(0, 100)
