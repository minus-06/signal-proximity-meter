package com.minus.signalmeter.data

import android.content.Context
import com.minus.signalmeter.AT_PLACE_METERS
import com.minus.signalmeter.cancelWhereNotice
import com.minus.signalmeter.showWhereNotice
import com.minus.signalmeter.signalApp
import kotlinx.coroutines.flow.first

/** Saves when and where a Bluetooth device was last with this phone, if the user turned that on. */
suspend fun Context.recordPlace(key: String, name: String?, connected: Boolean) {
    val store = signalApp.store
    val prefs = store.prefs.first()
    // Phones also make short, nameless links that would only fill the list with addresses.
    if (!prefs.rememberPlaces || name.isNullOrBlank()) return
    val now = System.currentTimeMillis()
    val known = prefs.places[key] ?: prefs.places.values.firstOrNull { isTwin(name, it.name) }
    val place = DevicePlace(known?.key ?: key, known?.name ?: name, now)
    // The time is saved first, so it survives even if no location arrives.
    store.savePlace(place, clearNote = connected)
    if (connected) {
        cancelWhereNotice(place.key)
    } else if (prefs.askWhere && place.key == key) {
        // A second, low-energy link can drop while the device itself stays connected.
        showWhereNotice(place.key, prefs.aliases[place.key] ?: place.name)
    }
    // Some watches reconnect all day; once a minute is enough and saves battery.
    if (known?.spot != null && now - known.spot.at in 0..60_000 && known.spot.accuracy <= AT_PLACE_METERS) return
    improvingSpot { store.savePlace(place.copy(spot = it)) }
}
