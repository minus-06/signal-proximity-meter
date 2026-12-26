package com.minus.signalmeter.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import com.minus.signalmeter.AT_PLACE_METERS
import com.minus.signalmeter.data.Spot
import java.util.Locale
import kotlin.math.roundToInt

private val DIRECTIONS = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")

/** How far the saved place is, measured between two GPS positions and never from Bluetooth signal. */
fun placeText(spot: Spot, here: Location): String {
    val result = FloatArray(2)
    Location.distanceBetween(here.latitude, here.longitude, spot.latitude, spot.longitude, result)
    val (meters, bearing) = result
    if (meters <= maxOf(AT_PLACE_METERS, here.accuracy + spot.accuracy)) return "You're at this place"
    val distance = if (meters < 1000) "${(meters / 10).roundToInt() * 10} m" else String.format(Locale.US, "%.1f km", meters / 1000)
    return "About $distance ${DIRECTIONS[((bearing + 360) / 45).roundToInt() % 8]} of you"
}

internal fun Context.openInMaps(spot: Spot, label: String) {
    val point = "${spot.latitude},${spot.longitude}"
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$point?q=$point(${Uri.encode(label)})")))
    } catch (_: ActivityNotFoundException) {
        // No maps app installed.
    }
}
