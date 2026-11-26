package com.drnitz.youcan.core.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.drnitz.youcan.data.preferences.AmbientSoundType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/**
 * Procedural offline sound engine for focus soundscapes.
 *
 * Synthesizes pure mathematical audio in real-time via [AudioTrack] without requiring any
 * audio asset downloads, internet permissions, or external codecs (0 MB storage footprint).
 *
 * Supported generators:
 * - [AmbientSoundType.BROWN_NOISE]: Low-frequency integrated brownian noise for ADHD / deep reading.
 * - [AmbientSoundType.PINK_RAIN]: 1/f pink noise with stochastic droplet impulses.
 * - [AmbientSoundType.BINAURAL_40HZ]: 200Hz / 240Hz stereo sine waves yielding 40Hz Gamma wave entrainment.
 * - [AmbientSoundType.CLOCK_TICK]: Rhythmic 1Hz soft escapement click.
 */
class AmbientAudioEngine(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)
) {

    private val lock = Any()
    private var audioTrack: AudioTrack? = null
    private var synthesisJob: Job? = null

    @Volatile
    private var currentType: AmbientSoundType = AmbientSoundType.NONE

    @Volatile
    private var currentVolume: Float = 0.6f

    val activeSoundType: AmbientSoundType
        get() = currentType

    val isPlaying: Boolean
        get() = synthesisJob?.isActive == true && currentType != AmbientSoundType.NONE

    /**
     * Start playing or switch to a new soundscape. If type is [AmbientSoundType.NONE], playback stops.
     */
    fun play(type: AmbientSoundType, volume: Float = currentVolume) {
        synchronized(lock) {
            currentVolume = volume.coerceIn(0f, 1f)
            if (type == AmbientSoundType.NONE) {
                stop()
                return
            }

            if (currentType == type && isPlaying) {
                // Already playing this type; just update volume
                applyVolume(currentVolume)
                return
            }

            stopInternal()
            currentType = type
            startSynthesis(type)
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        applyVolume(currentVolume)
    }

    fun stop() {
        synchronized(lock) {
            currentType = AmbientSoundType.NONE
            stopInternal()
        }
    }

    private fun applyVolume(vol: Float) {
        synchronized(lock) {
            runCatching {
                audioTrack?.setVolume(vol)
            }
        }
    }

    private fun stopInternal() {
        synthesisJob?.cancel()
        synthesisJob = null

        audioTrack?.let { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.release()
            }
        }
        audioTrack = null
    }

    private fun startSynthesis(type: AmbientSoundType) {
        synthesisJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 44100
            val channelConfig = AudioFormat.CHANNEL_OUT_STEREO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBufSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            val bufferSize = (minBufSize * 2).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(audioFormat)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            synchronized(lock) {
                audioTrack = track
                applyVolume(currentVolume)
            }

            try {
                track.play()
            } catch (e: Exception) {
                return@launch
            }

            val shortBuffer = ShortArray(bufferSize / 2) // Stereo pairs: [L0, R0, L1, R1, ...]
            val frameCount = shortBuffer.size / 2

            // Generator state variables
            val random = Random()
            var brownL = 0.0
            var brownR = 0.0

            // Pink noise filter state (Paul Kellet's filter bank)
            var b0L = 0.0; var b1L = 0.0; var b2L = 0.0; var b3L = 0.0; var b4L = 0.0; var b5L = 0.0; var b6L = 0.0
            var b0R = 0.0; var b1R = 0.0; var b2R = 0.0; var b3R = 0.0; var b4R = 0.0; var b5R = 0.0; var b6R = 0.0

            // Binaural phase accumulators
            var phaseLeft = 0.0
            var phaseRight = 0.0
            val carrierHz = 216.0
            val beatHz = 40.0 // Gamma frequency
            val freqLeft = carrierHz - (beatHz / 2.0)   // 196 Hz
            val freqRight = carrierHz + (beatHz / 2.0)  // 236 Hz
            val stepLeft = (2.0 * PI * freqLeft) / sampleRate
            val stepRight = (2.0 * PI * freqRight) / sampleRate

            // Clock tick state
            var sampleClock = 0L

            // Fireplace crackle state
            var fireBrownL = 0.0
            var fireBrownR = 0.0
            var crackleRem1 = 0
            var crackleFreq1 = 1400.0
            var cracklePhase1 = 0.0
            var crackleAmp1 = 0.0
            var crackleRem2 = 0
            var crackleFreq2 = 2200.0
            var cracklePhase2 = 0.0
            var crackleAmp2 = 0.0

            // Night crickets state
            var cricketClock = 0L
            var cricketPhaseL = 0.0
            var cricketPhaseR = 0.0
            val cricketStepL = (2.0 * PI * 4600.0) / sampleRate
            val cricketStepR = (2.0 * PI * 4750.0) / sampleRate

            try {
                while (isActive) {
                    when (type) {
                        AmbientSoundType.BROWN_NOISE -> {
                            for (i in 0 until frameCount) {
                                val whiteL = (random.nextDouble() * 2.0 - 1.0)
                                val whiteR = (random.nextDouble() * 2.0 - 1.0)
                                brownL = (brownL * 0.96) + (whiteL * 0.08)
                                brownR = (brownR * 0.96) + (whiteR * 0.08)
                                val outL = (brownL * 14000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                val outR = (brownR * 14000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                shortBuffer[i * 2] = outL
                                shortBuffer[i * 2 + 1] = outR
                            }
                        }

                        AmbientSoundType.PINK_RAIN -> {
                            for (i in 0 until frameCount) {
                                val wL = random.nextDouble() * 2.0 - 1.0
                                val wR = random.nextDouble() * 2.0 - 1.0

                                b0L = 0.99886 * b0L + wL * 0.0555179
                                b1L = 0.99332 * b1L + wL * 0.0750759
                                b2L = 0.96900 * b2L + wL * 0.1538520
                                b3L = 0.86650 * b3L + wL * 0.3104856
                                b4L = 0.55000 * b4L + wL * 0.5329522
                                b5L = -0.7616 * b5L - wL * 0.0168980
                                val pinkL = (b0L + b1L + b2L + b3L + b4L + b5L + b6L + (wL * 0.5362)) * 0.11
                                b6L = wL * 0.115926

                                b0R = 0.99886 * b0R + wR * 0.0555179
                                b1R = 0.99332 * b1R + wR * 0.0750759
                                b2R = 0.96900 * b2R + wR * 0.1538520
                                b3R = 0.86650 * b3R + wR * 0.3104856
                                b4R = 0.55000 * b4R + wR * 0.5329522
                                b5R = -0.7616 * b5R - wR * 0.0168980
                                val pinkR = (b0R + b1R + b2R + b3R + b4R + b5R + b6R + (wR * 0.5362)) * 0.11
                                b6R = wR * 0.115926

                                // Stochastic droplet burst (rain tap effect)
                                val drop = if (random.nextFloat() < 0.00035f) (random.nextDouble() * 0.8) else 0.0

                                val outL = ((pinkL + drop) * 11000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                val outR = ((pinkR + drop) * 11000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                shortBuffer[i * 2] = outL
                                shortBuffer[i * 2 + 1] = outR
                            }
                        }

                        AmbientSoundType.BINAURAL_40HZ -> {
                            for (i in 0 until frameCount) {
                                val sL = sin(phaseLeft)
                                val sR = sin(phaseRight)
                                phaseLeft += stepLeft
                                if (phaseLeft > 2.0 * PI) phaseLeft -= 2.0 * PI
                                phaseRight += stepRight
                                if (phaseRight > 2.0 * PI) phaseRight -= 2.0 * PI

                                val outL = (sL * 15000.0).toInt().toShort()
                                val outR = (sR * 15000.0).toInt().toShort()
                                shortBuffer[i * 2] = outL
                                shortBuffer[i * 2 + 1] = outR
                            }
                        }

                        AmbientSoundType.CLOCK_TICK -> {
                            for (i in 0 until frameCount) {
                                val sampleInSec = (sampleClock % sampleRate).toInt()
                                sampleClock++
                                // A gentle decaying impulse during first 1200 samples (~27ms) of each second
                                val tick = if (sampleInSec < 1200) {
                                    val progress = sampleInSec / 1200.0
                                    val decay = 1.0 - progress
                                    val freq = 1200.0 - (progress * 400.0)
                                    val impulse = sin(2.0 * PI * freq * (sampleInSec.toDouble() / sampleRate)) * decay * decay
                                    (impulse * 16000.0).toInt().toShort()
                                } else {
                                    0.toShort()
                                }
                                shortBuffer[i * 2] = tick
                                shortBuffer[i * 2 + 1] = tick
                            }
                        }

                        AmbientSoundType.FIREPLACE_CRACKLE -> {
                            for (i in 0 until frameCount) {
                                val wL = (random.nextDouble() * 2.0 - 1.0)
                                val wR = (random.nextDouble() * 2.0 - 1.0)
                                fireBrownL = (fireBrownL * 0.94) + (wL * 0.06)
                                fireBrownR = (fireBrownR * 0.94) + (wR * 0.06)
                                var crackleL = 0.0
                                var crackleR = 0.0

                                if (crackleRem1 <= 0 && random.nextFloat() < 0.0007f) {
                                    crackleRem1 = random.nextInt(900) + 150
                                    crackleFreq1 = 700.0 + random.nextDouble() * 2400.0
                                    crackleAmp1 = 0.4 + random.nextDouble() * 0.8
                                }
                                if (crackleRem2 <= 0 && random.nextFloat() < 0.0004f) {
                                    crackleRem2 = random.nextInt(1200) + 200
                                    crackleFreq2 = 1200.0 + random.nextDouble() * 2800.0
                                    crackleAmp2 = 0.3 + random.nextDouble() * 0.7
                                }

                                if (crackleRem1 > 0) {
                                    val decay = crackleRem1.toDouble() / 1050.0
                                    crackleL += sin(cracklePhase1) * decay * decay * crackleAmp1
                                    cracklePhase1 += (2.0 * PI * crackleFreq1) / sampleRate
                                    crackleRem1--
                                }
                                if (crackleRem2 > 0) {
                                    val decay = crackleRem2.toDouble() / 1400.0
                                    crackleR += sin(cracklePhase2) * decay * decay * crackleAmp2
                                    cracklePhase2 += (2.0 * PI * crackleFreq2) / sampleRate
                                    crackleRem2--
                                }

                                val outL = ((fireBrownL * 0.55 + crackleL * 0.75) * 16000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                val outR = ((fireBrownR * 0.55 + crackleR * 0.75) * 16000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                shortBuffer[i * 2] = outL
                                shortBuffer[i * 2 + 1] = outR
                            }
                        }

                        AmbientSoundType.NIGHT_CRICKETS -> {
                            for (i in 0 until frameCount) {
                                val wL = (random.nextDouble() * 2.0 - 1.0)
                                val wR = (random.nextDouble() * 2.0 - 1.0)
                                b0L = (b0L * 0.98) + (wL * 0.02)
                                b0R = (b0R * 0.98) + (wR * 0.02)

                                val cycleSample = (cricketClock % (sampleRate * 2L)).toInt()
                                cricketClock++

                                var chirpL = 0.0
                                if (cycleSample < 3000) {
                                    val subIndex = cycleSample % 1000
                                    if (subIndex < 600) {
                                        val env = sin((subIndex / 600.0) * PI)
                                        chirpL = sin(cricketPhaseL) * env * 0.35
                                    }
                                }
                                cricketPhaseL += cricketStepL
                                if (cricketPhaseL > 2.0 * PI) cricketPhaseL -= 2.0 * PI

                                var chirpR = 0.0
                                val offsetSample = cycleSample - 22000
                                if (offsetSample in 0 until 3600) {
                                    val subIndex = offsetSample % 900
                                    if (subIndex < 550) {
                                        val env = sin((subIndex / 550.0) * PI)
                                        chirpR = sin(cricketPhaseR) * env * 0.30
                                    }
                                }
                                cricketPhaseR += cricketStepR
                                if (cricketPhaseR > 2.0 * PI) cricketPhaseR -= 2.0 * PI

                                val outL = ((b0L * 0.25 + chirpL + (chirpR * 0.2)) * 14000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                val outR = ((b0R * 0.25 + chirpR + (chirpL * 0.2)) * 14000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                                shortBuffer[i * 2] = outL
                                shortBuffer[i * 2 + 1] = outR
                            }
                        }

                        AmbientSoundType.NONE -> {
                            shortBuffer.fill(0)
                        }
                    }

                    val written = track.write(shortBuffer, 0, shortBuffer.size)
                    if (written < 0) {
                        break
                    }
                }
            } catch (e: CancellationException) {
                // Coroutine cancelled normally
            } finally {
                synchronized(lock) {
                    runCatching {
                        track.stop()
                        track.release()
                    }
                    if (audioTrack === track) {
                        audioTrack = null
                    }
                }
            }
        }
    }
}
