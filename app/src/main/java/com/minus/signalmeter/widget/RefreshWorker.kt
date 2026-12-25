package com.minus.signalmeter.widget

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.radioStatus
import com.minus.signalmeter.signalApp
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Optional 15-minute widget refresh. Bluetooth only: Android hides Wi-Fi scans from background apps. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val target = context.signalApp.store.prefs.first().target
        val manager = GlanceAppWidgetManager(context)
        val hasWidget = manager.getGlanceIds(CompactWidget::class.java).isNotEmpty() ||
            manager.getGlanceIds(WideWidget::class.java).isNotEmpty()
        // With the screen off Android stops BLE scans, and nobody is looking anyway.
        val screenOn = context.getSystemService(PowerManager::class.java)?.isInteractive == true
        if (target?.type == SignalType.BLE && hasWidget && screenOn && context.radioStatus().bleReady) {
            context.signalApp.repository.measureOnce()
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "widget-refresh"
        val supported: Boolean get() = Build.VERSION.SDK_INT >= 31

        fun schedule(context: Context, on: Boolean) {
            val work = WorkManager.getInstance(context)
            if (!on) {
                work.cancelUniqueWork(NAME)
                return
            }
            work.enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                    .build(),
            )
        }
    }
}
