package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object AudioEffects {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val SAMPLE_RATE = 22050

    fun playWakeChime() {
        scope.launch {
            playTones(
                listOf(
                    ToneNote(freqHz = 659.25, startSec = 0.0, durationSec = 0.28, amplitude = 0.22),
                    ToneNote(freqHz = 987.77, startSec = 0.08, durationSec = 0.36, amplitude = 0.26)
                )
            )
        }
    }

    fun playSuccessChime() {
        scope.launch {
            playTones(
                listOf(
                    ToneNote(523.25, 0.00, 0.25, 0.16),
                    ToneNote(659.25, 0.06, 0.25, 0.16),
                    ToneNote(783.99, 0.12, 0.25, 0.16),
                    ToneNote(1046.50, 0.18, 0.30, 0.18)
                )
            )
        }
    }

    fun playSleepChime() {
        scope.launch {
            playTones(
                listOf(
                    ToneNote(659.25, 0.0, 0.18, 0.18),
                    ToneNote(440.00, 0.12, 0.25, 0.16)
                )
            )
        }
    }

    private data class ToneNote(
        val freqHz: Double,
        val startSec: Double,
        val durationSec: Double,
        val amplitude: Double
    )

    private fun playTones(notes: List<ToneNote>) {
        val totalDurationSec = notes.maxOfOrNull { it.startSec + it.durationSec } ?: return
        val totalSamples = (totalDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val pcm = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var mixed = 0.0
            for (note in notes) {
                if (t >= note.startSec && t < note.startSec + note.durationSec) {
                    val localT = t - note.startSec
                    val attack = (localT / 0.025).coerceIn(0.0, 1.0)
                    val decay = exp(-localT * 6.5)
                    val wave = sin(2.0 * PI * note.freqHz * localT)
                    mixed += wave * note.amplitude * attack * decay
                }
            }
            val clamped = mixed.coerceIn(-1.0, 1.0)
            pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }

        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferBytes = (pcm.size * 2).coerceAtLeast(minBuf)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((totalDurationSec * 1000).toLong() + 80L)
            track.stop()
            track.release()
        }
    }
}
