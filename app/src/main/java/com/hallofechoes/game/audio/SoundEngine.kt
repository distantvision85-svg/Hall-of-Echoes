package com.hallofechoes.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.hallofechoes.game.engine.SoundEvent
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% offline procedural 16-bit PCM synthesizer for retro dungeon SFX.
 * Uses a bounded daemon pool, thread-safe PCM cache, and per-event debouncing
 * to avoid AudioTrack exhaustion during rapid combat or movement.
 */
/**
 * Procedural 16-bit PCM sound effect and biome ambience synthesizer backed by Android
 * `AudioTrack`.
 *
 * Generates all dungeon SFX and ambient drone loops in memory with zero external audio files.
 * Callers must invoke [release] from `ViewModel.onCleared` to stop background synthesis
 * threads and release native audio tracks.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val cache = ConcurrentHashMap<SoundEvent, ShortArray>()
    private val lastPlayedMs = ConcurrentHashMap<SoundEvent, Long>()
    private val released = AtomicBoolean(false)
    private val executor: ExecutorService = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "hoe-sfx-pool").apply { isDaemon = true }
    }

    private val ambienceLock = Any()
    private val ambienceCache = ConcurrentHashMap<Int, ShortArray>()
    private var ambienceTrack: AudioTrack? = null
    private var activeAmbienceLevel: Int = -1
    private var ambienceShouldPlay: Boolean = false

    @Volatile
    var isMuted: Boolean = false
        set(value) {
            field = value
            syncAmbiencePlayback()
        }

    @Volatile
    var sfxVolume: Float = 1.0f

    @Volatile
    var ambienceVolume: Float = 0.75f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            field = clamped
            synchronized(ambienceLock) {
                runCatching { ambienceTrack?.setVolume(clamped) }
            }
        }

    fun updateBiomeAmbience(levelIndex: Int, active: Boolean) {
        synchronized(ambienceLock) {
            val clamped = biomeIndexFor(levelIndex)
            val levelChanged = activeAmbienceLevel != clamped
            activeAmbienceLevel = clamped
            ambienceShouldPlay = active
            if (active && !isMuted && !released.get()) {
                if (levelChanged || ambienceTrack == null) {
                    stopAmbienceTrackLocked()
                    startAmbienceTrackLocked(clamped)
                }
            } else {
                stopAmbienceTrackLocked()
            }
        }
    }

    private fun syncAmbiencePlayback() {
        synchronized(ambienceLock) {
            if (isMuted || !ambienceShouldPlay || released.get()) {
                stopAmbienceTrackLocked()
            } else if (activeAmbienceLevel >= 0 && ambienceTrack == null) {
                startAmbienceTrackLocked(activeAmbienceLevel)
            }
        }
    }

    private fun startAmbienceTrackLocked(levelIndex: Int) {
        val clamped = biomeIndexFor(levelIndex)
        val pcm = ambienceCache.computeIfAbsent(clamped) { synthesizeBiomeDrone(it) }
        runCatching {
            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.setLoopPoints(0, pcm.size, -1)
            track.setVolume(ambienceVolume)
            track.play()
            ambienceTrack = track
            activeAmbienceLevel = clamped
        }
    }

    private fun stopAmbienceTrackLocked() {
        runCatching { ambienceTrack?.stop() }
        runCatching { ambienceTrack?.release() }
        ambienceTrack = null
    }

    private fun synthesizeBiomeDrone(levelIndex: Int): ShortArray {
        val durationSec = 3.0
        val count = (sampleRate * durationSec).toInt()
        val baseFreq = biomeDroneFrequencyHz(levelIndex)
        val overtoneRatio = when (biomeIndexFor(levelIndex)) {
            0 -> 1.5      // Hall of Echoes: hollow stone fifth
            1 -> 1.06     // Whispering Crypts: eerie minor second beat
            2 -> 2.0      // Sunken Aqueduct: cavern octave hum
            3 -> 1.333    // Clockwork Vault: metallic fourth
            else -> 1.25  // Echo Sanctum: dark resonant major third
        }
        val f1 = kotlin.math.round(baseFreq * durationSec) / durationSec
        val f2 = kotlin.math.round(baseFreq * overtoneRatio * durationSec) / durationSec
        val lfo = 1.0 / durationSec
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val swell = 0.72 + 0.28 * sin(2.0 * PI * lfo * t)
            val sample = (sin(2.0 * PI * f1 * t) * 0.65 + sin(2.0 * PI * f2 * t) * 0.35) * swell * 0.085
            (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        fun biomeIndexFor(levelIndex: Int): Int = levelIndex.coerceAtLeast(0) % 5

        fun biomeDroneFrequencyHz(levelIndex: Int): Double = when (biomeIndexFor(levelIndex)) {
            0 -> 58.0  // Hall of Echoes
            1 -> 52.0  // Whispering Crypts
            2 -> 65.0  // Sunken Aqueduct
            3 -> 73.0  // Clockwork Vault
            else -> 46.0 // Echo Sanctum
        }
    }

    fun play(event: SoundEvent) {
        if (isMuted || released.get()) return
        val now = System.currentTimeMillis()
        val prev = lastPlayedMs[event] ?: 0L
        if (now - prev < 45L) return
        lastPlayedMs[event] = now

        val pcm = cache.computeIfAbsent(event) { synthesize(it) }
        runCatching {
            executor.execute {
                if (isMuted || released.get()) return@execute
                var track: AudioTrack? = null
                runCatching {
                    track = AudioTrack.Builder()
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
                    track?.write(pcm, 0, pcm.size)
                    track?.setVolume(sfxVolume)
                    track?.play()
                    val durationMs = (pcm.size * 1000L) / sampleRate + 35L
                    Thread.sleep(durationMs)
                    track?.stop()
                }
                runCatching { track?.release() }
            }
        }
    }

    fun release() {
        if (released.compareAndSet(false, true)) {
            synchronized(ambienceLock) {
                stopAmbienceTrackLocked()
            }
            executor.shutdownNow()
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
        SoundEvent.BOSS_PHASE -> renderSamples(0.55) { t ->
            val env = exp(-t * 3.8)
            val growl = sin(2.0 * PI * (64.0 + sin(t * 28.0) * 9.0) * t)
            val brass = sin(2.0 * PI * 128.0 * t) * 0.45 + sin(2.0 * PI * 192.0 * t) * 0.25
            val grit = (Random.nextDouble() * 2.0 - 1.0) * 0.18
            (growl * 0.65 + brass + grit) * env * 0.55
        }
        SoundEvent.VICTORY -> renderSamples(0.85) { t ->
            val note = when {
                t < 0.16 -> 523.25 // C5
                t < 0.32 -> 659.25 // E5
                t < 0.48 -> 783.99 // G5
                else -> 1046.50    // C6
            }
            val env = if (t < 0.48) exp(-(t % 0.16) * 6.5) else exp(-(t - 0.48) * 3.2)
            val tone = sin(2.0 * PI * note * t) * 0.65 + sin(2.0 * PI * (note * 1.5) * t) * 0.22
            tone * env * 0.46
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
