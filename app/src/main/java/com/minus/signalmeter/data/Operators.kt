package com.minus.signalmeter.data

import com.minus.signalmeter.OPERATORS

/** Our own names first, because phones still report old ones such as "Celcom" or "MY MAXIS". */
fun operatorName(plmn: String, reported: String?): String = OPERATORS[plmn] ?: reported ?: "Network $plmn"
