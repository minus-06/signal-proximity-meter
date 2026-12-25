# Signal Meter

Android app and home-screen widgets that show how strongly your phone hears a Bluetooth (BLE) device, a Wi-Fi network or your mobile network, so you can walk towards a better signal. It shows dBm and a relative percentage, never a distance.

## Mobile signal

In **Devices**, choose **Mobile** to see the network behind each SIM (Maxis, CelcomDigi, U Mobile, Yes, Unifi Mobile and others) and the neighbouring cells your phone can hear. Lock your network to find the best spot at home, on the meter and widgets too.

The same tab shows your precise location and a button that opens nearby towers on [CellMapper](https://www.cellmapper.net), a community-made map. That button sends your location to CellMapper; nothing else in the app does. Android does not tell apps where towers are, and the map's positions are estimates.

- Mobile uses its own scale: -130 dBm is 0% and -60 dBm is 100%.
- SIMs from smaller brands show the network they run on, because that is what the phone hears.
- Two SIMs on the same network share one row.

## Get the APK on your phone

1. Push to `main`, or open **Actions > Build APK > Run workflow**.
2. When the run finishes, open **Releases > latest** on your phone while signed in to GitHub, and download `app-debug.apk`. The run page also has it as a zip named `app-debug`.
3. Open the file. If Android asks, allow your browser to install unknown apps.

Later builds from GitHub install over the old one and keep your settings.

## First run

1. Open **Devices** and tap **Allow** for Bluetooth (Android calls it Nearby devices).
2. Tap **Allow** for Wi-Fi and mobile, and choose **Precise** and **While using the app**. Keep the phone's Location switch on.
3. Tap a device to lock it to the meter.

## Widgets

In **Settings**, tap **Add 2×2** or **Add 4×1**. Or long-press the home screen, choose **Widgets**, then **Signal Meter**.

A widget shows the last reading and its time. It updates when you leave the app, when you tap Refresh on the 4×1, or every 15 minutes if you turn that on (Bluetooth only, Android 12 or newer).

## Limits set by Android

- **Wi-Fi is slow unless you are connected.** Other networks refresh about every 30 seconds. To scan faster, turn off **Wi-Fi scan throttling** in Developer options (Android 11 or newer).
- **Some devices change their Bluetooth address.** Phones and trackers often do this every few minutes, so a lock on them can go stale. Lock the device again from the list.
- **Earbuds may stop broadcasting while connected.** Disconnect them if they don't appear.
- **Some beacons are hidden.** The app declares that it never uses Bluetooth for location, so Android may filter out certain beacons.

## Build locally

JDK 17 or newer and Android SDK 35:

    ./gradlew assembleDebug
    ./gradlew testDebugUnitTest

`app/debug.keystore` is a shared debug key, so every build can update the last. Do not use it for a store release.
