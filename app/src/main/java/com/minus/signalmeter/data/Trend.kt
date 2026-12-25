package com.minus.signalmeter.data

enum class Trend(val arrow: String, private val label: String, private val cellLabel: String) {
    CLOSER("↑", "Getting closer", "Getting stronger"),
    STEADY("→", "Steady", "Steady"),
    FARTHER("↓", "Moving away", "Getting weaker");

    fun label(type: SignalType) = if (type == SignalType.CELL) cellLabel else label
}
