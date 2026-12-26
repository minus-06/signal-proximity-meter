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

// Internet speed test: how long it runs, and the most data it may use.
const val SPEED_TEST_SECONDS = 8
const val SPEED_TEST_MAX_MB = 50
const val SPEED_TEST_URL = "https://speed.cloudflare.com"

// Below this steady speed a line counts as slow, and a better one is suggested. 5 is enough for HD video.
const val ENOUGH_MBPS = 5.0

// How many connections the history keeps, and how often "Always on" updates widgets and the notification.
const val HISTORY_MAX = 200
const val BACKGROUND_UPDATE_SECONDS = 10

// Finding a device: this close to its saved GPS place counts as being there.
const val AT_PLACE_METERS = 25f

// Saving a place: keep improving the position for this long, or until it is this accurate.
const val PLACE_WAIT_SECONDS = 25
const val PLACE_GOOD_METERS = 10f

// One-tap answers when the phone asks where you put a device. Two fit beside "Type it".
val QUICK_PLACES = listOf("In my bag", "On my bed")

/** An app on the Speed tab. Levels go from best to worst: the Mbps it needs, then what you get. */
data class AppNeed(val name: String, val levels: List<Pair<Double, String>>)

// YouTube's own advice for each resolution: support.google.com/youtube/answer/78358
val YOUTUBE_LEVELS = listOf(20.0 to "4K", 5.0 to "1080p", 2.5 to "720p", 1.1 to "480p", 0.7 to "360p")

// TikTok, Instagram and Google publish no such list, so these are estimates.
val APPS = listOf(
    AppNeed("YouTube", YOUTUBE_LEVELS),
    AppNeed("TikTok", YOUTUBE_LEVELS.drop(1)),
    AppNeed("Instagram", YOUTUBE_LEVELS.drop(1)),
    AppNeed("Google Search", listOf(5.0 to "Fast", 1.0 to "OK")),
)
