package com.minus.signalmeter

/*
 * Numbers, colours and names you can change safely. Edit a value, commit to main, and GitHub
 * builds a new APK. Nothing else needs to change.
 */

// Where each zone starts, in dBm. Keep them in order: WARM lowest, RIGHT_HERE highest.
const val WARM_FROM = -84
const val HOT_FROM = -67
const val RIGHT_HERE_FROM = -49

// Mobile signal reads lower than Bluetooth, so its zones start this many dB lower.
const val MOBILE_OFFSET = 30

// Zone colours: 0xFF, then the usual RRGGBB code.
const val COLD_COLOR = 0xFF8FB4E3
const val WARM_COLOR = 0xFFFFCB3D
const val HOT_COLOR = 0xFFFF8F45
const val RIGHT_HERE_COLOR = 0xFF2FE6A0

// Smoothing on first install: 0.05 is steadiest, 1.0 is no smoothing.
const val DEFAULT_ALPHA = 0.25f

// Beeps: milliseconds between them when far and near, and the lowest pitch in Hz.
const val BEEP_SLOWEST_MS = 1100.0
const val BEEP_FASTEST_MS = 120.0
const val BEEP_LOWEST_HZ = 440.0

// Names for Malaysian networks, by the code each tower sends out.
val OPERATORS = mapOf(
    "50212" to "Maxis",
    "50217" to "Maxis",
    "50213" to "CelcomDigi",
    "50216" to "CelcomDigi",
    "50219" to "CelcomDigi",
    "50218" to "U Mobile",
    "502152" to "Yes",
    "502153" to "Unifi Mobile",
)
