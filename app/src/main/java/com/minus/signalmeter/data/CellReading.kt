package com.minus.signalmeter.data

import android.os.Build
import android.telephony.CellIdentity
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr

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
