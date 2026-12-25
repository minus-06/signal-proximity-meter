package com.minus.signalmeter.data

import com.minus.signalmeter.ENOUGH_MBPS

data class LineAdvice(val title: String, val detail: String, val better: Boolean)

/**
 * Suggests the best line among the ones this phone can use: its SIMs and Wi-Fi it has joined before.
 * It can't judge operators without a SIM in the phone, because Android doesn't report them.
 */
fun lineAdvice(
    current: InternetLink?,
    devices: List<ScannedDevice>,
    history: List<ConnectionEntry>,
    now: Long,
): LineAdvice {
    fun speedOf(key: String, label: String) = history.firstOrNull {
        it.steadyMbps != null && it.sameLine(key, label) && now - it.end < SPEED_VALID_MS
    }?.steadyMbps

    fun level(d: ScannedDevice) = d.dbm?.let(d.type::level) ?: MIN_DBM

    val usable = devices.filter { device ->
        val name = device.name ?: return@filter false
        device.key != current?.key && when (device.type) {
            SignalType.CELL -> device.key.startsWith(SIM_KEY)
            SignalType.WIFI -> name != current?.label && level(device) >= Zone.WARM.floorDbm &&
                history.any { it.sameLine(device.key, name) }
            SignalType.BLE -> false
        }
    }
    val here = devices.firstOrNull { it.key == current?.key }
    val speedNow = current?.let { speedOf(it.key, it.label) }

    val tested = usable.mapNotNull { d -> speedOf(d.key, d.name!!)?.let { d.name to it } }.maxByOrNull { it.second }
    if (tested != null && speedNow != null && tested.second >= speedNow * 1.5) {
        return LineAdvice(
            "Try ${tested.first}",
            "It held ${mbpsText(tested.second)} Mbps in its last test. ${current.label} held ${mbpsText(speedNow)} Mbps.",
            better = true,
        )
    }
    val stronger = usable.maxByOrNull(::level)
    if (stronger != null && speedOf(stronger.key, stronger.name!!) == null) {
        // Only like with like: Wi-Fi and mobile signal don't compare directly.
        val sameKind = here != null && here.type == stronger.type && level(stronger) >= level(here) + 8
        val slow = speedNow != null && speedNow < ENOUGH_MBPS
        if (current == null || sameKind || slow) {
            val why = when {
                current == null -> "You're offline and ${stronger.name} is in range."
                sameKind -> "Its signal is stronger here: ${stronger.dbm} dBm against ${here!!.dbm} dBm."
                else -> "${current.label} is slow right now."
            }
            return LineAdvice("Try ${stronger.name}", "$why Switch to it, then test again to compare.", better = true)
        }
    }
    if (current == null) {
        return LineAdvice("No line to suggest", "Turn on mobile data or join a Wi-Fi network.", better = false)
    }
    val weak = here != null && level(here) < Zone.HOT.floorDbm
    return when {
        speedNow != null && speedNow < ENOUGH_MBPS && weak -> LineAdvice(
            "Move to a better spot",
            "${current.label} is slow and its signal is weak here. Lock it to the meter and walk until it rises.",
            better = false,
        )
        speedNow != null && speedNow < ENOUGH_MBPS && here != null -> LineAdvice(
            "Strong signal, slow internet",
            "Moving won't help much. The network may be busy or your plan may have a limit. Try another time or line.",
            better = false,
        )
        weak -> LineAdvice(
            "Signal could be better",
            "Lock ${current.label} to the meter and walk around to find a stronger spot.",
            better = false,
        )
        speedNow == null -> LineAdvice(
            "Test ${current.label} first",
            "Test each line you have once, and the fastest one is suggested here.",
            better = false,
        )
        else -> LineAdvice("${current.label} is your best line here", "It's fast enough for HD video.", better = false)
    }
}

private const val SPEED_VALID_MS = 30L * 24 * 60 * 60_000
