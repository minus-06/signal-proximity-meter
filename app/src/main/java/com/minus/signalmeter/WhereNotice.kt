package com.minus.signalmeter

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val CHANNEL = "where"
private const val ID = 2
private const val NOTE = "note"
private const val KEY = "key"

/** Asks where a device was put just after it disconnects, while the user still knows. */
fun Context.showWhereNotice(key: String, label: String) {
    val quick = QUICK_PLACES.map { NotificationCompat.Action.Builder(0, it, answer(key, it)).build() }
    val type = NotificationCompat.Action.Builder(0, "Type it", answer(key, null))
        .addRemoteInput(RemoteInput.Builder(NOTE).setLabel("For example, top drawer").build())
        .build()
    val notice = builder("Where did you put $label?")
        .setContentText("It just disconnected. Your answer is saved for when you look for it.")
        .setTimeoutAfter(2 * 60 * 60_000L)
    (quick + type).forEach(notice::addAction)
    notices().notify(key, ID, notice.build())
}

fun Context.cancelWhereNotice(key: String) = notices().cancel(key, ID)

private fun Context.builder(title: String): NotificationCompat.Builder {
    notices().createNotificationChannel(
        NotificationChannel(CHANNEL, "Where did you put it?", NotificationManager.IMPORTANCE_DEFAULT),
    )
    return NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_history)
        .setContentTitle(title)
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .setContentIntent(
            PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
        )
}

/** [note] is null for the typed answer, which Android fills in, so that intent has to stay mutable. */
private fun Context.answer(key: String, note: String?): PendingIntent {
    val intent = Intent(this, WhereAnswerReceiver::class.java)
        // Different data keeps the buttons of one device, and of several devices, apart.
        .setData(Uri.fromParts("where", key, note))
        .putExtra(KEY, key)
        .putExtra(NOTE, note)
    val flag = if (note == null && Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else if (note == null) 0 else PendingIntent.FLAG_IMMUTABLE
    return PendingIntent.getBroadcast(this, 0, intent, flag or PendingIntent.FLAG_UPDATE_CURRENT)
}

private fun Context.notices() = getSystemService(NotificationManager::class.java)

/** Saves the answer from the notification. */
class WhereAnswerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(KEY) ?: return
        val note = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(NOTE)?.toString() ?: intent.getStringExtra(NOTE) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                context.signalApp.store.setNote(key, note)
                // Replacing the notification also ends the "sending" spinner of a typed reply.
                context.notices().notify(key, ID, context.builder("Saved: $note").setTimeoutAfter(4_000).build())
            } finally {
                pending.finish()
            }
        }
    }
}
