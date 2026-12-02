package com.drnitz.youcan.core.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Offline neural ASR powered by continuous 16 kHz `AudioRecord` + `whisper.cpp` (`base.en-q5_1`).
 * Captures speech cleanly across natural pauses without premature cutoffs, then transcribes the
 * recorded PCM buffer offline when the user finishes speaking or pauses.
 */
class NeuralVoiceEngine(
    private val context: Context,
    private val modelManager: VoiceModelManager
) : VoiceEngine {

    companion object {
        private const val TAG = "YoucanWhisperVoice"
        private const val SAMPLE_RATE = 16000
        private const val CHUNK_SAMPLES = 1600 // 100 ms per chunk
        private const val MAX_RECORD_SECONDS = 45
        private const val MAX_RECORD_SAMPLES = SAMPLE_RATE * MAX_RECORD_SECONDS
        private const val MIN_TRANSCRIBE_SAMPLES = SAMPLE_RATE / 4 // 250 ms minimum
        private const val SPEECH_RMS_THRESHOLD = 0.022f
        private const val TAP_TRAILING_SILENCE_MS = 2200L
        private const val ENGINE_IDLE_LABEL = "Whisper Base EN (Offline)"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(VoiceSpeechState(activeEngineLabel = ENGINE_IDLE_LABEL))
    override val state: StateFlow<VoiceSpeechState> = _state.asStateFlow()

    @Volatile
    private var whisperContext: WhisperContext? = null

    @Volatile
    private var captureJob: Job? = null

    @Volatile
    private var isPushToTalkMode = false

    @Volatile
    private var finalizeCaptureRequested = false

    @Volatile
    private var cancelCaptureRequested = false

    @Volatile
    private var isDestroyed = false

    override fun isAvailable(): Boolean {
        return modelManager.isModelReady() && hasAudioPermission()
    }

    override fun startListening(pushToTalk: Boolean) {
        if (!hasAudioPermission()) {
            _state.update {
                it.copy(
                    isListening = false,
                    isPushToTalk = false,
                    error = "Microphone permission is required.",
                    activeEngineLabel = ENGINE_IDLE_LABEL
                )
            }
            return
        }

        val paths = modelManager.modelPaths()
        if (paths == null) {
            _state.update {
                it.copy(
                    isListening = false,
                    isPushToTalk = false,
                    error = "Download the offline Whisper model first.",
                    activeEngineLabel = ENGINE_IDLE_LABEL
                )
            }
            return
        }

        if (captureJob?.isActive == true) {
            isPushToTalkMode = pushToTalk
            _state.update { it.copy(isPushToTalk = pushToTalk) }
            return
        }

        isPushToTalkMode = pushToTalk
        finalizeCaptureRequested = false
        cancelCaptureRequested = false

        _state.value = VoiceSpeechState(
            isListening = true,
            isPushToTalk = pushToTalk,
            isProcessing = false,
            rmsLevel = 0f,
            transcript = "",
            isFinal = false,
            candidates = emptyList(),
            error = null,
            activeEngineLabel = if (pushToTalk) {
                "Whisper Base EN • Holding to talk"
            } else {
                "Whisper Base EN • Listening"
            }
        )

        captureJob = scope.launch(Dispatchers.IO) {
            runWhisperCaptureAndTranscribe(paths)
        }
    }

    override fun stopListening() {
        cancelCaptureRequested = true
        isPushToTalkMode = false
        captureJob?.cancel()
        captureJob = null
        _state.update {
            it.copy(
                isListening = false,
                isPushToTalk = false,
                isProcessing = false,
                rmsLevel = 0f,
                activeEngineLabel = ENGINE_IDLE_LABEL
            )
        }
    }

    override fun setPushToTalk(active: Boolean) {
        val wasPtt = isPushToTalkMode
        isPushToTalkMode = active
        _state.update { it.copy(isPushToTalk = active) }
        if (wasPtt && !active && captureJob?.isActive == true) {
            finalizeCaptureRequested = true
        }
    }

    override fun finalizeCurrentTranscript() {
        isPushToTalkMode = false
        _state.update { it.copy(isPushToTalk = false) }
        if (captureJob?.isActive == true) {
            finalizeCaptureRequested = true
        }
    }

    override fun setManualTranscript(text: String) {
        cancelCaptureRequested = true
        captureJob?.cancel()
        captureJob = null
        val trimmed = text.trim()
        _state.value = VoiceSpeechState(
            isListening = false,
            isPushToTalk = false,
            rmsLevel = 0f,
            transcript = trimmed,
            isFinal = trimmed.isNotBlank(),
            candidates = if (trimmed.isNotBlank()) listOf(SpeechCandidate(trimmed, 1.0f)) else emptyList(),
            error = null,
            activeEngineLabel = "Manual Edit"
        )
    }

    override fun setLanguageOverride(languageTag: String?) {
        // Whisper base.en is dedicated English offline ASR.
    }

    override fun reset() {
        cancelCaptureRequested = true
        isPushToTalkMode = false
        captureJob?.cancel()
        captureJob = null
        _state.value = VoiceSpeechState(activeEngineLabel = ENGINE_IDLE_LABEL)
    }

    override fun destroy() {
        isDestroyed = true
        cancelCaptureRequested = true
        captureJob?.cancel()
        captureJob = null
        val ctx = whisperContext
        whisperContext = null
        ctx?.releaseBlocking()
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private suspend fun runWhisperCaptureAndTranscribe(paths: VoiceModelPaths) {
        var recorder: AudioRecord? = null
        try {
            if (isDestroyed) return
            val contextRef = whisperContext ?: WhisperContext.open(paths.whisperModelPath).also { opened ->
                if (isDestroyed || !scope.isActive) {
                    opened.releaseBlocking()
                    return
                }
                whisperContext = opened
            }

            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(CHUNK_SAMPLES * 4)

            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("Microphone AudioRecord failed to initialize")
            }

            val pcmShort = ShortArray(CHUNK_SAMPLES)
            val audioSamples = FloatArray(MAX_RECORD_SAMPLES)
            var totalSamples = 0
            var detectedSpeech = false
            var lastSpeechAtMs = System.currentTimeMillis()
            val captureStartedAtMs = lastSpeechAtMs
            var lastUiTickSec = -1

            recorder.startRecording()

            while (scope.isActive && !cancelCaptureRequested && !finalizeCaptureRequested) {
                val read = recorder.read(pcmShort, 0, pcmShort.size)
                if (read < 0) {
                    throw IllegalStateException("Microphone read failed ($read)")
                }
                if (read == 0) continue

                val remaining = MAX_RECORD_SAMPLES - totalSamples
                val copyCount = minOf(read, remaining)
                var sumSq = 0.0
                for (i in 0 until copyCount) {
                    val norm = pcmShort[i] / 32768.0f
                    audioSamples[totalSamples + i] = norm
                    sumSq += norm * norm
                }
                totalSamples += copyCount

                val rms = if (copyCount > 0) sqrt(sumSq / copyCount).toFloat() else 0f
                val normalizedRms = (rms * 5.0f).coerceIn(0f, 1f)
                val now = System.currentTimeMillis()

                if (rms >= SPEECH_RMS_THRESHOLD) {
                    detectedSpeech = true
                    lastSpeechAtMs = now
                }

                val elapsedSec = ((now - captureStartedAtMs) / 1000L).toInt()
                if (elapsedSec != lastUiTickSec) {
                    lastUiTickSec = elapsedSec
                    val modeTag = if (isPushToTalkMode) "Holding" else "Listening"
                    _state.update {
                        it.copy(
                            rmsLevel = normalizedRms,
                            activeEngineLabel = "Whisper Base EN • $modeTag (${elapsedSec}s)"
                        )
                    }
                } else {
                    _state.update { it.copy(rmsLevel = normalizedRms) }
                }

                if (totalSamples >= MAX_RECORD_SAMPLES) {
                    break
                }

                // In Tap mode, wait briefly after detected speech ends; in PTT hold indefinitely.
                if (!isPushToTalkMode && detectedSpeech && (now - lastSpeechAtMs >= TAP_TRAILING_SILENCE_MS)) {
                    break
                }
            }

            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            recorder = null

            if (cancelCaptureRequested || !scope.isActive) {
                return
            }

            if (totalSamples < MIN_TRANSCRIBE_SAMPLES) {
                _state.update {
                    it.copy(
                        isListening = false,
                        isPushToTalk = false,
                        rmsLevel = 0f,
                        transcript = "",
                        isFinal = false,
                        error = "Hold or speak a bit longer so Whisper can hear you.",
                        activeEngineLabel = ENGINE_IDLE_LABEL
                    )
                }
                return
            }

            _state.update {
                it.copy(
                    isListening = false,
                    isPushToTalk = false,
                    isProcessing = true,
                    rmsLevel = 0f,
                    transcript = "",
                    isFinal = false,
                    error = null,
                    activeEngineLabel = ENGINE_IDLE_LABEL
                )
            }

            val slice = audioSamples.copyOf(totalSamples)
            val resultText = contextRef.transcribe(slice)

            if (cancelCaptureRequested || !scope.isActive) {
                return
            }

            if (resultText.isBlank()) {
                _state.update {
                    it.copy(
                        isListening = false,
                        isPushToTalk = false,
                        isProcessing = false,
                        rmsLevel = 0f,
                        transcript = "",
                        isFinal = false,
                        error = "Didn't catch clear speech. Tap the mic to try again.",
                        activeEngineLabel = ENGINE_IDLE_LABEL
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        isListening = false,
                        isPushToTalk = false,
                        isProcessing = false,
                        rmsLevel = 0f,
                        transcript = resultText,
                        isFinal = true,
                        candidates = listOf(SpeechCandidate(resultText, 0.95f)),
                        error = null,
                        activeEngineLabel = ENGINE_IDLE_LABEL
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Whisper capture/transcription failure", e)
            _state.update {
                it.copy(
                    isListening = false,
                    isPushToTalk = false,
                    isProcessing = false,
                    rmsLevel = 0f,
                    error = "Whisper ASR error: ${e.message ?: "unknown failure"}",
                    activeEngineLabel = ENGINE_IDLE_LABEL
                )
            }
        } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    private fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
}
