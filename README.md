# Signal Meter

Android app and home-screen widgets that show how strongly your phone hears a Bluetooth (BLE) device, a Wi-Fi network or your mobile network, so you can walk towards a better signal. It shows dBm and a relative percentage, never a distance.

## Internet speed

The **Speed** tab measures your download speed, how steady it is, and the delay. It then shows the highest and the most stable quality to expect on YouTube, TikTok, Instagram and Google Search. The result also appears at the top of the Meter tab until you change connection.

- A test runs for up to 8 seconds and uses up to 50 MB. It stops if you leave the app.
- It downloads throwaway data from Cloudflare, which sees your IP address as any website does. YouTube or your mobile plan may still be slower than this.
- YouTube levels follow [YouTube's own advice](https://support.google.com/youtube/answer/78358). The others are estimates. All of them can be changed in `Tweaks.kt`.

Under the result, the app suggests a better line. It compares your SIMs and any Wi-Fi you have used before, by their last speed test and their signal here. Android doesn't report operators you have no SIM for, so **Compare operators near me** opens a tower map for each one instead.

## Find a lost Bluetooth device

Open **History**, turn on **Remember last places** and follow its steps. From then on, the app saves the time and your phone's location whenever a Bluetooth device connects or disconnects, even with the app closed. Android wakes it for a few seconds each time; nothing keeps running.

Tap a device to look for it. You see how far away its last place is and can open it in Maps. If the phone can hear the device, the meter appears and beeps faster as you get closer. If it is connected, **Ring it** plays a loud beep through it.

- The place is where your *phone* was when the device last connected or disconnected. If the device was moved later, the app can't know.
- Earbuds that are switched off or in a closed case send no signal, and location can't tell rooms apart. Turn on **Ask where I put it**: when a device disconnects, a notification asks, and one tap saves the answer. The one-tap answers are in `Tweaks.kt`.
- Many brands also work with Google's Find Hub, which can use other people's phones. Set it up before you lose something.
- On some phones, including ColorOS, you may need to allow **Auto launch** for the app.

## Running in the background

In **Settings**, under **When the app is closed**:

- **Off** (the default) stops all measuring when you close the app.
- **Every 15 minutes** updates the widget for a locked Bluetooth device (Android 12 or newer).
- **Always on** keeps measuring and saving history, with a notification that has a **Turn off** button. If the phone still ends it, allow background activity for the app in the battery settings. After a restart, open the app once to start it again.

## Connection history

**History** lists your internet and Bluetooth connections with times, last signal and last speed test. It is saved only on the phone, and only while the app is running.

## Connected devices

**Devices** lists what your phone is connected to first: the connection carrying your internet, then other Wi-Fi, SIMs and Bluetooth. Many earbuds hide their signal while connected, so they appear without a dBm value.

## Mobile signal

In **Devices**, choose **Mobile** to see the network behind each SIM (Maxis, CelcomDigi, U Mobile, Yes, Unifi Mobile and others) and the neighbouring cells your phone can hear. Lock your network to find the best spot at home, on the meter and widgets too.

The same tab shows your precise location and a button that opens nearby towers on [CellMapper](https://www.cellmapper.net), a community-made map. That button sends your location to CellMapper. **Open in Maps** passes a saved place to your maps app. Nothing else in the app shares a location. Android does not tell apps where towers are, and the map's positions are estimates.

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

A widget shows the last reading and its time. It updates when you leave the app, when you tap Refresh on the 4×1, and in the background if you allow that.

## Limits set by Android

- **Wi-Fi is slow unless you are connected.** Other networks refresh about every 30 seconds. To scan faster, turn off **Wi-Fi scan throttling** in Developer options (Android 11 or newer).
- **Some devices change their Bluetooth address.** Phones and trackers often do this every few minutes, so a lock on them can go stale. Lock the device again from the list.
- **Earbuds usually hide their signal while connected.** Disconnect them to track them.
- **Some beacons are hidden.** The app declares that it never uses Bluetooth for location, so Android may filter out certain beacons.

## Change something

Most small changes are in one file: [`Tweaks.kt`](app/src/main/java/com/minus/signalmeter/Tweaks.kt). It has the zone limits, colours, beep speed and pitch, smoothing, and operator names.

**In the browser, phone or laptop**

1. Open the file on GitHub and tap the pencil.
2. Change the value and tap **Commit changes**, straight to `main`.
3. Wait for the build, then download the new APK from **Releases > latest**.

**In VS Code**

    git pull
    git add -A
    git commit -m "Say what you changed"
    git push

If a build turns red, open it under **Actions** to see the error. To undo, open the commit on GitHub and choose **Revert**, or run `git revert HEAD` and push.

## Where things are

Everything is in `app/src/main/java/com/minus/signalmeter/`. Each file does one job.

| To change | Open |
| --- | --- |
| Zone limits, colours, beeps, operator names, app quality levels, history length | `Tweaks.kt` |
| Tabs at the bottom | `App.kt` |
| Internet speed screen | `ui/SpeedScreen.kt` |
| Speed shortcut on the meter | `ui/SpeedBadge.kt` |
| How speed is measured | `data/SpeedTest.kt`, `data/SpeedResult.kt` |
| Animated speed dial and chart | `ui/SpeedDial.kt`, `ui/SpeedChart.kt` |
| Better line suggestions | `data/LineAdvice.kt`, `ui/AdviceCard.kt` |
| Connection history | `ui/HistoryScreen.kt`, `data/ConnectionLog.kt` |
| Background options | `ui/BackgroundChoice.kt`, `data/BackgroundMode.kt` |
| Always on service and notification | `BackgroundService.kt`, `widget/RefreshWorker.kt` for 15 minutes |
| Find screen and last places list | `ui/FindScreen.kt`, `ui/LastPlaces.kt` |
| Last places switch and its steps | `ui/PlacesSetup.kt` |
| "Where did you put it?" notification | `WhereNotice.kt` |
| Distance text and Maps link | `ui/PlaceMap.kt` |
| Saving a place when a device disconnects | `BluetoothPlaceReceiver.kt`, `data/PlaceRecorder.kt`, `data/DevicePlace.kt` |
| Meter screen layout | `ui/MeterScreen.kt` |
| Round gauge | `ui/Gauge.kt` |
| 30-second chart | `ui/Sparkline.kt` |
| Beep, Vibrate and Smooth buttons | `ui/ControlButton.kt` |
| Rename pop-up | `ui/RenameDialog.kt` |
| Device list screen | `ui/DevicesScreen.kt` |
| One row in the list | `ui/DeviceItem.kt` |
| Filter and search | `ui/DeviceFilter.kt` |
| Location card | `ui/LocationCard.kt` |
| Tower map link | `ui/TowerMap.kt` |
| Settings screen | `ui/SettingsScreen.kt` |
| Permission messages | `ui/AccessNotices.kt` |
| Background and text colours | `ui/Theme.kt` |
| Beep and vibration | `feedback/Feedback.kt` |
| 2×2 widget | `widget/CompactWidget.kt` |
| 4×1 widget | `widget/WideWidget.kt` |
| Bluetooth, Wi-Fi and mobile scanning | `data/BleScanner.kt`, `data/WifiScanner.kt`, `data/CellScanner.kt` |
| What counts as connected | `data/InternetLink.kt`, `data/BluetoothLinks.kt` |
| Smoothing and trend maths | `data/SignalTracker.kt` |
| Saved settings | `data/PrefsStore.kt` |
| Cloud APK build | `.github/workflows/build-apk.yml` |

## Build locally

JDK 17 or newer and Android SDK 35:

    ./gradlew assembleDebug
    ./gradlew testDebugUnitTest

`app/debug.keystore` is a shared debug key, so every build can update the last. Do not use it for a store release.
