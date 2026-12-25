package com.minus.signalmeter.data

import com.minus.signalmeter.AppNeed
import java.util.Locale

/** Bytes received so far, [seconds] into the download. */
data class SpeedPoint(val seconds: Double, val bytes: Long)

data class SpeedResult(
    val downloadMbps: Double,
    /** The speed it held at least four fifths of the time, which is what keeps a video from stopping. */
    val steadyMbps: Double,
    val delayMs: Int,
) {
    val steadiness: String
        get() = when {
            steadyMbps >= downloadMbps * 0.7 -> "Steady"
            steadyMbps >= downloadMbps * 0.4 -> "Some dips"
            else -> "Unsteady"
        }
}

fun speedResult(points: List<SpeedPoint>, delayMs: Int): SpeedResult {
    // The first second is slow on every connection while it ramps up.
    val warmUp = if (points.last().seconds > 2) 1.0 else 0.0
    val used = points.filter { it.seconds >= warmUp }
    val average = mbps(used.first(), used.last())
    val rates = used.zipWithNext().filter { (a, b) -> b.seconds - a.seconds >= 0.25 }.map { (a, b) -> mbps(a, b) }.sorted()
    val steady = rates.getOrNull(rates.size / 5) ?: average
    return SpeedResult(average, minOf(steady, average), delayMs)
}

fun mbps(from: SpeedPoint, to: SpeedPoint): Double {
    val seconds = to.seconds - from.seconds
    return if (seconds <= 0) 0.0 else (to.bytes - from.bytes) * 8 / 1_000_000.0 / seconds
}

fun mbpsText(mbps: Double): String = String.format(Locale.US, if (mbps < 10) "%.1f" else "%.0f", mbps)

fun AppNeed.best(mbps: Double): String = levels.firstOrNull { mbps >= it.first }?.second ?: "Too slow"
