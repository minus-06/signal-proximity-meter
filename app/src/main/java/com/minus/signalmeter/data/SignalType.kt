package com.minus.signalmeter.data

import com.minus.signalmeter.MOBILE_OFFSET

/**
 * Zones and percent use one -100..-30 scale. Mobile signal is measured differently (RSRP) and runs
 * about 30 dB lower for the same quality, so [level] shifts it onto that scale. Always show plain dBm.
 */
enum class SignalType(val label: String, val offset: Int = 0) {
    BLE("BLE"), WIFI("Wi-Fi"), CELL("Mobile", MOBILE_OFFSET);

    fun level(dbm: Int): Int = dbm + offset
}
