package com.minus.signalmeter.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

/** The connection carrying the phone's internet. [key] matches a row in the device list when known. */
data class InternetLink(val key: String, val label: String)

/** Cable, tethering and anything else without a signal to show. */
const val OTHER_LINK = "other"

/** Null when the phone is offline. [wifiKey] is the connected network, if location access reveals it. */
fun Context.internetLink(wifiKey: String?): InternetLink? {
    val connectivity = getSystemService(ConnectivityManager::class.java) ?: return null
    val network = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return null
    return when {
        network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> InternetLink(wifiKey ?: "wifi:", "Wi-Fi")
        network.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
            // With two SIMs, only one of them carries data.
            val sim = getSystemService(TelephonyManager::class.java)
                ?.createForSubscriptionId(SubscriptionManager.getDefaultDataSubscriptionId())
            val plmn = sim?.networkOperator.orEmpty()
            InternetLink(SIM_KEY + plmn, if (plmn.isEmpty()) "Mobile data" else operatorName(plmn, sim?.networkOperatorName))
        }
        else -> InternetLink(OTHER_LINK, "Internet")
    }
}
