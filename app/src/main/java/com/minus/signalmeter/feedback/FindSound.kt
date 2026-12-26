package com.minus.signalmeter.feedback

import com.minus.signalmeter.data.FindStatus
import com.minus.signalmeter.data.MAX_DBM

/** Sound while looking for the device with [key]; null means nothing is being looked for. */
data class FindSound(val key: String? = null, val beep: Boolean = true, val ring: Boolean = false) {
    fun input(status: FindStatus) = when {
        // Media sound goes to connected earbuds by itself, so the fastest beep makes them ring.
        ring && status.connected -> FeedbackInput(MAX_DBM, sound = true, haptics = false)
        else -> FeedbackInput(status.dbm, sound = beep, haptics = beep)
    }
}
