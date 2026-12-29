package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight procedural retro-arcade sound synthesizer.
 * Zero external audio asset files required.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile var muted: Boolean = false

    private val jumpPcm by lazy { synthSweep(0.14f, 190f, 520f, 0.42f, triangle = true) }
    private val doubleJumpPcm by lazy { synthSweep(0.13f, 340f, 780f, 0.38f, triangle = true) }
    private val tonguePcm by lazy { synthSweep(0.11f, 640f, 180f, 0.34f, triangle = false) }
    private val latchPcm by lazy { synthSweep(0.06f, 480f, 860f, 0.25f, triangle = false) }
    private val flyCatchPcm by lazy { synthArpeggio(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 0.055f, 0.40f) }
    private val upgradeOpenPcm by lazy { synthArpeggio(floatArrayOf(392.0f, 493.88f, 587.33f, 783.99f, 987.77f), 0.06f, 0.36f) }
    private val upgradePickPcm by lazy { synthArpeggio(floatArrayOf(587.33f, 783.99f, 1174.66f), 0.06f, 0.42f) }
    private val tickPcm by lazy { synthSweep(0.045f, 880f, 660f, 0.22f, triangle = false) }
    private val fallPcm by lazy { synthSweep(0.52f, 580f, 95f, 0.42f, triangle = true) }
    private val timeUpPcm by lazy { synthArpeggio(floatArrayOf(440f, 349.23f, 293.66f, 220f), 0.095f, 0.38f) }
    private val hawkScreechPcm by lazy { synthSweep(0.32f, 2250f, 1180f, 0.32f, triangle = true) }
    private val birdSnapPcm by lazy { synthSweep(0.24f, 420f, 85f, 0.46f, triangle = true) }
    private val dodgePcm by lazy { synthArpeggio(floatArrayOf(659.25f, 987.77f), 0.045f, 0.28f) }
    private val cityShiftPcm by lazy { synthSweep(0.45f, 120f, 68f, 0.34f, triangle = true) }
    private val thunderPcm by lazy { synthThunder(1.45f, 0.36f) }
    private val cameraFlashPcm by lazy { synthSweep(0.11f, 3400f, 1100f, 0.28f, triangle = false) }
    private val batHitPcm by lazy { synthSweep(0.18f, 310f, 92f, 0.48f, triangle = true) }
    private val lightningZapPcm by lazy { synthThunder(0.75f, 0.48f) }

    fun playJump() = playAsync(jumpPcm)
    fun playDoubleJump() = playAsync(doubleJumpPcm)
    fun playTongue() = playAsync(tonguePcm)
    fun playLatch() = playAsync(latchPcm)
    fun playFlyCatch() = playAsync(flyCatchPcm)
    fun playUpgradeOpen() = playAsync(upgradeOpenPcm)
    fun playUpgradePick() = playAsync(upgradePickPcm)
    fun playTick() = playAsync(tickPcm)
    fun playFall() = playAsync(fallPcm)
    fun playTimeUp() = playAsync(timeUpPcm)
    fun playHawkScreech() = playAsync(hawkScreechPcm)
    fun playBirdSnap() = playAsync(birdSnapPcm)
    fun playDodge() = playAsync(dodgePcm)
    fun playCityShift() = playAsync(cityShiftPcm)
    fun playThunder() = playAsync(thunderPcm)
    fun playCameraFlash() = playAsync(cameraFlashPcm)
    fun playBatHit() = playAsync(batHitPcm)
    fun playLightningZap() = playAsync(lightningZapPcm)

    private fun playAsync(pcm: ShortArray) {
        if (muted) return
        executor.execute {
            try {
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = ((pcm.size * 1000L) / sampleRate) + 30L
                Thread.sleep(sleepMs)
                track.release()
            } catch (_: Throwable) {
                // Safe fallback if audio device unavailable in headless/emulator mode
            }
        }
    }

    private fun synthSweep(durationSec: Float, fStart: Float, fEnd: Float, volume: Float, triangle: Boolean): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val data = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val wave = if (triangle) {
                (2.0 / PI) * kotlin.math.asin(sin(phase))
            } else {
                sin(phase)
            }
            val env = exp(-t * 3.8).toFloat() * (1f - t * 0.25f)
            val s = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            data[i] = s.toShort()
        }
        return data
    }

    private fun synthArpeggio(freqs: FloatArray, noteDurSec: Float, volume: Float): ShortArray {
        val perNote = (sampleRate * noteDurSec).toInt()
        val total = perNote * freqs.size + (sampleRate * 0.08f).toInt()
        val data = ShortArray(total)
        var phase = 0.0
        for (n in freqs.indices) {
            val start = n * perNote
            val len = if (n == freqs.lastIndex) total - start else perNote
            val freq = freqs[n]
            for (i in 0 until len) {
                val t = i.toFloat() / len
                phase += 2.0 * PI * freq / sampleRate
                val wave = sin(phase) * 0.72 + sin(phase * 2.0) * 0.28
                val attack = (i / (sampleRate * 0.008f)).coerceAtMost(1f)
                val env = attack * exp(-t * 2.8).toFloat()
                val s = (wave * env * volume * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                data[start + i] = s.toShort()
            }
        }
        return data
    }

    private fun synthThunder(durationSec: Float, volume: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val data = ShortArray(count)
        var seed = 48271L
        var lp1 = 0f
        var lp2 = 0f
        var subPhase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            // Simple LCG white noise
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = (seed.toFloat() / 0x3fffffffL) - 1.0f
            // Double low-pass filter for warm rolling distant rumble
            val cutoff = 0.045f + 0.04f * exp(-t * 3.5).toFloat()
            lp1 += (noise - lp1) * cutoff
            lp2 += (lp1 - lp2) * (cutoff * 0.7f)
            subPhase += 2.0 * PI * (48.0 - 14.0 * t) / sampleRate
            val sub = sin(subPhase).toFloat() * 0.25f
            // Quick initial boom followed by rolling tail swell
            val attack = (t / 0.06f).coerceAtMost(1f)
            val roll = 0.65f + 0.35f * sin(t * 14f)
            val env = attack * exp(-t * 2.2).toFloat() * roll
            val sample = ((lp2 * 3.2f + sub) * env * volume * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            data[i] = sample.toShort()
        }
        return data
    }

    fun release() {
        executor.shutdownNow()
    }
}
