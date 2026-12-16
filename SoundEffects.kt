package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class SoundEffects {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    fun play(event: SoundEvent, enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            when (event) {
                SoundEvent.MOVE -> playTone(320.0, 320.0, 22, 0.14f)
                SoundEvent.ROTATE -> playTone(460.0, 620.0, 38, 0.22f)
                SoundEvent.HOLD -> playTone(520.0, 390.0, 55, 0.22f)
                SoundEvent.LOCK -> playTone(160.0, 110.0, 48, 0.28f)
                SoundEvent.HARD_DROP -> playTone(260.0, 95.0, 70, 0.35f)
                SoundEvent.LINE_CLEAR -> playArpeggio(listOf(523.25, 659.25, 783.99), 55, 0.28f)
                SoundEvent.TETRIS -> playArpeggio(listOf(523.25, 659.25, 783.99, 1046.50), 65, 0.35f)
                SoundEvent.T_SPIN -> playArpeggio(listOf(587.33, 739.99, 880.00, 1174.66), 60, 0.35f)
                SoundEvent.LEVEL_UP -> playArpeggio(listOf(440.0, 554.37, 659.25, 880.0), 70, 0.30f)
                SoundEvent.GAME_OVER -> playArpeggio(listOf(392.0, 349.23, 311.13, 261.63), 120, 0.30f)
                SoundEvent.VICTORY -> playArpeggio(listOf(523.25, 659.25, 783.99, 1046.50, 1318.51), 85, 0.35f)
            }
        }
    }

    private fun playArpeggio(freqs: List<Double>, noteDurationMs: Int, gain: Float) {
        val samplesPerNote = (sampleRate * noteDurationMs) / 1000
        val totalSamples = samplesPerNote * freqs.size
        val pcm = ShortArray(totalSamples)
        for ((idx, freq) in freqs.withIndex()) {
            val offset = idx * samplesPerNote
            for (i in 0 until samplesPerNote) {
                val env = 1.0 - (i.toDouble() / samplesPerNote)
                val attack = if (i < 60) i / 60.0 else 1.0
                val wave = sin(2.0 * PI * freq * i / sampleRate)
                pcm[offset + i] = (wave * env * attack * gain * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        writePcm(pcm)
    }

    private fun playTone(startFreq: Double, endFreq: Double, durationMs: Int, gain: Float) {
        val totalSamples = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / totalSamples
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = 1.0 - t
            val attack = if (i < 40) i / 40.0 else 1.0
            pcm[i] = (sin(phase) * env * attack * gain * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writePcm(pcm)
    }

    private fun writePcm(pcm: ShortArray) {
        try {
            val byteCount = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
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
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteCount)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val waitMs = (pcm.size * 1000L / sampleRate) + 40L
            Thread.sleep(waitMs)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Audio device unavailable in headless/emulator environment; fail silently.
        }
    }

    fun release() {
        scope.cancel()
    }
}
