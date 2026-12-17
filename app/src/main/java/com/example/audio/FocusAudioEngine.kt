package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.FocusTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% Offline Procedural Focus Audio Engine using Android AudioTrack.
 * Zero dependency on external audio URLs. Synthesizes smooth looping soundscapes
 * on a background coroutine with independent volume control.
 */
object FocusAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    @Volatile
    private var currentTrack: FocusTrack = FocusTrack.LOFI_BEATS

    @Volatile
    private var currentVolume: Float = 0.6f

    @Volatile
    private var isCurrentlyPlaying: Boolean = false

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
    }

    fun start(track: FocusTrack, volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        if (isCurrentlyPlaying && currentTrack == track && playbackJob?.isActive == true) {
            return
        }
        currentTrack = track
        stop()
        isCurrentlyPlaying = true
        playbackJob = scope.launch {
            val sampleRate = 24000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val trackOut = runCatching {
                AudioTrack.Builder()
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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                trackOut.play()
                val frames = 1024
                val pcm = ShortArray(frames * 2)
                var sampleIndex = 0L

                // Filter state for pink/brown noise
                var b0 = 0.0
                var b1 = 0.0
                var b2 = 0.0
                var brown = 0.0
                val rng = Random(42)

                while (isActive && isCurrentlyPlaying) {
                    val vol = currentVolume
                    val activeTrack = currentTrack
                    for (i in 0 until frames) {
                        val t = sampleIndex.toDouble() / sampleRate
                        var left = 0.0
                        var right = 0.0

                        when (activeTrack) {
                            FocusTrack.LOFI_BEATS -> {
                                // Warm 4-chord lo-fi progression (2s per chord)
                                val chordIndex = ((t / 2.4).toInt()) % 4
                                val freqs = when (chordIndex) {
                                    0 -> doubleArrayOf(220.0, 261.63, 329.63, 392.0) // Am7
                                    1 -> doubleArrayOf(174.61, 220.0, 261.63, 329.63) // Fmaj7
                                    2 -> doubleArrayOf(196.0, 246.94, 293.66, 349.23) // G6
                                    else -> doubleArrayOf(164.81, 196.0, 246.94, 293.66) // Em7
                                }
                                var pad = 0.0
                                for (f in freqs) {
                                    pad += sin(2.0 * PI * f * t) * 0.14
                                }
                                val beatPhase = (t % 0.6) / 0.6
                                val softKick = if (beatPhase < 0.08) sin(2.0 * PI * 62.0 * t) * (1.0 - beatPhase / 0.08) * 0.25 else 0.0
                                val vinylCrackle = if (rng.nextFloat() > 0.996f) (rng.nextDouble() - 0.5) * 0.08 else (rng.nextDouble() - 0.5) * 0.012
                                left = pad + softKick + vinylCrackle
                                right = pad * 0.95 + softKick + vinylCrackle * 0.8
                            }

                            FocusTrack.RAIN -> {
                                val white = rng.nextDouble() * 2.0 - 1.0
                                b0 = 0.99765 * b0 + white * 0.0990460
                                b1 = 0.96300 * b1 + white * 0.2965164
                                b2 = 0.57000 * b2 + white * 1.0526913
                                val pink = (b0 + b1 + b2 + white * 0.1848) * 0.11
                                val droplet = if (rng.nextFloat() > 0.997f) sin(2.0 * PI * (600 + rng.nextInt(400)) * t) * 0.08 else 0.0
                                left = pink + droplet
                                right = pink * 0.92 - droplet * 0.6
                            }

                            FocusTrack.DEEP_FOCUS -> {
                                val base = 130.81 // C3
                                val mod = 0.85 + 0.15 * sin(2.0 * PI * 0.12 * t)
                                val pad = (
                                    sin(2.0 * PI * base * t) * 0.35 +
                                        sin(2.0 * PI * (base * 1.5) * t) * 0.25 +
                                        sin(2.0 * PI * (base * 2.0) * t) * 0.18 +
                                        sin(2.0 * PI * (base * 2.005) * t) * 0.15
                                    ) * mod * 0.45
                                left = pad
                                right = pad * 0.96
                            }

                            FocusTrack.WHITE_NOISE -> {
                                val w1 = (rng.nextDouble() * 2.0 - 1.0) * 0.24
                                val w2 = (rng.nextDouble() * 2.0 - 1.0) * 0.24
                                left = w1
                                right = w2
                            }

                            FocusTrack.SPACE -> {
                                val white = rng.nextDouble() * 2.0 - 1.0
                                brown = (brown + 0.02 * white) / 1.02
                                val drone = sin(2.0 * PI * 65.41 * t) * 0.20 + sin(2.0 * PI * 98.0 * t) * 0.12
                                val shimmer = sin(2.0 * PI * 392.0 * t) * (0.04 + 0.03 * sin(2.0 * PI * 0.08 * t))
                                left = brown * 1.6 + drone + shimmer
                                right = brown * 1.6 + drone - shimmer * 0.5
                            }

                            FocusTrack.BINAURAL_40HZ -> {
                                // 200 Hz Left, 240 Hz Right -> 40 Hz Gamma beat
                                val bed = sin(2.0 * PI * 110.0 * t) * 0.12
                                left = sin(2.0 * PI * 200.0 * t) * 0.30 + bed
                                right = sin(2.0 * PI * 240.0 * t) * 0.30 + bed
                            }
                        }

                        val lSample = (left * vol * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        val rSample = (right * vol * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        pcm[i * 2] = lSample
                        pcm[i * 2 + 1] = rSample
                        sampleIndex++
                    }
                    trackOut.write(pcm, 0, pcm.size)
                }
            } finally {
                runCatching {
                    trackOut.pause()
                    trackOut.flush()
                    trackOut.stop()
                    trackOut.release()
                }
            }
        }
    }

    fun stop() {
        isCurrentlyPlaying = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun playCompletionChime() {
        scope.launch {
            val sampleRate = 24000
            val totalFrames = (sampleRate * 0.9).toInt()
            val buf = ShortArray(totalFrames)
            val notes = doubleArrayOf(523.25, 659.25, 783.99) // C5 - E5 - G5
            for (i in 0 until totalFrames) {
                val t = i.toDouble() / sampleRate
                val noteIdx = (t / 0.25).toInt().coerceAtMost(notes.lastIndex)
                val localT = t - noteIdx * 0.25
                val env = kotlin.math.exp(-localT * 5.0)
                val sample = sin(2.0 * PI * notes[noteIdx] * t) * env * 0.35
                buf[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(buf.size * 2)
            val chime = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            runCatching {
                chime.write(buf, 0, buf.size)
                chime.play()
                kotlinx.coroutines.delay(950)
                chime.stop()
                chime.release()
            }
        }
    }
}
