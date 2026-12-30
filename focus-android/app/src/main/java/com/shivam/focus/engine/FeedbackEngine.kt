package com.shivam.focus.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/**
 * Crisp, zero-asset, offline procedural audio & haptic feedback engine.
 * Respects user toggles stored in FocusPreferences (synced via [syncPrefs]).
 */
object FeedbackEngine {
    @Volatile
    var soundEnabled: Boolean = true
        private set

    @Volatile
    var hapticsEnabled: Boolean = true
        private set

    fun syncPrefs(soundEffectsEnabled: Boolean, hapticsEnabled: Boolean) {
        this.soundEnabled = soundEffectsEnabled
        this.hapticsEnabled = hapticsEnabled
    }

    fun playTap(view: View? = null, context: Context? = null) {
        if (hapticsEnabled) {
            if (view != null) {
                runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            } else if (context != null) {
                vibrate(context, 14L, 60)
            }
        }
        if (soundEnabled) {
            playToneSequence(listOf(880.0 to 0.022), gain = 0.07)
        }
    }

    fun playSessionStart(context: Context? = null) {
        if (hapticsEnabled && context != null) {
            vibrate(context, 28L, 120)
        }
        if (soundEnabled) {
            playToneSequence(listOf(523.25 to 0.075, 783.99 to 0.11), gain = 0.16)
        }
    }

    fun playSessionPause(context: Context? = null) {
        if (hapticsEnabled && context != null) {
            vibrate(context, 20L, 90)
        }
        if (soundEnabled) {
            playToneSequence(listOf(659.25 to 0.06, 523.25 to 0.09), gain = 0.13)
        }
    }

    fun playSessionComplete(context: Context? = null) {
        if (hapticsEnabled && context != null) {
            vibratePattern(context, longArrayOf(0, 40, 60, 70))
        }
        if (soundEnabled) {
            playToneSequence(
                listOf(523.25 to 0.10, 659.25 to 0.10, 783.99 to 0.22),
                gain = 0.22
            )
        }
    }

    fun playBlockIntercept(context: Context? = null) {
        if (hapticsEnabled && context != null) {
            vibratePattern(context, longArrayOf(0, 35, 50, 55))
        }
        if (soundEnabled) {
            playToneSequence(listOf(246.94 to 0.08, 196.00 to 0.12), gain = 0.16)
        }
    }

    private fun vibrate(context: Context, durationMs: Long, amplitude: Int) {
        runCatching {
            val vib = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }

    private fun vibratePattern(context: Context, timings: LongArray) {
        runCatching {
            val vib = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(timings, -1)
            }
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun playToneSequence(notes: List<Pair<Double, Double>>, gain: Double) {
        thread(start = true, isDaemon = true, name = "RegainFeedbackAudio") {
            runCatching {
                val sampleRate = 22050
                val totalSec = notes.sumOf { it.second }
                val totalSamples = (sampleRate * totalSec).toInt().coerceAtLeast(1)
                val buf = ShortArray(totalSamples)
                var offset = 0
                for ((freq, dur) in notes) {
                    val count = (sampleRate * dur).toInt().coerceAtLeast(1)
                    val end = (offset + count).coerceAtMost(totalSamples)
                    for (i in offset until end) {
                        val local = (i - offset).toDouble()
                        val t = local / sampleRate
                        val attack = (t / 0.008).coerceIn(0.0, 1.0)
                        val release = ((dur - t) / (dur * 0.65).coerceAtLeast(0.01)).coerceIn(0.0, 1.0)
                        val env = attack * release
                        val wave = sin(2.0 * PI * freq * t)
                        buf[i] = (wave * env * gain * Short.MAX_VALUE).toInt().toShort()
                    }
                    offset = end
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buf.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buf, 0, buf.size)
                track.play()
                Thread.sleep((totalSec * 1000).toLong() + 45L)
                track.stop()
                track.release()
            }
        }
    }
}
