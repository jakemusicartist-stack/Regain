package com.shivam.focus.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates calm, zero-asset, 100% offline procedural focus ambience
 * (Brown Noise, Soft Rain, and Low Binaural Pulse) via AudioTrack streaming.
 */
class AmbientAudioEngine {
    @Volatile
    private var playing = false
    private var workerThread: Thread? = null
    private var track: AudioTrack? = null

    fun start(soundKey: String) {
        stop()
        if (soundKey == "none" || soundKey.isBlank()) return
        playing = true
        workerThread = thread(start = true, isDaemon = true, name = "FocusAmbientAudio") {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track = audioTrack
            runCatching { audioTrack.play() }

            val buffer = ShortArray(2048)
            var lastOut = 0.0
            var phase = 0.0
            val rng = Random(42)

            while (playing) {
                for (i in buffer.indices) {
                    val sample = when (soundKey) {
                        "brown_noise" -> {
                            val white = rng.nextDouble(-1.0, 1.0)
                            lastOut = (lastOut + 0.02 * white) / 1.02
                            (lastOut * 3.2).coerceIn(-0.45, 0.45)
                        }
                        "rain" -> {
                            val white = rng.nextDouble(-1.0, 1.0)
                            lastOut = (lastOut * 0.86) + (white * 0.14)
                            val droplet = if (rng.nextInt(900) == 0) 0.18 else 0.0
                            (lastOut * 0.65 + droplet).coerceIn(-0.45, 0.45)
                        }
                        else -> { // soft_pulse
                            phase += 2.0 * PI * 144.0 / sampleRate
                            val carrier = sin(phase)
                            val mod = 0.55 + 0.45 * sin(phase * 0.015)
                            (carrier * mod * 0.16).coerceIn(-0.35, 0.35)
                        }
                    }
                    buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                if (playing) {
                    runCatching { audioTrack.write(buffer, 0, buffer.size) }
                }
            }

            runCatching {
                audioTrack.stop()
                audioTrack.release()
            }
        }
    }

    fun stop() {
        playing = false
        workerThread?.interrupt()
        workerThread = null
        track = null
    }

    /** Plays a gentle 420ms offline two-tone focus completion chime. */
    fun playCompletionChime() {
        thread(start = true, isDaemon = true, name = "FocusChime") {
            runCatching {
                val sampleRate = 22050
                val totalSamples = (sampleRate * 0.42).toInt()
                val buf = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (t < 0.18) 523.25 else 659.25 // C5 -> E5 calm interval
                    val env = if (t < 0.03) t / 0.03 else (1.0 - (t - 0.03) / 0.39).coerceAtLeast(0.0)
                    buf[i] = (sin(2.0 * PI * freq * t) * env * 0.25 * Short.MAX_VALUE).toInt().toShort()
                }
                val ch = AudioTrack.Builder()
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
                ch.write(buf, 0, buf.size)
                ch.play()
                Thread.sleep(460)
                ch.stop()
                ch.release()
            }
        }
    }
}
