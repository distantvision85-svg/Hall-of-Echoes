package com.hallofechoes.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.hallofechoes.game.engine.SoundEvent
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural 16-bit PCM synthesizer for retro dungeon SFX.
 * Generates short audio buffers on demand with zero external audio files.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val cache = mutableMapOf<SoundEvent, ShortArray>()

    @Volatile
    var isMuted: Boolean = false

    fun play(event: SoundEvent) {
        if (isMuted) return
        val pcm = cache.getOrPut(event) { synthesize(event) }
        thread(start = true, isDaemon = true, name = "hoe-sfx") {
            runCatching {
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
                val durationMs = (pcm.size * 1000L) / sampleRate + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesize(event: SoundEvent): ShortArray = when (event) {
        SoundEvent.STEP -> renderSamples(0.08) { t ->
            val env = exp(-t * 38.0)
            (sin(2.0 * PI * 92.0 * t) * 0.6 + (Random.nextDouble() * 2.0 - 1.0) * 0.35) * env * 0.45
        }
        SoundEvent.DOOR -> renderSamples(0.28) { t ->
            val env = exp(-t * 6.5)
            (sin(2.0 * PI * (68.0 + t * 25.0) * t) * 0.55 + (Random.nextDouble() * 2.0 - 1.0) * 0.3) * env * 0.55
        }
        SoundEvent.SWITCH -> renderSamples(0.07) { t ->
            val env = exp(-t * 55.0)
            sin(2.0 * PI * 1180.0 * t) * env * 0.45
        }
        SoundEvent.ATTACK -> renderSamples(0.14) { t ->
            val env = exp(-t * 20.0)
            val sweep = 420.0 - t * 1800.0
            (sin(2.0 * PI * sweep.coerceAtLeast(80.0) * t) * 0.5 + (Random.nextDouble() * 2.0 - 1.0) * 0.45) * env * 0.55
        }
        SoundEvent.SPELL -> renderSamples(0.24) { t ->
            val env = exp(-t * 9.0)
            val tone = sin(2.0 * PI * (520.0 + t * 720.0) * t) + 0.5 * sin(2.0 * PI * 1040.0 * t)
            tone * env * 0.38
        }
        SoundEvent.HURT -> renderSamples(0.18) { t ->
            val env = exp(-t * 14.0)
            (sin(2.0 * PI * (145.0 - t * 320.0).coerceAtLeast(55.0) * t) * 0.7 + (Random.nextDouble() * 2.0 - 1.0) * 0.3) * env * 0.6
        }
        SoundEvent.PICKUP -> renderSamples(0.12) { t ->
            val env = exp(-t * 18.0)
            val freq = if (t < 0.05) 660.0 else 990.0
            sin(2.0 * PI * freq * t) * env * 0.42
        }
    }

    private fun renderSamples(durationSec: Double, generator: (Double) -> Double): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(256)
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            (generator(t).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
