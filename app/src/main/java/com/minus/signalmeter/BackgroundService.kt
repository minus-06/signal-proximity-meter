package com.minus.signalmeter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.minus.signalmeter.data.BackgroundMode
import com.minus.signalmeter.data.MeterState
import com.minus.signalmeter.data.proximityPercent
import com.minus.signalmeter.data.radioStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Keeps measuring after the app is closed. Runs only in [BackgroundMode.LIVE]. */
class BackgroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watching = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TURN_OFF) {
            scope.launch {
                signalApp.store.setBackground(BackgroundMode.OFF)
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (!goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!watching) {
            watching = true
            signalApp.repository.startWatching()
            scope.launch {
                while (isActive) {
                    delay(BACKGROUND_UPDATE_SECONDS * 1000L)
                    signalApp.repository.syncWidgets()
                    notifications().notify(ID, notification(signalApp.repository.meter.value))
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        if (watching) signalApp.repository.stopWatching()
        super.onDestroy()
    }

    /** The location type is what lets Wi-Fi and mobile readings continue with the app closed. */
    private fun goForeground(): Boolean {
        notifications().createNotificationChannel(
            NotificationChannel(CHANNEL, "Background measuring", NotificationManager.IMPORTANCE_LOW),
        )
        var types = 0
        if (Build.VERSION.SDK_INT >= 29) {
            types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            if (radioStatus().locationPermission) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        return try {
            ServiceCompat.startForeground(this, ID, notification(signalApp.repository.meter.value), types)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            // Android refused because the app had already left the screen.
            false
        }
    }

    private fun notification(meter: MeterState): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val off = PendingIntent.getService(
            this, 1, Intent(this, BackgroundService::class.java).setAction(TURN_OFF), PendingIntent.FLAG_IMMUTABLE,
        )
        val level = meter.level
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_meter)
            .setContentTitle(meter.label.ifEmpty { "Signal Meter is running" })
            .setContentText(
                when {
                    level != null -> "${meter.dbm} dBm, ${proximityPercent(level)}% ${meter.trend.arrow}"
                    meter.target != null -> "Out of range"
                    else -> "Saving connection history"
                },
            )
            .setContentIntent(open)
            .addAction(0, "Turn off", off)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun notifications() = getSystemService(NotificationManager::class.java)

    companion object {
        private const val ID = 1
        private const val CHANNEL = "background"
        const val TURN_OFF = "com.minus.signalmeter.TURN_OFF"

        /** Call only while the app is on screen; Android blocks starting this from the background. */
        fun sync(context: Context, mode: BackgroundMode) {
            val intent = Intent(context, BackgroundService::class.java)
            if (mode == BackgroundMode.LIVE) ContextCompat.startForegroundService(context, intent) else context.stopService(intent)
        }
    }
}
