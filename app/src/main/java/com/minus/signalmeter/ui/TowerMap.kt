package com.minus.signalmeter.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri

/** shortcut: opens on the 4G layer, where the map has most data; pass the live type if 5G matters. */
fun towerMapUrl(plmn: String, latitude: Double, longitude: Double): String =
    "https://www.cellmapper.net/map?MCC=${plmn.take(3)}&MNC=${plmn.drop(3).toInt()}&type=LTE" +
        "&latitude=$latitude&longitude=$longitude&zoom=15"

internal fun Context.openTowerMap(plmn: String, here: Location) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(towerMapUrl(plmn, here.latitude, here.longitude))))
    } catch (_: ActivityNotFoundException) {
        // No browser installed.
    }
}
