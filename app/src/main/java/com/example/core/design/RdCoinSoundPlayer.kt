package com.example.core.design

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates soft, cute coin-plop / chime sound effects purely in memory via PCM AudioTrack.
 * No external audio files required, respects device ringer mode, and fails silently if audio is unavailable.
 */
object RdCoinSoundPlayer {

    private const val SAMPLE_RATE = 22_050

    suspend fun playCoinDrop(context: Context, pitchStep: Int = 0) {
        withContext(Dispatchers.IO) {
            runCatching {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching
                if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) return@runCatching

                // Cute rising harmonic plop + sparkle chime (C6 / D6 / E6 / G6 pentatonic feel)
                val baseFreqs = floatArrayOf(880f, 987.77f, 1046.5f, 1174.66f)
                val baseFreq = baseFreqs[pitchStep.mod(baseFreqs.size)]
                val secondFreq = baseFreq * 1.498f // bright fifth harmonic

                val durationSec = 0.19f
                val totalSamples = (SAMPLE_RATE * durationSec).toInt()
                val pcm = ShortArray(totalSamples)

                for (i in 0 until totalSamples) {
                    val t = i.toFloat() / SAMPLE_RATE.toFloat()
                    // First tiny "plip" transitioning to a gentle bell "ting"
                    val freq = if (t < 0.045f) {
                        baseFreq * (0.76f + (t / 0.045f) * 0.24f)
                    } else {
                        secondFreq
                    }
                    val envelope = if (t < 0.008f) {
                        t / 0.008f
                    } else {
                        exp(-t * 17.0).toFloat()
                    }
                    val overtone = 0.28f * sin(2.0 * PI * (freq * 2.0) * t).toFloat()
                    val sample = (sin(2.0 * PI * freq * t).toFloat() + overtone) * envelope * 0.24f
                    pcm[i] = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferBytes = maxOf(minBuf, pcm.size * 2)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(bufferBytes)
                    .build()

                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    Thread.sleep((durationSec * 1000).toLong() + 40L)
                } finally {
                    runCatching { track.stop() }
                    track.release()
                }
            }
        }
    }
}
