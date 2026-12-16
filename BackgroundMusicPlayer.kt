package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

enum class MusicTrack(
    val title: String,
    val styleSubtitle: String,
    val bpm: Int,
    val samplesPerStep: Int,
) {
    STARLIGHT_NOSTALGIA(
        title = "Yıldız Işığı Nostaljisi",
        styleSubtitle = "Duygusal 8-Bit Balad • F# Minör",
        bpm = 106,
        samplesPerStep = 6240,
    ),
    NEON_HORIZON(
        title = "Neon Ufuk",
        styleSubtitle = "80'ler Retro Synthwave • C Minör",
        bpm = 118,
        samplesPerStep = 5606,
    ),
    PULSE_MATRIX(
        title = "Nabız Matrisi",
        styleSubtitle = "Klasik Neon Arcade • D Dorian",
        bpm = 132,
        samplesPerStep = 5010,
    ),
    COSMIC_DRIFT(
        title = "Kozmik Sürüklenme",
        styleSubtitle = "Huzurlu Uzay Chiptune • E Minör",
        bpm = 92,
        samplesPerStep = 7190,
    );

    companion object {
        fun fromName(raw: String?): MusicTrack =
            entries.firstOrNull { it.name == raw } ?: STARLIGHT_NOSTALGIA
    }
}

enum class MusicSelection(val label: String) {
    AUTO_ALL("Otomatik (4 Parça)"),
    STARLIGHT_NOSTALGIA(MusicTrack.STARLIGHT_NOSTALGIA.title),
    NEON_HORIZON(MusicTrack.NEON_HORIZON.title),
    PULSE_MATRIX(MusicTrack.PULSE_MATRIX.title),
    COSMIC_DRIFT(MusicTrack.COSMIC_DRIFT.title);

    fun toFixedTrackOrNull(): MusicTrack? = when (this) {
        AUTO_ALL -> null
        STARLIGHT_NOSTALGIA -> MusicTrack.STARLIGHT_NOSTALGIA
        NEON_HORIZON -> MusicTrack.NEON_HORIZON
        PULSE_MATRIX -> MusicTrack.PULSE_MATRIX
        COSMIC_DRIFT -> MusicTrack.COSMIC_DRIFT
    }

    companion object {
        fun fromName(raw: String?): MusicSelection =
            entries.firstOrNull { it.name == raw } ?: AUTO_ALL
    }
}

/**
 * Generates and streams 4 original, copyright-free emotional retro soundtracks using
 * pure procedural 44.1 kHz 16-bit PCM synthesis (warm filtered pulse, FM bells,
 * detuned analog pads, sub-bass, and tailored retro percussion).
 */
class BackgroundMusicPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private val pcmCache = ConcurrentHashMap<MusicTrack, ShortArray>()

    @Volatile
    private var isPlaying = false

    @Volatile
    private var isPreviewMode = false

    @Volatile
    private var selection: MusicSelection = MusicSelection.AUTO_ALL

    private var autoIndex = 0
    private var readCursor = 0

    private val _currentTrack = MutableStateFlow(MusicTrack.STARLIGHT_NOSTALGIA)
    val currentTrack: StateFlow<MusicTrack> = _currentTrack.asStateFlow()

    fun setSelection(newSelection: MusicSelection) {
        if (selection == newSelection) return
        selection = newSelection
        val fixed = newSelection.toFixedTrackOrNull()
        val targetTrack = fixed ?: MusicTrack.entries[autoIndex % MusicTrack.entries.size]
        if (_currentTrack.value != targetTrack) {
            _currentTrack.value = targetTrack
            readCursor = 0
            if (isPlaying) {
                restartStream()
            }
        }
    }

    fun skipToNextTrack() {
        val tracks = MusicTrack.entries
        val currentIdx = tracks.indexOf(_currentTrack.value).coerceAtLeast(0)
        val nextIdx = (currentIdx + 1) % tracks.size
        autoIndex = nextIdx
        _currentTrack.value = tracks[nextIdx]
        readCursor = 0
        if (isPlaying) {
            restartStream()
        }
    }

    fun start(previewTrack: MusicTrack? = null) {
        if (previewTrack != null) {
            isPreviewMode = true
            _currentTrack.value = previewTrack
            readCursor = 0
            restartStream()
            return
        }
        if (isPlaying && !isPreviewMode) return
        isPreviewMode = false
        val fixed = selection.toFixedTrackOrNull()
        if (fixed != null && _currentTrack.value != fixed) {
            _currentTrack.value = fixed
            readCursor = 0
        }
        restartStream()
    }

    fun pause() {
        isPlaying = false
        isPreviewMode = false
        playJob?.cancel()
        playJob = null
    }

    fun stopAndReset() {
        pause()
        readCursor = 0
    }

    fun release() {
        stopAndReset()
        pcmCache.clear()
        scope.cancel()
    }

    private fun restartStream() {
        isPlaying = true
        playJob?.cancel()
        playJob = scope.launch {
            streamLoop()
        }
    }

    private fun getOrBuildPcm(track: MusicTrack): ShortArray {
        return pcmCache[track] ?: buildLoopPcm(track).also { pcmCache[track] = it }
    }

    private fun streamLoop() {
        var trackHandle: AudioTrack? = null
        try {
            val minBufferBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val bufferBytes = maxOf(minBufferBytes, CHUNK_SAMPLES * 2 * 2)
            trackHandle = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            val chunk = ShortArray(CHUNK_SAMPLES)
            var fadeInProgress = 0
            val fadeInSamples = SAMPLE_RATE / 6 // ~166ms smooth fade-in
            var started = false

            while (isPlaying && scope.isActive) {
                val activeTrack = _currentTrack.value
                val loopPcm = getOrBuildPcm(activeTrack)
                if (readCursor >= loopPcm.size) {
                    readCursor = 0
                }

                var idx = 0
                while (idx < chunk.size) {
                    val activeLoop = getOrBuildPcm(_currentTrack.value)
                    if (readCursor >= activeLoop.size) {
                        readCursor = 0
                    }
                    var sample = activeLoop[readCursor].toDouble()
                    if (fadeInProgress < fadeInSamples) {
                        sample *= fadeInProgress.toDouble() / fadeInSamples
                        fadeInProgress++
                    }
                    chunk[idx++] = sample.toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                    readCursor++
                    if (readCursor >= activeLoop.size) {
                        readCursor = 0
                        if (!isPreviewMode && selection == MusicSelection.AUTO_ALL) {
                            autoIndex = (autoIndex + 1) % MusicTrack.entries.size
                            _currentTrack.value = MusicTrack.entries[autoIndex]
                        }
                    }
                }

                val written = trackHandle.write(chunk, 0, chunk.size)
                if (written < 0) break
                if (!started) {
                    trackHandle.play()
                    started = true
                }
            }
        } catch (_: Throwable) {
            // Audio hardware unavailable in headless/test environments; fail silently.
        } finally {
            try {
                trackHandle?.pause()
                trackHandle?.flush()
                trackHandle?.stop()
            } catch (_: Throwable) {
            }
            try {
                trackHandle?.release()
            } catch (_: Throwable) {
            }
        }
    }

    internal fun buildLoopPcm(track: MusicTrack): ShortArray = when (track) {
        MusicTrack.STARLIGHT_NOSTALGIA -> buildStarlightNostalgiaPcm(track.samplesPerStep)
        MusicTrack.NEON_HORIZON -> buildNeonHorizonPcm(track.samplesPerStep)
        MusicTrack.PULSE_MATRIX -> buildPulseMatrixPcm(track.samplesPerStep)
        MusicTrack.COSMIC_DRIFT -> buildCosmicDriftPcm(track.samplesPerStep)
    }

    /**
     * Track 1: "Yıldız Işığı Nostaljisi" — Emotional 8-Bit Ballad (F# Minor / A Major, 106 BPM)
     * Tender singing pulse lead + nostalgic FM chimes + warm triangle bass + soft lo-fi drums.
     */
    private fun buildStarlightNostalgiaPcm(samplesPerStep: Int): ShortArray {
        val totalSteps = 256
        val totalSamples = totalSteps * samplesPerStep
        val mix = DoubleArray(totalSamples)

        // F#m7 -> Dmaj7 -> A -> E (Bars 1-8); Bm7 -> C#m7 -> Dmaj7 -> E7sus4 (Bars 9-16)
        val barChords = arrayOf(
            intArrayOf(54, 57, 61, 64), intArrayOf(50, 54, 57, 61), intArrayOf(57, 61, 64, 69), intArrayOf(52, 56, 59, 64),
            intArrayOf(54, 57, 61, 64), intArrayOf(50, 54, 57, 61), intArrayOf(57, 61, 64, 69), intArrayOf(52, 57, 59, 64),
            intArrayOf(47, 50, 54, 57), intArrayOf(49, 52, 56, 59), intArrayOf(50, 54, 57, 61), intArrayOf(52, 57, 59, 64),
            intArrayOf(54, 57, 61, 64), intArrayOf(50, 54, 57, 61), intArrayOf(47, 50, 54, 57), intArrayOf(52, 56, 59, 62),
        )
        val bassRoots = intArrayOf(
            42, 38, 45, 40,
            42, 38, 45, 40,
            35, 37, 38, 40,
            42, 38, 35, 40,
        )

        val melody = listOf(
            // Bars 1-4: longing upward motif
            66 to 3, 69 to 1, 68 to 2, 66 to 2, 64 to 4, 61 to 4,
            62 to 3, 66 to 1, 69 to 2, 68 to 2, 64 to 4, 61 to 4,
            69 to 3, 68 to 1, 64 to 2, 61 to 2, 64 to 4, 66 to 4,
            68 to 4, 64 to 2, 61 to 2, 59 to 6, 0 to 2,
            // Bars 5-8: hopeful lift
            66 to 3, 69 to 1, 73 to 2, 71 to 2, 69 to 4, 66 to 4,
            69 to 3, 73 to 1, 74 to 2, 73 to 2, 69 to 4, 66 to 4,
            69 to 2, 73 to 2, 76 to 2, 73 to 2, 71 to 4, 69 to 4,
            68 to 4, 66 to 2, 64 to 2, 64 to 6, 0 to 2,
            // Bars 9-12: emotional bridge
            71 to 3, 69 to 1, 66 to 2, 62 to 2, 66 to 4, 71 to 4,
            73 to 3, 71 to 1, 68 to 2, 64 to 2, 68 to 4, 73 to 4,
            74 to 3, 73 to 1, 69 to 2, 66 to 2, 69 to 4, 74 to 4,
            76 to 4, 74 to 2, 73 to 2, 71 to 6, 0 to 2,
            // Bars 13-16: climax & gentle resolution
            73 to 3, 71 to 1, 69 to 2, 66 to 2, 68 to 4, 69 to 4,
            74 to 3, 73 to 1, 69 to 2, 66 to 2, 69 to 4, 64 to 4,
            62 to 2, 66 to 2, 69 to 2, 71 to 2, 69 to 4, 66 to 4,
            64 to 4, 61 to 2, 59 to 2, 61 to 4, 0 to 4,
        )

        renderMelodyTrack(mix, melody, samplesPerStep, totalSamples) { start, len, freq, vib ->
            renderWarmPulseLead(mix, start, len, freq, vib, gain = 0.23, cutoffAlpha = 0.28)
        }

        var lfsr = 0x41D7E219
        for (bar in 0 until 16) {
            val chord = barChords[bar]
            val bass = bassRoots[bar]
            val barStart = bar * 16 * samplesPerStep
            renderWarmPadChord(mix, barStart, 16 * samplesPerStep, chord, gain = 0.055)

            for (step in 0 until 16) {
                val start = (bar * 16 + step) * samplesPerStep
                // Lyrical bass on 0, 6, 8, 12
                if (step == 0 || step == 6 || step == 8 || step == 12) {
                    val bassMidi = if (step == 12) bass + 7 else bass
                    val bassLen = if (step == 0) samplesPerStep * 5 else samplesPerStep * 3
                    renderTriangleBass(mix, start, bassLen.coerceAtMost(totalSamples - start), midiToFreq(bassMidi), 0.24)
                }
                // Nostalgic FM bell harp arpeggio
                if (step % 2 == 0) {
                    val arpNote = chord[(step / 2) % chord.size] + 12
                    renderFmBell(mix, start, (samplesPerStep * 3).coerceAtMost(totalSamples - start), midiToFreq(arpNote), 0.085)
                }
                // Soft ballad drums
                if (step == 0 || step == 10) renderKick(mix, start, 0.22)
                if (step == 8) lfsr = renderSnare(mix, start, lfsr, 0.10)
                if (step % 4 == 2) lfsr = renderHiHat(mix, start, lfsr, 0.028)
            }
        }
        return finalizePcm(mix)
    }

    /**
     * Track 2: "Neon Ufuk" — Dreamy 80s Retro Synthwave (C Minor / Eb Major, 118 BPM)
     * Lush analog chorus pad + emotional synth brass lead + driving 8th-note sub bass + gated snare.
     */
    private fun buildNeonHorizonPcm(samplesPerStep: Int): ShortArray {
        val totalSteps = 256
        val totalSamples = totalSteps * samplesPerStep
        val mix = DoubleArray(totalSamples)

        // Cm9 -> Abmaj7 -> Eb -> Bb (Bars 1-8); Fm7 -> Cm7 -> Abmaj7 -> G7sus4 (Bars 9-16)
        val barChords = arrayOf(
            intArrayOf(48, 51, 55, 62), intArrayOf(44, 48, 51, 55), intArrayOf(51, 55, 58, 63), intArrayOf(46, 50, 53, 58),
            intArrayOf(48, 51, 55, 62), intArrayOf(44, 48, 51, 55), intArrayOf(51, 55, 58, 63), intArrayOf(46, 50, 53, 60),
            intArrayOf(41, 44, 48, 51), intArrayOf(48, 51, 55, 58), intArrayOf(44, 48, 51, 55), intArrayOf(43, 48, 50, 55),
            intArrayOf(41, 44, 48, 51), intArrayOf(44, 48, 51, 55), intArrayOf(46, 50, 53, 58), intArrayOf(43, 47, 50, 55),
        )
        val bassRoots = intArrayOf(
            36, 32, 39, 34,
            36, 32, 39, 34,
            29, 36, 32, 31,
            29, 32, 34, 31,
        )

        val melody = listOf(
            // Bars 1-4: midnight highway horizon
            67 to 4, 72 to 2, 70 to 2, 67 to 4, 63 to 4,
            68 to 4, 67 to 2, 63 to 2, 67 to 6, 0 to 2,
            70 to 4, 75 to 2, 74 to 2, 70 to 4, 67 to 4,
            65 to 4, 67 to 2, 70 to 2, 67 to 6, 0 to 2,
            // Bars 5-8: soaring chorus
            72 to 3, 74 to 1, 75 to 4, 74 to 2, 72 to 2, 70 to 4,
            68 to 3, 70 to 1, 72 to 4, 70 to 2, 68 to 2, 67 to 4,
            75 to 4, 74 to 2, 70 to 2, 72 to 4, 67 to 4,
            65 to 4, 63 to 2, 65 to 2, 67 to 6, 0 to 2,
            // Bars 9-12: nostalgic bridge
            68 to 2, 72 to 2, 75 to 4, 72 to 2, 68 to 2, 65 to 4,
            67 to 2, 70 to 2, 72 to 4, 70 to 2, 67 to 2, 63 to 4,
            68 to 2, 72 to 2, 75 to 4, 74 to 2, 72 to 2, 70 to 4,
            74 to 4, 72 to 2, 70 to 2, 72 to 6, 0 to 2,
            // Bars 13-16: golden fade
            77 to 4, 75 to 2, 72 to 2, 68 to 4, 65 to 4,
            75 to 4, 74 to 2, 72 to 2, 70 to 4, 68 to 4,
            70 to 3, 72 to 1, 74 to 4, 70 to 4, 65 to 4,
            67 to 4, 65 to 2, 63 to 2, 62 to 4, 0 to 4,
        )

        renderMelodyTrack(mix, melody, samplesPerStep, totalSamples) { start, len, freq, vib ->
            renderChorusSynthLead(mix, start, len, freq, vib, gain = 0.24)
        }

        var lfsr = 0x7E2A91B3
        for (bar in 0 until 16) {
            val chord = barChords[bar]
            val bass = bassRoots[bar]
            val barStart = bar * 16 * samplesPerStep
            renderWarmPadChord(mix, barStart, 16 * samplesPerStep, chord, gain = 0.085)

            for (step in 0 until 16) {
                val start = (bar * 16 + step) * samplesPerStep
                // Rolling 8th-note outrun bass
                if (step % 2 == 0) {
                    val bMidi = if (step % 8 == 6) bass + 12 else bass
                    renderTriangleBass(mix, start, (samplesPerStep * 1.7).toInt().coerceAtMost(totalSamples - start), midiToFreq(bMidi), 0.26)
                }
                // Shimmering synth arps
                if (step % 2 == 1) {
                    val arp = chord[(step / 2) % chord.size] + 12
                    renderArpNote(mix, start, (samplesPerStep * 1.4).toInt().coerceAtMost(totalSamples - start), midiToFreq(arp), 0.075)
                }
                // Classic 80s 4-on-the-floor kick & gated snare
                if (step % 4 == 0) renderKick(mix, start, 0.28)
                if (step == 4 || step == 12) lfsr = renderSnare(mix, start, lfsr, 0.16)
                if (step % 2 == 1) lfsr = renderHiHat(mix, start, lfsr, 0.036)
            }
        }
        return finalizePcm(mix)
    }

    /**
     * Track 3: "Nabız Matrisi" — Classic Upbeat Neon Arcade (D Dorian / Minor, 132 BPM)
     */
    private fun buildPulseMatrixPcm(samplesPerStep: Int): ShortArray {
        val totalSteps = 256
        val totalSamples = totalSteps * samplesPerStep
        val mix = DoubleArray(totalSamples)

        val barChords = arrayOf(
            intArrayOf(50, 53, 57, 60), intArrayOf(46, 50, 53, 57), intArrayOf(48, 52, 55, 57), intArrayOf(45, 48, 52, 55),
            intArrayOf(50, 53, 57, 60), intArrayOf(46, 50, 53, 57), intArrayOf(48, 52, 55, 60), intArrayOf(45, 50, 52, 57),
            intArrayOf(43, 46, 50, 53), intArrayOf(45, 48, 52, 55), intArrayOf(46, 50, 53, 57), intArrayOf(48, 52, 55, 60),
            intArrayOf(50, 53, 57, 60), intArrayOf(41, 45, 48, 52), intArrayOf(43, 46, 50, 53), intArrayOf(48, 52, 55, 58),
        )
        val barBassRoots = intArrayOf(
            38, 34, 36, 33,
            38, 34, 36, 33,
            31, 33, 34, 36,
            38, 29, 31, 36,
        )

        val melody = listOf(
            62 to 2, 65 to 1, 69 to 1, 67 to 2, 65 to 2, 62 to 2, 60 to 2, 62 to 4,
            65 to 2, 69 to 1, 70 to 1, 69 to 2, 65 to 2, 62 to 2, 65 to 2, 67 to 4,
            67 to 2, 72 to 2, 71 to 2, 69 to 2, 67 to 2, 64 to 2, 60 to 4,
            64 to 2, 67 to 2, 69 to 2, 67 to 2, 64 to 2, 60 to 2, 57 to 4,

            62 to 2, 65 to 1, 69 to 1, 72 to 2, 69 to 2, 67 to 2, 65 to 2, 69 to 4,
            70 to 2, 69 to 1, 65 to 1, 62 to 2, 65 to 2, 69 to 2, 70 to 2, 72 to 4,
            72 to 2, 74 to 2, 72 to 2, 69 to 2, 67 to 2, 64 to 2, 67 to 4,
            69 to 3, 67 to 1, 64 to 2, 62 to 2, 64 to 4, 0 to 4,

            67 to 2, 70 to 2, 74 to 2, 70 to 2, 67 to 2, 65 to 2, 67 to 4,
            69 to 2, 72 to 2, 76 to 2, 72 to 2, 69 to 2, 67 to 2, 69 to 4,
            70 to 2, 74 to 2, 77 to 2, 74 to 2, 70 to 2, 69 to 2, 65 to 4,
            72 to 2, 74 to 2, 76 to 2, 74 to 2, 72 to 2, 67 to 2, 64 to 4,

            74 to 2, 72 to 1, 69 to 1, 65 to 2, 69 to 2, 74 to 2, 72 to 2, 69 to 4,
            69 to 2, 65 to 2, 64 to 2, 60 to 2, 65 to 2, 69 to 2, 72 to 4,
            70 to 2, 69 to 1, 67 to 1, 65 to 2, 62 to 2, 67 to 2, 70 to 2, 74 to 4,
            72 to 2, 70 to 2, 67 to 2, 64 to 2, 67 to 2, 64 to 2, 60 to 2, 0 to 2,
        )

        renderMelodyTrack(mix, melody, samplesPerStep, totalSamples) { start, len, freq, vib ->
            renderWarmPulseLead(mix, start, len, freq, vib, gain = 0.25, cutoffAlpha = 0.36)
        }

        var lfsr = 0x5A3F1B27
        for (bar in 0 until 16) {
            val rootMidi = barBassRoots[bar]
            val chord = barChords[bar]
            for (step in 0 until 16) {
                val start = (bar * 16 + step) * samplesPerStep
                if (step % 2 == 0) {
                    val octaveOffset = if (step % 4 == 2) 12 else 0
                    val bassLen = (samplesPerStep * 1.75).toInt().coerceAtMost(totalSamples - start)
                    renderTriangleBass(mix, start, bassLen, midiToFreq(rootMidi + octaveOffset), 0.26)
                }
                val arpNote = chord[step % chord.size] + 12
                renderArpNote(mix, start, (samplesPerStep * 0.85).toInt().coerceAtMost(totalSamples - start), midiToFreq(arpNote), 0.095)
                if (step == 0 || step == 6 || step == 8 || (bar % 4 == 3 && step == 14)) {
                    renderKick(mix, start, 0.30)
                }
                if (step == 4 || step == 12) {
                    lfsr = renderSnare(mix, start, lfsr, 0.14)
                } else if (step % 2 == 1) {
                    lfsr = renderHiHat(mix, start, lfsr, 0.04)
                }
            }
        }
        return finalizePcm(mix)
    }

    /**
     * Track 4: "Kozmik Sürüklenme" — Deep Ambient Retro Space / Chill Chiptune (E Minor, 92 BPM)
     * Tender FM crystal chimes + warm floating synth pad + heartbeat bass + delicate pulse countermelody.
     */
    private fun buildCosmicDriftPcm(samplesPerStep: Int): ShortArray {
        val totalSteps = 256
        val totalSamples = totalSteps * samplesPerStep
        val mix = DoubleArray(totalSamples)

        // Em9 -> Cmaj7 -> G -> D/F# (Bars 1-8); Am7 -> Em9 -> Cmaj7 -> B7sus4 (Bars 9-16)
        val barChords = arrayOf(
            intArrayOf(52, 55, 59, 66), intArrayOf(48, 52, 55, 59), intArrayOf(55, 59, 62, 67), intArrayOf(50, 54, 57, 62),
            intArrayOf(52, 55, 59, 66), intArrayOf(48, 52, 55, 59), intArrayOf(55, 59, 62, 67), intArrayOf(50, 54, 57, 64),
            intArrayOf(45, 48, 52, 55), intArrayOf(52, 55, 59, 66), intArrayOf(48, 52, 55, 59), intArrayOf(47, 52, 54, 59),
            intArrayOf(45, 48, 52, 55), intArrayOf(48, 52, 55, 59), intArrayOf(50, 54, 57, 62), intArrayOf(47, 51, 54, 59),
        )
        val bassRoots = intArrayOf(
            40, 36, 43, 42,
            40, 36, 43, 42,
            33, 40, 36, 35,
            33, 36, 38, 35,
        )

        val melody = listOf(
            // Bars 1-4: weightless starlight
            71 to 4, 74 to 2, 76 to 2, 74 to 4, 71 to 4,
            67 to 4, 71 to 2, 72 to 2, 71 to 6, 0 to 2,
            74 to 4, 79 to 2, 78 to 2, 74 to 4, 71 to 4,
            69 to 4, 67 to 2, 66 to 2, 67 to 6, 0 to 2,
            // Bars 5-8: emotional swell
            76 to 4, 74 to 2, 71 to 2, 74 to 4, 71 to 4,
            72 to 4, 71 to 2, 67 to 2, 64 to 6, 0 to 2,
            67 to 2, 71 to 2, 74 to 4, 78 to 4, 74 to 4,
            76 to 4, 74 to 2, 71 to 2, 69 to 6, 0 to 2,
            // Bars 9-12: deep contemplation
            72 to 4, 76 to 2, 79 to 2, 76 to 4, 72 to 4,
            71 to 4, 74 to 2, 76 to 2, 74 to 6, 0 to 2,
            72 to 4, 71 to 2, 67 to 2, 64 to 4, 67 to 4,
            66 to 4, 64 to 2, 62 to 2, 64 to 6, 0 to 2,
            // Bars 13-16: peaceful return
            69 to 4, 72 to 2, 76 to 2, 74 to 4, 72 to 4,
            71 to 4, 67 to 2, 64 to 2, 67 to 6, 0 to 2,
            66 to 4, 69 to 2, 74 to 2, 71 to 4, 69 to 4,
            67 to 4, 66 to 2, 64 to 2, 64 to 4, 0 to 4,
        )

        renderMelodyTrack(mix, melody, samplesPerStep, totalSamples) { start, len, freq, vib ->
            renderFmBell(mix, start, len, freq, gain = 0.22)
            renderWarmPulseLead(mix, start, len, freq, vib, gain = 0.11, cutoffAlpha = 0.22)
        }

        var lfsr = 0x29B48C17
        for (bar in 0 until 16) {
            val chord = barChords[bar]
            val bass = bassRoots[bar]
            val barStart = bar * 16 * samplesPerStep
            renderWarmPadChord(mix, barStart, 16 * samplesPerStep, chord, gain = 0.085)

            for (step in 0 until 16) {
                val start = (bar * 16 + step) * samplesPerStep
                if (step == 0 || step == 8) {
                    val bassLen = (samplesPerStep * 7).coerceAtMost(totalSamples - start)
                    renderTriangleBass(mix, start, bassLen, midiToFreq(bass), 0.24)
                }
                if (step % 4 == 2) {
                    val arp = chord[(step / 4) % chord.size] + 12
                    renderFmBell(mix, start, (samplesPerStep * 4).coerceAtMost(totalSamples - start), midiToFreq(arp), 0.075)
                }
                if (step == 0 || step == 10) renderKick(mix, start, 0.18)
                if (step == 8) lfsr = renderHiHat(mix, start, lfsr, 0.024)
            }
        }
        return finalizePcm(mix)
    }

    private inline fun renderMelodyTrack(
        mix: DoubleArray,
        melody: List<Pair<Int, Int>>,
        samplesPerStep: Int,
        totalSamples: Int,
        renderer: (start: Int, length: Int, freq: Double, vibrato: Boolean) -> Unit,
    ) {
        var stepCursor = 0
        for ((midi, lenSteps) in melody) {
            if (midi > 0 && stepCursor < 256) {
                val start = stepCursor * samplesPerStep
                val len = (lenSteps * samplesPerStep).coerceAtMost(totalSamples - start)
                renderer(start, len, midiToFreq(midi), lenSteps >= 3)
            }
            stepCursor += lenSteps
        }
    }

    private fun renderWarmPulseLead(
        mix: DoubleArray,
        start: Int,
        length: Int,
        baseFreq: Double,
        withVibrato: Boolean,
        gain: Double,
        cutoffAlpha: Double,
    ) {
        var phase = 0.0
        var lp = 0.0
        val attackSamples = 320
        val releaseSamples = 520
        for (i in 0 until length) {
            val t = i.toDouble() / SAMPLE_RATE
            val vibrato = if (withVibrato && i > attackSamples * 2) {
                1.0 + 0.0055 * sin(2.0 * PI * 5.4 * t)
            } else {
                1.0
            }
            phase += 2.0 * PI * baseFreq * vibrato / SAMPLE_RATE

            val raw = 0.65 * tanh(1.9 * sin(phase)) + 0.22 * sin(2.0 * phase) + 0.13 * sin(3.0 * phase)
            lp += cutoffAlpha * (raw - lp)

            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val release = if (i > length - releaseSamples) {
                ((length - i).coerceAtLeast(0)).toDouble() / releaseSamples
            } else {
                1.0
            }
            val decay = exp(-1.8 * (i.toDouble() / length))
            mix[start + i] += lp * attack * release * (0.48 + 0.52 * decay) * gain
        }
    }

    private fun renderChorusSynthLead(
        mix: DoubleArray,
        start: Int,
        length: Int,
        baseFreq: Double,
        withVibrato: Boolean,
        gain: Double,
    ) {
        var phaseA = 0.0
        var phaseB = 0.0
        var lp = 0.0
        val attackSamples = 360
        val releaseSamples = 600
        for (i in 0 until length) {
            val t = i.toDouble() / SAMPLE_RATE
            val vibrato = if (withVibrato && i > attackSamples * 2) {
                1.0 + 0.005 * sin(2.0 * PI * 5.0 * t)
            } else {
                1.0
            }
            phaseA += 2.0 * PI * baseFreq * 0.997 * vibrato / SAMPLE_RATE
            phaseB += 2.0 * PI * baseFreq * 1.003 * vibrato / SAMPLE_RATE

            val raw = 0.5 * tanh(1.6 * sin(phaseA)) + 0.5 * tanh(1.6 * sin(phaseB)) + 0.2 * sin(2.0 * phaseA)
            lp += 0.26 * (raw - lp)

            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val release = if (i > length - releaseSamples) {
                ((length - i).coerceAtLeast(0)).toDouble() / releaseSamples
            } else {
                1.0
            }
            val decay = exp(-1.5 * (i.toDouble() / length))
            mix[start + i] += lp * attack * release * (0.55 + 0.45 * decay) * gain
        }
    }

    private fun renderFmBell(mix: DoubleArray, start: Int, length: Int, freq: Double, gain: Double) {
        var carrier = 0.0
        var modulator = 0.0
        val attackSamples = 110
        val releaseSamples = 400
        for (i in 0 until length) {
            val tNorm = i.toDouble() / length
            carrier += 2.0 * PI * freq / SAMPLE_RATE
            modulator += 2.0 * PI * (freq * 2.0) / SAMPLE_RATE
            val modIndex = 1.45 * exp(-5.0 * tNorm)
            val wave = sin(carrier + modIndex * sin(modulator))
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val release = if (i > length - releaseSamples) {
                ((length - i).coerceAtLeast(0)).toDouble() / releaseSamples
            } else {
                1.0
            }
            val env = exp(-3.6 * tNorm)
            mix[start + i] += wave * attack * release * env * gain
        }
    }

    private fun renderWarmPadChord(
        mix: DoubleArray,
        start: Int,
        length: Int,
        midiNotes: IntArray,
        gain: Double,
    ) {
        val phases = DoubleArray(midiNotes.size)
        val freqs = DoubleArray(midiNotes.size) { midiToFreq(midiNotes[it]) }
        val attackSamples = (length * 0.14).toInt().coerceAtLeast(400)
        val releaseSamples = (length * 0.22).toInt().coerceAtLeast(600)
        for (i in 0 until length) {
            var sum = 0.0
            for (n in midiNotes.indices) {
                phases[n] += 2.0 * PI * freqs[n] / SAMPLE_RATE
                sum += 0.72 * sin(phases[n]) + 0.28 * sin(phases[n] * 2.0) * 0.5
            }
            val chordAvg = sum / midiNotes.size
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val release = if (i > length - releaseSamples) {
                ((length - i).coerceAtLeast(0)).toDouble() / releaseSamples
            } else {
                1.0
            }
            mix[start + i] += chordAvg * attack * release * gain
        }
    }

    private fun renderTriangleBass(
        mix: DoubleArray,
        start: Int,
        length: Int,
        freq: Double,
        gain: Double,
    ) {
        var phase = 0.0
        val attackSamples = 140
        val releaseSamples = 320
        for (i in 0 until length) {
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val wrapped = (phase / (2.0 * PI)) % 1.0
            val triangle = 4.0 * abs(wrapped - 0.5) - 1.0
            val sub = sin(phase)
            val wave = 0.55 * triangle + 0.45 * sub

            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val release = if (i > length - releaseSamples) {
                ((length - i).coerceAtLeast(0)).toDouble() / releaseSamples
            } else {
                1.0
            }
            val env = exp(-3.0 * (i.toDouble() / length))
            mix[start + i] += wave * attack * release * env * gain
        }
    }

    private fun renderArpNote(
        mix: DoubleArray,
        start: Int,
        length: Int,
        freq: Double,
        gain: Double,
    ) {
        var phase = 0.0
        val attackSamples = 90
        for (i in 0 until length) {
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val wave = 0.78 * sin(phase) + 0.22 * sin(2.0 * phase)
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val env = exp(-4.5 * (i.toDouble() / length))
            mix[start + i] += wave * attack * env * gain
        }
    }

    private fun renderKick(mix: DoubleArray, start: Int, gain: Double) {
        val len = (SAMPLE_RATE * 0.13).toInt().coerceAtMost(mix.size - start)
        var phase = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / len
            val freq = 45.0 + 95.0 * exp(-14.0 * t)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-7.5 * t) * (if (i < 50) i / 50.0 else 1.0)
            mix[start + i] += sin(phase) * env * gain
        }
    }

    private fun renderSnare(mix: DoubleArray, start: Int, seed: Int, gain: Double): Int {
        var s = seed
        val len = (SAMPLE_RATE * 0.11).toInt().coerceAtMost(mix.size - start)
        var bodyPhase = 0.0
        for (i in 0 until len) {
            s = s * 1664525 + 1013904223
            val noise = ((s ushr 16) and 0xFFFF) / 32768.0 - 1.0
            bodyPhase += 2.0 * PI * 180.0 / SAMPLE_RATE
            val t = i.toDouble() / len
            val noiseEnv = exp(-8.5 * t)
            val bodyEnv = exp(-14.0 * t)
            mix[start + i] += (noise * noiseEnv * 0.8 + sin(bodyPhase) * bodyEnv * 0.6) * gain
        }
        return s
    }

    private fun renderHiHat(mix: DoubleArray, start: Int, seed: Int, gain: Double): Int {
        var s = seed
        val len = (SAMPLE_RATE * 0.03).toInt().coerceAtMost(mix.size - start)
        var prevNoise = 0.0
        for (i in 0 until len) {
            s = s * 1664525 + 1013904223
            val raw = ((s ushr 16) and 0xFFFF) / 32768.0 - 1.0
            val hp = raw - prevNoise * 0.85
            prevNoise = raw
            val env = exp(-10.0 * (i.toDouble() / len))
            mix[start + i] += hp * env * gain
        }
        return s
    }

    private fun finalizePcm(mix: DoubleArray): ShortArray {
        val pcm = ShortArray(mix.size)
        val crossfade = 320
        for (i in mix.indices) {
            var v = tanh(mix[i] * 0.85) * MASTER_GAIN
            if (i < crossfade) {
                v *= i.toDouble() / crossfade
            } else if (i >= mix.size - crossfade) {
                v *= (mix.size - 1 - i).toDouble() / crossfade
            }
            pcm[i] = (v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return pcm
    }

    private fun midiToFreq(midi: Int): Double {
        return 440.0 * 2.0.pow((midi - 69) / 12.0)
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val CHUNK_SAMPLES = 4096
        const val MASTER_GAIN = 0.56
    }
}
