package com.minus.signalmeter.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.telephony.CellIdentity
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Reads the network behind each SIM, plus the neighbouring cells the modem can hear. */
class CellScanner(private val context: Context) {

    /** Collect only while [RadioStatus.cellReady]; permission can still be pulled mid-scan. */
    @SuppressLint("MissingPermission")
    fun samples(): Flow<Sample> = callbackFlow {
        val phone = context.getSystemService(TelephonyManager::class.java)
            ?.takeIf { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY) }
        fun send(cells: List<CellInfo>) {
            val now = SystemClock.elapsedRealtime()
            cells.mapNotNull { it.toSample(now) }.forEach { trySend(it) }
        }
        launch {
            while (phone != null && isActive) {
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        phone.requestCellInfoUpdate(
                            context.mainExecutor,
                            object : TelephonyManager.CellInfoCallback() {
                                override fun onCellInfo(cells: MutableList<CellInfo>) = send(cells)
                            },
                        )
                    } else {
                        send(phone.allCellInfo.orEmpty())
                    }
                } catch (_: SecurityException) {
                    return@launch
                } catch (_: IllegalStateException) {
                }
                delay(2_000)
            }
        }
        awaitClose { }
    }
}

private class Cell(
    val generation: String,
    val dbm: Int,
    val mcc: String?,
    val mnc: String?,
    /** Full cell ID; phones only learn it for the cell they are connected to. */
    val id: Long?,
    /** Short radio code, which is all a neighbouring cell reveals. */
    val code: Int,
    val channel: Int,
)

/**
 * A SIM's network is keyed by operator, so the lock survives moving from tower to tower.
 * shortcut: two SIMs on the same operator share one row; split by subscription if that matters.
 */
fun CellInfo.toSample(nowMs: Long): Sample? {
    val cell = read() ?: return null
    // Int.MAX_VALUE is Android's "not available".
    if (cell.dbm !in -150..-20) return null
    val plmn = if (cell.mcc != null && cell.mnc != null) cell.mcc + cell.mnc else null
    if (isRegistered && plmn != null) {
        return Sample(
            key = SIM_KEY + plmn,
            type = SignalType.CELL,
            name = operatorName(plmn, alphaName()),
            detail = "Your SIM · ${cell.generation}" + cell.id?.let { " · cell $it" }.orEmpty(),
            rssi = cell.dbm,
            timeMs = nowMs,
        )
    }
    return Sample(
        key = "cell:${cell.generation}:${cell.code}:${cell.channel}",
        type = SignalType.CELL,
        name = "Nearby ${cell.generation} cell ${cell.code}",
        detail = plmn?.let { operatorName(it, null) } ?: "Operator not shared",
        rssi = cell.dbm,
        timeMs = nowMs,
    )
}

const val SIM_KEY = "cell:sim:"

@Suppress("DEPRECATION")
private fun CellInfo.read(): Cell? = when {
    this is CellInfoLte -> cellIdentity.run {
        val new = Build.VERSION.SDK_INT >= 28
        Cell(
            "4G", cellSignalStrength.dbm,
            if (new) mccString else code(mcc), if (new) mncString else code(mnc),
            ci.known(), pci, earfcn,
        )
    }
    this is CellInfoWcdma -> cellIdentity.run {
        val new = Build.VERSION.SDK_INT >= 28
        Cell(
            "3G", cellSignalStrength.dbm,
            if (new) mccString else code(mcc), if (new) mncString else code(mnc),
            cid.known(), psc, uarfcn,
        )
    }
    this is CellInfoGsm -> cellIdentity.run {
        val new = Build.VERSION.SDK_INT >= 28
        Cell(
            "2G", cellSignalStrength.dbm,
            if (new) mccString else code(mcc), if (new) mncString else code(mnc),
            cid.known(), bsic, arfcn,
        )
    }
    Build.VERSION.SDK_INT >= 29 && this is CellInfoNr -> (cellIdentity as CellIdentityNr).run {
        Cell(
            "5G", (cellSignalStrength as CellSignalStrengthNr).dbm, mccString, mncString,
            nci.takeIf { it != Long.MAX_VALUE }, pci, nrarfcn,
        )
    }
    else -> null
}

private fun Int.known(): Long? = takeIf { it != Int.MAX_VALUE }?.toLong()

private fun code(value: Int): String? = value.takeIf { it != Int.MAX_VALUE }?.let { "%02d".format(it) }

private fun CellInfo.alphaName(): String? {
    if (Build.VERSION.SDK_INT < 30) return null
    val identity: CellIdentity = cellIdentity
    return identity.operatorAlphaLong?.toString()?.takeIf { it.isNotBlank() }
}

/** Malaysian codes first, because phones still report old names such as "Celcom" or "MY MAXIS". */
fun operatorName(plmn: String, reported: String?): String = when (plmn) {
    "50212", "50217" -> "Maxis"
    "50213", "50216", "50219" -> "CelcomDigi"
    "50218" -> "U Mobile"
    "502152" -> "Yes"
    "502153" -> "Unifi Mobile"
    else -> reported ?: "Network $plmn"
}
