package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural multi-world soundtrack synthesized via AudioTrack:
 *  - JAPAN:     Japanese Hirajoshi/In-sen koto plucks, shakuhachi breath lead & taiko lo-fi beat.
 *  - MOON:      Spacey ambient pads, shimmering zero-g crystal arpeggios & deep orbital pulse.
 *  - HOLLYWOOD: Golden sunset funk/synth-pop groove with bright electric keys & brassy hook.
 *  - VALHALLA:  Nordic Viking war-drum cadence, bowed tagelharpa fifth-drone & horn melody.
 *
 * Tempo scales smoothly with [tempoScale] so the music speeds up as you catch more flies!
 */
class CyberLofiMusic {
    private val sampleRate = 22050

    @Volatile var muted: Boolean = false
    @Volatile var worldTheme: WorldTheme = WorldTheme.JAPAN
    @Volatile var tempoScale: Float = 1.0f
    @Volatile private var running: Boolean = false
    @Volatile private var paused: Boolean = false
    private var thread: Thread? = null

    // 1. NEO TOKYO — Japanese Hirajoshi (D, Eb, G, A, Bb) chords & koto melody
    private val jpChords = arrayOf(
        floatArrayOf(146.83f, 220.00f, 293.66f, 311.13f), // D5 add b9 (tense dusk koto)
        floatArrayOf(155.56f, 196.00f, 293.66f, 311.13f), // Eb/G tension
        floatArrayOf(196.00f, 233.08f, 293.66f, 392.00f), // Gm
        floatArrayOf(110.00f, 146.83f, 220.00f, 233.08f)  // A sus b9 resolution
    )
    private val jpBass = floatArrayOf(73.42f, 77.78f, 98.00f, 55.00f)
    private val jpMelody = floatArrayOf(
        587.33f, 0f, 622.25f, 587.33f, 440.00f, 0f, 392.00f, 0f,
        622.25f, 0f, 587.33f, 0f, 466.16f, 440.00f, 392.00f, 0f,
        783.99f, 0f, 622.25f, 0f, 587.33f, 440.00f, 0f, 466.16f,
        440.00f, 0f, 392.00f, 0f, 311.13f, 0f, 293.66f, 0f
    )

    // 2. LUNAR CITY — Spacey floating Lydian ambient chords & crystal arp
    private val moonChords = arrayOf(
        floatArrayOf(130.81f, 196.00f, 246.94f, 369.99f), // Cmaj7#11 (cosmic awe)
        floatArrayOf(146.83f, 220.00f, 261.63f, 329.63f), // Dm9 floating
        floatArrayOf(110.00f, 164.81f, 246.94f, 329.63f), // Am9 orbital
        floatArrayOf(98.00f, 146.83f, 220.00f, 293.66f)   // G6/9 weightless
    )
    private val moonBass = floatArrayOf(65.41f, 73.42f, 55.00f, 49.00f)
    private val moonMelody = floatArrayOf(
        523.25f, 739.99f, 987.77f, 0f, 739.99f, 0f, 523.25f, 0f,
        587.33f, 880.00f, 0f, 659.25f, 0f, 523.25f, 0f, 783.99f,
        659.25f, 0f, 987.77f, 0f, 1046.5f, 0f, 739.99f, 0f,
        587.33f, 440.00f, 0f, 659.25f, 0f, 493.88f, 0f, 0f
    )

    // 3. HOLLYWOOD — Sunny golden funk-pop synth groove (Fmaj7 -> Dm7 -> Bbmaj7 -> C9)
    private val hwChords = arrayOf(
        floatArrayOf(174.61f, 220.00f, 261.63f, 329.63f), // Fmaj7
        floatArrayOf(146.83f, 220.00f, 261.63f, 329.63f), // Dm9
        floatArrayOf(116.54f, 174.61f, 220.00f, 293.66f), // Bbmaj7
        floatArrayOf(130.81f, 196.00f, 233.08f, 293.66f)  // C9
    )
    private val hwBass = floatArrayOf(87.31f, 73.42f, 58.27f, 65.41f)
    private val hwMelody = floatArrayOf(
        523.25f, 0f, 659.25f, 698.46f, 0f, 587.33f, 523.25f, 0f,
        659.25f, 0f, 587.33f, 0f, 440.00f, 523.25f, 0f, 440.00f,
        587.33f, 0f, 698.46f, 0f, 659.25f, 587.33f, 0f, 523.25f,
        587.33f, 0f, 659.25f, 783.99f, 0f, 659.25f, 523.25f, 0f
    )

    // 4. VALHALLA — Nordic Viking war drums & open-fifth D-Dorian/Aeolian drone
    private val vkChords = arrayOf(
        floatArrayOf(146.83f, 220.00f, 293.66f, 329.63f), // D5 + E shimmer
        floatArrayOf(130.81f, 196.00f, 261.63f, 293.66f), // C5 open
        floatArrayOf(116.54f, 174.61f, 233.08f, 293.66f), // Bb5 war horn
        floatArrayOf(110.00f, 164.81f, 220.00f, 261.63f)  // Am drone
    )
    private val vkBass = floatArrayOf(73.42f, 65.41f, 58.27f, 55.00f)
    private val vkMelody = floatArrayOf(
        293.66f, 0f, 440.00f, 0f, 392.00f, 349.23f, 329.63f, 0f,
        261.63f, 0f, 392.00f, 0f, 329.63f, 0f, 293.66f, 0f,
        349.23f, 0f, 440.00f, 523.25f, 0f, 440.00f, 392.00f, 0f,
        329.63f, 0f, 293.66f, 0f, 220.00f, 0f, 293.66f, 0f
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
        }, "RooftopReptileMusic").apply {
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
            var lpLead = 0f
            var currentGain = 0f
            var smoothedTempo = 1.0f

            // Fractional 8th-note step accumulator (smooth live tempo scaling!)
            var stepAccum = 0.0
            var currentStep = 0

            // Drum envelope trackers
            var kickEnv = 0f
            var kickPhase = 0.0
            var snareEnv = 0f
            var hatEnv = 0f
            var tomEnv = 0f
            var tomPhase = 0.0
            var tomFreq = 110f

            val twoPi = 2.0 * PI

            while (running) {
                if (paused) {
                    Thread.sleep(60L)
                    continue
                }

                val theme = worldTheme
                val baseBpm = when (theme) {
                    WorldTheme.JAPAN -> 88.0
                    WorldTheme.MOON -> 72.0
                    WorldTheme.HOLLYWOOD -> 102.0
                    WorldTheme.VALHALLA -> 92.0
                }
                val chords = when (theme) {
                    WorldTheme.JAPAN -> jpChords
                    WorldTheme.MOON -> moonChords
                    WorldTheme.HOLLYWOOD -> hwChords
                    WorldTheme.VALHALLA -> vkChords
                }
                val bassRoots = when (theme) {
                    WorldTheme.JAPAN -> jpBass
                    WorldTheme.MOON -> moonBass
                    WorldTheme.HOLLYWOOD -> hwBass
                    WorldTheme.VALHALLA -> vkBass
                }
                val melody = when (theme) {
                    WorldTheme.JAPAN -> jpMelody
                    WorldTheme.MOON -> moonMelody
                    WorldTheme.HOLLYWOOD -> hwMelody
                    WorldTheme.VALHALLA -> vkMelody
                }

                val targetTempo = tempoScale.coerceIn(0.95f, 1.62f)
                val targetGain = if (muted) 0f else 0.34f

                for (i in 0 until chunkSamples) {
                    currentGain += (targetGain - currentGain) * 0.002f
                    smoothedTempo += (targetTempo - smoothedTempo) * 0.0006f

                    val eighthRateHz = (baseBpm * smoothedTempo) / 30.0 // 2 eighth notes per beat
                    stepAccum += eighthRateHz / sampleRate
                    val barIdx = (currentStep / 8) % 4
                    val stepInBar = currentStep % 8
                    val chord = chords[barIdx]
                    val bassFreq = bassRoots[barIdx]

                    if (stepAccum >= 1.0) {
                        stepAccum -= 1.0
                        currentStep = (currentStep + 1) % 32
                        val sb = currentStep % 8
                        val isOff = (sb % 2 == 1)

                        when (theme) {
                            WorldTheme.JAPAN -> {
                                // Taiko boom-bap pattern + crisp shamisen/koto pluck
                                if (sb == 0 || sb == 3 || sb == 5) { kickEnv = 1.0f; kickPhase = 0.0 }
                                if (sb == 2 || sb == 6) { snareEnv = 0.78f }
                                if (sb == 4 || sb == 7) { tomEnv = 0.70f; tomPhase = 0.0; tomFreq = if (sb == 4) 128f else 98f }
                                hatEnv = if (isOff) 0.28f else 0.44f
                            }
                            WorldTheme.MOON -> {
                                // Soft zero-G sonar heartbeat & glassy ticks
                                if (sb == 0) { kickEnv = 0.65f; kickPhase = 0.0 }
                                if (sb == 4) { snareEnv = 0.32f }
                                hatEnv = if (isOff) 0.16f else 0.24f
                            }
                            WorldTheme.HOLLYWOOD -> {
                                // Upbeat sunny four-on-the-floor funk groove!
                                if (sb == 0 || sb == 2 || sb == 4 || sb == 6) { kickEnv = 0.92f; kickPhase = 0.0 }
                                if (sb == 2 || sb == 6) { snareEnv = 0.88f }
                                hatEnv = if (isOff) 0.44f else 0.30f
                            }
                            WorldTheme.VALHALLA -> {
                                // Thunderous Viking war-drum marching cadence!
                                if (sb == 0 || sb == 3 || sb == 4 || sb == 6) { kickEnv = 1.0f; kickPhase = 0.0 }
                                if (sb == 2 || sb == 5 || sb == 7) { tomEnv = 0.92f; tomPhase = 0.0; tomFreq = if (sb == 2) 108f else 84f }
                                if (sb == 6) { snareEnv = 0.56f }
                                hatEnv = if (sb % 2 == 0) 0.22f else 0.0f
                            }
                        }

                        val mf = melody[currentStep]
                        if (mf > 1f) {
                            leadFreq = mf
                            leadEnv = if (theme == WorldTheme.MOON) 0.62f else 0.78f
                            leadPhase = 0.0
                        }
                    }

                    // Smooth breathing pad / drone layer
                    val vibAmt = when (theme) {
                        WorldTheme.MOON -> 0.0055
                        WorldTheme.VALHALLA -> 0.0038
                        else -> 0.0022
                    }
                    val vib = 1.0 + vibAmt * sin(sampleIndex * twoPi * 0.42 / sampleRate)
                    var padSum = 0f
                    for (v in 0 until 4) {
                        padPhases[v] += twoPi * chord[v] * vib / sampleRate
                        val s = sin(padPhases[v]).toFloat()
                        val tri = (2.0 / PI).toFloat() * asin(s)
                        padSum += when (theme) {
                            WorldTheme.VALHALLA -> (s * 0.40f + tri * 0.60f) // bowed fifth drone
                            WorldTheme.MOON -> (s * 0.88f + tri * 0.12f)     // silky space pad
                            else -> (s * 0.55f + tri * 0.45f)
                        }
                    }
                    padSum *= 0.22f
                    val cutoff = when (theme) {
                        WorldTheme.MOON -> 0.065f + 0.045f * cos(sampleIndex * twoPi * 0.06 / sampleRate).toFloat()
                        WorldTheme.HOLLYWOOD -> 0.16f + 0.05f * cos(sampleIndex * twoPi * 0.12 / sampleRate).toFloat()
                        else -> 0.10f + 0.05f * cos(sampleIndex * twoPi * 0.08 / sampleRate).toFloat()
                    }
                    lpPad += (padSum - lpPad) * cutoff

                    val duck = 1.0f - (kickEnv * if (theme == WorldTheme.HOLLYWOOD) 0.55f else 0.42f)

                    // Bass / Norse sub drone
                    bassPhase += twoPi * bassFreq / sampleRate
                    val bass = (sin(bassPhase) * 0.72 + sin(bassPhase * 2.0) * 0.18).toFloat() *
                        (if (theme == WorldTheme.VALHALLA) 0.36f else 0.30f) * duck

                    // Kick / Taiko / War Drum
                    var kick = 0f
                    if (kickEnv > 0.002f) {
                        val baseK = if (theme == WorldTheme.VALHALLA) 40f else 48f
                        val sweepK = if (theme == WorldTheme.JAPAN) 132f else 112f
                        val kf = baseK + sweepK * kickEnv * kickEnv
                        kickPhase += twoPi * kf / sampleRate
                        kick = sin(kickPhase).toFloat() * kickEnv * (if (theme == WorldTheme.MOON) 0.34f else 0.52f)
                        kickEnv *= if (theme == WorldTheme.VALHALLA) 0.99935f else 0.99905f
                    }

                    // Mid tom / taiko rim
                    var tom = 0f
                    if (tomEnv > 0.002f) {
                        tomPhase += twoPi * (tomFreq + 42f * tomEnv) / sampleRate
                        tom = sin(tomPhase).toFloat() * tomEnv * 0.32f
                        tomEnv *= 0.9991f
                    }

                    // Snare / rimshot
                    val rawNoise = rng.nextFloat() * 2f - 1f
                    var snare = 0f
                    if (snareEnv > 0.002f) {
                        snare = (rawNoise * 0.65f + sin(sampleIndex * 0.055).toFloat() * 0.22f) * snareEnv * 0.24f
                        snareEnv *= 0.9985f
                    }

                    // Hi-hat / cosmic shimmer tick
                    var hat = 0f
                    if (hatEnv > 0.002f) {
                        hat = (rawNoise - lpNoise * 0.85f) * hatEnv * 0.10f
                        hatEnv *= 0.9968f
                    }

                    // Bespoke lead voice per world!
                    var lead = 0f
                    if (leadEnv > 0.002f) {
                        leadPhase += twoPi * leadFreq / sampleRate
                        val rawLead = when (theme) {
                            WorldTheme.JAPAN -> {
                                // Plucked koto harmonic decay!
                                (sin(leadPhase) * 0.60 + sin(leadPhase * 2.0) * 0.30 * leadEnv + sin(leadPhase * 3.0) * 0.18 * leadEnv * leadEnv).toFloat()
                            }
                            WorldTheme.MOON -> {
                                // Shimmering glassy bell / space chime
                                (sin(leadPhase) * 0.72 + sin(leadPhase * 2.76) * 0.24 * exp((-1.0 + leadEnv) * 4.5)).toFloat()
                            }
                            WorldTheme.HOLLYWOOD -> {
                                // Bright sunset electric piano / funk pluck
                                (sin(leadPhase) * 0.68 + asin(sin(leadPhase)) * (0.36 / PI) + sin(leadPhase * 2.0) * 0.18).toFloat()
                            }
                            WorldTheme.VALHALLA -> {
                                // Deep brassy Viking horn / bowed string
                                val tri = (2.0 / PI) * asin(sin(leadPhase))
                                (tri * 0.72 + sin(leadPhase * 1.5) * 0.26 + sin(leadPhase * 2.0) * 0.22).toFloat()
                            }
                        }
                        lpLead += (rawLead - lpLead) * (if (theme == WorldTheme.VALHALLA) 0.28f else 0.48f)
                        lead = lpLead * leadEnv * (if (theme == WorldTheme.VALHALLA) 0.28f else 0.22f)
                        leadEnv *= when (theme) {
                            WorldTheme.JAPAN -> 0.99968f
                            WorldTheme.MOON -> 0.99985f
                            WorldTheme.VALHALLA -> 0.99982f
                            WorldTheme.HOLLYWOOD -> 0.99972f
                        }
                    }

                    lpNoise += (rawNoise - lpNoise) * 0.14f
                    val hiss = lpNoise * (if (theme == WorldTheme.MOON) 0.006f else 0.011f)

                    val mix = ((lpPad * duck + bass + kick + tom + snare + hat + lead + hiss) * currentGain)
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
