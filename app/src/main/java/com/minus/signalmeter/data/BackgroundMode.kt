package com.minus.signalmeter.data

/** What keeps running after the app is closed. */
enum class BackgroundMode(val title: String, val detail: String) {
    OFF("Off", "Everything stops when you close the app."),
    LIGHT("Every 15 minutes", "Updates the widget for a locked Bluetooth device while the screen is on. Light on battery."),
    LIVE("Always on", "Keeps measuring, updates widgets and saves connection history. Shows a notification and uses more battery."),
}
