package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural Cyberpunk Lo-Fi background soundtrack synthesized in real time via AudioTrack.
 * Plays a warm, atmospheric 84 BPM synthwave-lofi loop (Dm9 -> Bbmaj7 -> Gm9 -> A7alt)
 * with lush low-passed synth pads, sidechained sub-bass, dusty boom-bap drums, sparse
 * neon electric-piano plucks, and subtle vinyl tape warmth.
 */
class CyberLofiMusic {
    private val sampleRate = 22050
    private val bpm = 84.0
    private val beatsPerBar = 4
    private val totalBars = 4
    private val beatSamples = (sampleRate * 60.0 / bpm).toInt()
    private val barSamples = beatSamples * beatsPerBar
    private val loopSamples = barSamples * totalBars

    @Volatile var muted: Boolean = false
    @Volatile private var running: Boolean = false
    @Volatile private var paused: Boolean = false
    private var thread: Thread? = null

    // Chord frequencies (Hz): Dm9 -> Bbmaj7 -> Gm9 -> A7alt
    private val chords = arrayOf(
        floatArrayOf(146.83f, 220.00f, 261.63f, 329.63f), // Dm7/9 voicing (D3, A3, C4, E4)
        floatArrayOf(116.54f, 220.00f, 293.66f, 349.23f), // Bbmaj7 (Bb2, A3, D4, F4)
        floatArrayOf(98.00f, 174.61f, 233.08f, 293.66f),  // Gm7 (G2, F3, Bb3, D4)
        floatArrayOf(110.00f, 196.00f, 261.63f, 349.23f)  // A7b13 dusk tension (A2, G3, C4, F4)
    )
    private val bassRoots = floatArrayOf(73.42f, 58.27f, 49.00f, 55.00f) // D2, Bb1, G1, A1

    // Sparse dreamy neon electric-piano lead steps (16 eighth-note slots per 2 bars, 0 = rest)
    private val melody = floatArrayOf(
        587.33f, 0f, 523.25f, 0f, 440.00f, 0f, 0f, 523.25f,
        659.25f, 0f, 587.33f, 0f, 440.00f, 0f, 392.00f, 0f,
        587.33f, 0f, 0f, 523.25f, 466.16f, 0f, 440.00f, 0f,
        523.25f, 0f, 440.00f, 0f, 349.23f, 0f, 329.63f, 0f
    )

    fun start() {
        if (running) {
            paused = false
            return
        }
        running = true
        paused = false
        thread = Thread({
            renderLoop()
        }, "CroakRushLofiThread").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY + 1
            start()
        }
    }

    fun pause() {
        paused = true
    }

    fun resume() {
        paused = false
    }

    fun stopAndRelease() {
        running = false
        thread?.interrupt()
        thread = null
    }

    private fun renderLoop() {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val chunkSamples = 1024
            val buffer = ShortArray(chunkSamples)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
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
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()

            val rng = Random(7742)
            var sampleIndex = 0L
            val padPhases = DoubleArray(4)
            var bassPhase = 0.0
            var leadPhase = 0.0
            var leadFreq = 0f
            var leadEnv = 0f
            var lpPad = 0f
            var lpNoise = 0f
            var currentGain = 0f

            // Drum envelope trackers
            var kickEnv = 0f
            var kickPhase = 0.0
            var snareEnv = 0f
            var hatEnv = 0f
            var lastStep = -1

            val twoPi = 2.0 * PI
            val eighthSamples = beatSamples / 2

            while (running) {
                if (paused) {
                    Thread.sleep(60L)
                    continue
                }

                val targetGain = if (muted) 0f else 0.34f
                for (i in 0 until chunkSamples) {
                    currentGain += (targetGain - currentGain) * 0.002f

                    val posInLoop = (sampleIndex % loopSamples).toInt()
                    val barIdx = (posInLoop / barSamples).coerceIn(0, totalBars - 1)
                    val posInBar = posInLoop % barSamples
                    val chord = chords[barIdx]
                    val bassFreq = bassRoots[barIdx]

                    // 8th-note rhythmic grid with gentle lo-fi swing on off-beats
                    val baseStep = (posInLoop / eighthSamples) % 32
                    val stepLocal = posInLoop % eighthSamples
                    val isOffBeat = (baseStep % 2 == 1)
                    val swingOffset = if (isOffBeat) (eighthSamples * 0.14f).toInt() else 0
                    val triggerNow = (stepLocal == swingOffset) && (baseStep != lastStep)

                    if (triggerNow) {
                        lastStep = baseStep
                        val stepInBar = baseStep % 8
                        // Laid-back boom-bap kick: beats 1 and "and" of 2 / 3
                        if (stepInBar == 0 || stepInBar == 3 || stepInBar == 5) {
                            kickEnv = 1.0f
                            kickPhase = 0.0
                        }
                        // Warm dusty snare on beats 2 and 4
                        if (stepInBar == 2 || stepInBar == 6) {
                            snareEnv = 0.85f
                        }
                        // Quiet swung hi-hat tick
                        hatEnv = if (isOffBeat) 0.32f else 0.48f

                        // Dreamy electric-piano pluck
                        val mf = melody[baseStep]
                        if (mf > 1f) {
                            leadFreq = mf
                            leadEnv = 0.72f
                            leadPhase = 0.0
                        }
                    }

                    // Smooth pad crossfade at bar start & warm breathing detune
                    val barT = posInBar.toFloat() / barSamples
                    val padEnv = 0.78f + 0.22f * sin(barT * PI).toFloat()
                    var padSum = 0f
                    val vib = 1.0 + 0.0025 * sin(sampleIndex * twoPi * 0.45 / sampleRate)
                    for (v in 0 until 4) {
                        padPhases[v] += twoPi * chord[v] * vib / sampleRate
                        // Warm triangle + soft sine blend
                        val s = sin(padPhases[v]).toFloat()
                        val tri = (2.0 / PI).toFloat() * kotlin.math.asin(s)
                        padSum += (s * 0.55f + tri * 0.45f)
                    }
                    padSum *= 0.22f * padEnv

                    // Slow low-pass filter sweep giving authentic cyberpunk lo-fi warmth
                    val cutoff = 0.095f + 0.055f * cos(sampleIndex * twoPi * 0.08 / sampleRate).toFloat()
                    lpPad += (padSum - lpPad) * cutoff

                    // Sidechain ducking against the kick!
                    val duck = 1.0f - (kickEnv * 0.48f)

                    // Deep warm sub-bass
                    bassPhase += twoPi * bassFreq / sampleRate
                    val bass = (sin(bassPhase) * 0.72 + sin(bassPhase * 2.0) * 0.14).toFloat() * 0.32f * duck

                    // Muted punchy lo-fi kick drum
                    var kick = 0f
                    if (kickEnv > 0.002f) {
                        val kf = 46f + 115f * kickEnv * kickEnv
                        kickPhase += twoPi * kf / sampleRate
                        kick = sin(kickPhase).toFloat() * kickEnv * 0.52f
                        kickEnv *= 0.9991f
                    }

                    // Dusty snare / rimshot
                    val rawNoise = rng.nextFloat() * 2f - 1f
                    var snare = 0f
                    if (snareEnv > 0.002f) {
                        snare = (rawNoise * 0.65f + sin(sampleIndex * 0.055).toFloat() * 0.22f) * snareEnv * 0.26f
                        snareEnv *= 0.9986f
                    }

                    // Soft closed hi-hat
                    var hat = 0f
                    if (hatEnv > 0.002f) {
                        hat = (rawNoise - lpNoise * 0.85f) * hatEnv * 0.11f
                        hatEnv *= 0.9968f
                    }

                    // Sparse shimmering neon electric-piano note
                    var lead = 0f
                    if (leadEnv > 0.002f) {
                        leadPhase += twoPi * leadFreq / sampleRate
                        val chime = sin(leadPhase) * 0.75 + sin(leadPhase * 2.0) * 0.20 * exp((-1.0 + leadEnv) * 4.0)
                        lead = chime.toFloat() * leadEnv * 0.20f
                        leadEnv *= 0.99978f
                    }

                    // Gentle warm vinyl hiss
                    lpNoise += (rawNoise - lpNoise) * 0.14f
                    val hiss = lpNoise * 0.012f

                    val mix = ((lpPad * duck + bass + kick + snare + hat + lead + hiss) * currentGain)
                        .coerceIn(-0.96f, 0.96f)
                    buffer[i] = (mix * Short.MAX_VALUE).toInt().toShort()
                    sampleIndex++
                }

                track.write(buffer, 0, chunkSamples)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (_: Throwable) {
            // Graceful no-op if audio output unavailable
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }
}
