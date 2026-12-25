package com.minus.signalmeter.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.minus.signalmeter.BEEP_FASTEST_MS
import com.minus.signalmeter.BEEP_LOWEST_HZ
import com.minus.signalmeter.BEEP_SLOWEST_MS
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** What the feedback loop should do right now. Null [level] means no live signal, so stay silent. */
data class FeedbackInput(val level: Int?, val sound: Boolean, val haptics: Boolean)

/** Geiger-counter feedback: stronger signal means faster and higher beeps and pulses. */
class Feedback(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    /** Loops until cancelled, reading the latest state before each pulse. */
    suspend fun run(input: () -> FeedbackInput): Unit = withContext(Dispatchers.Default) {
        var zone: Zone? = null
        var track: AudioTrack? = null
        try {
            while (true) {
                val now = input()
                val level = now.level
                if (level == null || !(now.sound || now.haptics)) {
                    zone = null
                    delay(200)
                    continue
                }
                val percent = proximityPercent(level)
                val nextZone = settle(zone, level)
                val crossed = zone != null && nextZone != zone
                zone = nextZone
                if (now.sound) {
                    val player = track ?: newTrack().also { track = it }
                    player?.beep(pitchHz(percent))
                }
                if (now.haptics) {
                    if (crossed) {
                        vibrate(crossingPattern(nextZone))
                        delay(CROSSING_MS)
                    } else {
                        vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
                    }
                }
                delay(intervalMs(percent))
            }
        } finally {
            track?.release()
        }
    }

    /** One pulse for Cold up to four for Right here. */
    private fun crossingPattern(zone: Zone): VibrationEffect {
        val timings = longArrayOf(0) + LongArray((zone.ordinal + 1) * 2 - 1) { if (it % 2 == 0) 70L else 60L }
        return VibrationEffect.createWaveform(timings, -1)
    }

    private fun vibrate(effect: VibrationEffect) {
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        } else {
            v.vibrate(effect)
        }
    }

    private fun newTrack(): AudioTrack? = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(BEEP_SAMPLES * 2)
            .build()
    } catch (_: UnsupportedOperationException) {
        null
    }

    private fun AudioTrack.beep(hz: Double) {
        try {
            if (playState != AudioTrack.PLAYSTATE_STOPPED) stop()
            write(tone(hz), 0, BEEP_SAMPLES)
            reloadStaticData()
            play()
        } catch (_: IllegalStateException) {
            // The phone's audio system refused the track; a missed beep must not end the scan.
        }
    }

    companion object {
        private const val RATE = 44_100
        private const val BEEP_SAMPLES = RATE * 55 / 1000
        private const val CROSSING_MS = 500L

        fun intervalMs(percent: Int): Long = (BEEP_SLOWEST_MS * (BEEP_FASTEST_MS / BEEP_SLOWEST_MS).pow(percent / 100.0)).toLong()

        /** Rises two octaves from the lowest pitch. */
        fun pitchHz(percent: Int): Double = BEEP_LOWEST_HZ * 2.0.pow(percent / 50.0)

        /** Changes zone only once the signal is clearly past the edge, so it can't chatter there. */
        fun settle(current: Zone?, dbm: Int): Zone {
            if (current == null) return Zone.of(dbm)
            val up = Zone.of(dbm - 1)
            val down = Zone.of(dbm + 1)
            return if (up > current) up else if (down < current) down else current
        }

        /** Sine with short fades at both ends to avoid clicks. */
        private fun tone(hz: Double): ShortArray {
            val fade = RATE / 200
            return ShortArray(BEEP_SAMPLES) { i ->
                val envelope = min(1.0, min(i, BEEP_SAMPLES - 1 - i) / fade.toDouble())
                (sin(2 * PI * hz * i / RATE) * envelope * 0.6 * Short.MAX_VALUE).toInt().toShort()
            }
        }
    }
}
