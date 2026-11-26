package com.drnitz.youcan.core.ai

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class VoiceSpeechState(
    val isListening: Boolean = false,
    val isPushToTalk: Boolean = false,
    val isProcessing: Boolean = false,
    val rmsLevel: Float = 0f,
    val transcript: String = "",
    val candidates: List<SpeechCandidate> = emptyList(),
    val error: String? = null,
    val isFinal: Boolean = false,
    val activeLanguageTag: String = "en-US",
    val activeEngineLabel: String = "System"
)

class VoiceSpeechManager(private val context: Context) : VoiceEngine {

    companion object {
        private const val TAG = "YoucanVoice"
        private const val POST_END_RESULTS_WATCHDOG_MS = 2200L
        private const val MAX_ASR_RESULTS = 5
    }

    private enum class RecognizerTier {
        ON_DEVICE,
        STANDARD_DEFAULT,
        ALTERNATE_SERVICE,
        STANDARD_EN_US
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var finalizeRunnable: Runnable? = null

    private var isHoldingPushToTalk = false
    private var accumulatedPrefix = ""
    private var hasReceivedSpeech = false
    private var currentTierIndex = 0
    private var activeTiers: List<RecognizerTier> = emptyList()
    private var preferredLanguageOverride: String? = null
    private var sessionGeneration = 0

    private val _state = MutableStateFlow(VoiceSpeechState())
    override val state: StateFlow<VoiceSpeechState> = _state.asStateFlow()

    override fun isAvailable(): Boolean {
        val onDevice = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        return onDevice ||
            SpeechRecognizer.isRecognitionAvailable(context) ||
            findAlternateRecognitionService() != null
    }

    override fun setLanguageOverride(languageTag: String?) {
        preferredLanguageOverride = languageTag?.takeIf { it.isNotBlank() }
    }

    override fun startListening(pushToTalk: Boolean) {
        isHoldingPushToTalk = pushToTalk
        accumulatedPrefix = ""
        hasReceivedSpeech = false
        currentTierIndex = 0
        activeTiers = buildTierLadder()

        val initialLang = resolveLanguageTag(forceUsEnglish = false)
        _state.update {
            it.copy(
                isPushToTalk = pushToTalk,
                transcript = "",
                candidates = emptyList(),
                error = null,
                isFinal = false,
                activeLanguageTag = initialLang
            )
        }
        startCurrentTier()
    }

    override fun setPushToTalk(active: Boolean) {
        if (isHoldingPushToTalk == active) return
        isHoldingPushToTalk = active
        _state.update { it.copy(isPushToTalk = active) }
        if (!active) {
            finalizeCurrentTranscript()
        }
    }

    private fun buildTierLadder(): List<RecognizerTier> {
        val tiers = mutableListOf<RecognizerTier>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            tiers.add(RecognizerTier.ON_DEVICE)
        }
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            tiers.add(RecognizerTier.STANDARD_DEFAULT)
        }
        if (findAlternateRecognitionService() != null) {
            tiers.add(RecognizerTier.ALTERNATE_SERVICE)
        }
        if (!resolveLanguageTag(forceUsEnglish = false).equals("en-US", ignoreCase = true)) {
            tiers.add(RecognizerTier.STANDARD_EN_US)
        }
        if (tiers.isEmpty()) {
            tiers.add(RecognizerTier.STANDARD_DEFAULT)
        }
        return tiers
    }

    private fun resolveLanguageTag(forceUsEnglish: Boolean): String {
        if (forceUsEnglish) return "en-US"
        preferredLanguageOverride?.let { return it }
        val defaultLocale = Locale.getDefault()
        return defaultLocale.toLanguageTag()
            .takeIf { it.isNotBlank() && it != "und" }
            ?: "en-US"
    }

    private fun findAlternateRecognitionService(): ComponentName? {
        return try {
            val queryIntent = Intent(RecognitionService.SERVICE_INTERFACE)
            val resolved = context.packageManager.queryIntentServices(queryIntent, 0)
            // Prefer Google TTS / Speech Recognition & Synthesis over third-party assistant services
            val googleTts = resolved.firstOrNull {
                it.serviceInfo?.packageName == "com.google.android.tts"
            }
            val googleApp = resolved.firstOrNull {
                it.serviceInfo?.packageName == "com.google.android.googlequicksearchbox"
            }
            val chosen = googleTts ?: googleApp
            chosen?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query alternate RecognitionService", e)
            null
        }
    }

    private fun startCurrentTier() {
        mainHandler.post {
            cancelResultsWatchdog()
            destroyRecognizer()

            if (!isAvailable()) {
                Log.w(TAG, "No SpeechRecognizer available on device")
                _state.update {
                    it.copy(
                        isListening = false,
                        error = "Voice recognition service is not available on this device"
                    )
                }
                return@post
            }

            val tier = activeTiers.getOrElse(currentTierIndex) { RecognizerTier.STANDARD_DEFAULT }
            val generation = ++sessionGeneration
            val forceUs = tier == RecognizerTier.STANDARD_EN_US
            val requestedLang = resolveLanguageTag(forceUsEnglish = forceUs)

            if (tier == RecognizerTier.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                startOnDeviceWithSupportCheck(requestedLang, generation)
            } else {
                launchRecognizerForTier(tier, requestedLang, generation)
            }
        }
    }

    private fun startOnDeviceWithSupportCheck(requestedLang: String, generation: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            launchRecognizerForTier(RecognizerTier.ON_DEVICE, requestedLang, generation)
            return
        }

        try {
            val checker = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            val checkIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, requestedLang)
            }
            checker.checkRecognitionSupport(
                checkIntent,
                context.mainExecutor,
                object : RecognitionSupportCallback {
                    override fun onSupportResult(support: RecognitionSupport) {
                        try {
                            checker.destroy()
                        } catch (_: Exception) {}
                        if (generation != sessionGeneration) return

                        val installed = support.installedOnDeviceLanguages
                        val supported = support.supportedOnDeviceLanguages
                        val resolvedLang = when {
                            installed.any { it.equals(requestedLang, ignoreCase = true) } -> requestedLang
                            requestedLang.startsWith("en", ignoreCase = true) &&
                                installed.any { it.equals("en-US", ignoreCase = true) } -> "en-US"
                            installed.isNotEmpty() && requestedLang.startsWith("en", ignoreCase = true) ->
                                installed.firstOrNull { it.startsWith("en", ignoreCase = true) } ?: requestedLang
                            supported.any { it.equals(requestedLang, ignoreCase = true) } -> {
                                // Language supported on-device but pack not installed -> fall back to standard/network service
                                Log.w(TAG, "On-device pack for $requestedLang not installed (installed=$installed). Advancing tier.")
                                advanceToNextTierOrError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                                return
                            }
                            else -> {
                                Log.w(TAG, "On-device recognition does not support $requestedLang (installed=$installed). Advancing tier.")
                                advanceToNextTierOrError(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED)
                                return
                            }
                        }

                        launchRecognizerForTier(RecognizerTier.ON_DEVICE, resolvedLang, generation)
                    }

                    override fun onError(error: Int) {
                        try {
                            checker.destroy()
                        } catch (_: Exception) {}
                        if (generation != sessionGeneration) return
                        Log.w(TAG, "checkRecognitionSupport error $error; falling back to next tier")
                        advanceToNextTierOrError(error)
                    }
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "checkRecognitionSupport threw exception, launching directly", e)
            launchRecognizerForTier(RecognizerTier.ON_DEVICE, requestedLang, generation)
        }
    }

    private fun launchRecognizerForTier(
        tier: RecognizerTier,
        languageTag: String,
        generation: Int
    ) {
        if (generation != sessionGeneration) return
        try {
            val created = when (tier) {
                RecognizerTier.ON_DEVICE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                    } else {
                        SpeechRecognizer.createSpeechRecognizer(context)
                    }
                }
                RecognizerTier.ALTERNATE_SERVICE -> {
                    val component = findAlternateRecognitionService()
                    if (component != null) {
                        SpeechRecognizer.createSpeechRecognizer(context, component)
                    } else {
                        SpeechRecognizer.createSpeechRecognizer(context)
                    }
                }
                RecognizerTier.STANDARD_DEFAULT,
                RecognizerTier.STANDARD_EN_US -> SpeechRecognizer.createSpeechRecognizer(context)
            }

            recognizer = created.apply {
                setRecognitionListener(createListener(tier, languageTag, generation))
            }

            val preferOffline = tier == RecognizerTier.ON_DEVICE
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_ASR_RESULTS)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                if (preferOffline) {
                    putExtra("android.speech.extra.PREFER_OFFLINE", true)
                } else {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
                }
            }

            val engineLabel = when (tier) {
                RecognizerTier.ON_DEVICE -> "On-Device ($languageTag)"
                RecognizerTier.STANDARD_DEFAULT -> "System ($languageTag)"
                RecognizerTier.ALTERNATE_SERVICE -> "Google Speech ($languageTag)"
                RecognizerTier.STANDARD_EN_US -> "System (en-US)"
            }

            _state.update {
                it.copy(
                    isListening = true,
                    rmsLevel = 0f,
                    error = null,
                    isFinal = false,
                    activeLanguageTag = languageTag,
                    activeEngineLabel = engineLabel
                )
            }

            Log.d(TAG, "Starting tier=$tier, lang=$languageTag, ptt=$isHoldingPushToTalk")
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Exception starting tier=$tier", e)
            advanceToNextTierOrError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    private fun advanceToNextTierOrError(errorCode: Int): Boolean {
        if (currentTierIndex + 1 < activeTiers.size) {
            currentTierIndex += 1
            Log.w(TAG, "Error $errorCode -> advancing to tier ${activeTiers[currentTierIndex]}")
            startCurrentTier()
            return true
        }
        return false
    }

    override fun stopListening() {
        mainHandler.post {
            cancelResultsWatchdog()
            sessionGeneration++
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {}
            _state.update { current ->
                val clean = current.transcript.trim()
                current.copy(
                    isListening = false,
                    transcript = clean,
                    candidates = current.candidates.ifEmpty {
                        if (clean.isNotBlank()) listOf(SpeechCandidate(clean)) else emptyList()
                    },
                    isFinal = clean.isNotBlank()
                )
            }
        }
    }

    override fun finalizeCurrentTranscript() {
        mainHandler.post {
            cancelResultsWatchdog()
            isHoldingPushToTalk = false
            sessionGeneration++
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {}
            _state.update { current ->
                val finalTranscript = current.transcript.trim()
                current.copy(
                    isListening = false,
                    isPushToTalk = false,
                    transcript = finalTranscript,
                    candidates = current.candidates.ifEmpty {
                        if (finalTranscript.isNotBlank()) listOf(SpeechCandidate(finalTranscript)) else emptyList()
                    },
                    isFinal = finalTranscript.isNotBlank()
                )
            }
        }
    }

    override fun setManualTranscript(text: String) {
        mainHandler.post {
            cancelResultsWatchdog()
            sessionGeneration++
            val clean = text.trim()
            _state.update {
                it.copy(
                    isListening = false,
                    isPushToTalk = false,
                    transcript = clean,
                    candidates = if (clean.isNotBlank()) listOf(SpeechCandidate(clean, 1.0f)) else emptyList(),
                    error = null,
                    isFinal = clean.isNotBlank()
                )
            }
        }
    }

    override fun reset() {
        mainHandler.post {
            cancelResultsWatchdog()
            sessionGeneration++
            destroyRecognizer()
            isHoldingPushToTalk = false
            accumulatedPrefix = ""
            hasReceivedSpeech = false
            _state.value = VoiceSpeechState()
        }
    }

    override fun destroy() {
        mainHandler.post {
            cancelResultsWatchdog()
            sessionGeneration++
            destroyRecognizer()
        }
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
    }

    /**
     * Safety watchdog after [onEndOfSpeech]: waits for [onResults] instead of destroying the
     * recognizer prematurely, and only finalizes if [onResults] never arrives.
     */
    private fun schedulePostEndWatchdog() {
        cancelResultsWatchdog()
        finalizeRunnable = Runnable {
            val current = _state.value
            if (!isHoldingPushToTalk && !current.isFinal && current.transcript.isNotBlank()) {
                if (!NaturalLanguageActionParser.isPhraseComplete(current.transcript)) {
                    accumulatedPrefix = current.transcript
                    hasReceivedSpeech = false
                    startCurrentTier()
                    return@Runnable
                }
                Log.d(TAG, "Watchdog finalizing transcript: \"${current.transcript}\"")
                _state.update {
                    it.copy(
                        isListening = false,
                        candidates = it.candidates.ifEmpty { listOf(SpeechCandidate(it.transcript.trim())) },
                        isFinal = true,
                        error = null
                    )
                }
            }
        }
        mainHandler.postDelayed(finalizeRunnable!!, POST_END_RESULTS_WATCHDOG_MS)
    }

    private fun cancelResultsWatchdog() {
        finalizeRunnable?.let { mainHandler.removeCallbacks(it) }
        finalizeRunnable = null
    }

    private fun mergePrefixAndSegment(prefix: String, segment: String): String {
        val cleanPrefix = prefix.trim()
        val cleanSegment = segment.trim()
        if (cleanPrefix.isEmpty()) return cleanSegment
        if (cleanSegment.isEmpty()) return cleanPrefix

        val prefixWords = cleanPrefix.split(Regex("""\s+"""))
        val segmentWords = cleanSegment.split(Regex("""\s+"""))
        val maxOverlap = minOf(prefixWords.size, segmentWords.size, 4)

        for (overlap in maxOverlap downTo 1) {
            val suffixSlice = prefixWords.takeLast(overlap).joinToString(" ").lowercase(Locale.ROOT)
            val prefixSlice = segmentWords.take(overlap).joinToString(" ").lowercase(Locale.ROOT)
            if (suffixSlice == prefixSlice) {
                val remainder = segmentWords.drop(overlap).joinToString(" ")
                return if (remainder.isBlank()) cleanPrefix else "$cleanPrefix $remainder"
            }
        }
        return "$cleanPrefix $cleanSegment"
    }

    private fun buildCandidates(matches: List<String>, scores: FloatArray?): List<SpeechCandidate> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<SpeechCandidate>()
        matches.forEachIndexed { idx, rawSegment ->
            val merged = mergePrefixAndSegment(accumulatedPrefix, rawSegment).trim()
            val key = merged.lowercase(Locale.ROOT)
            if (merged.isNotBlank() && seen.add(key)) {
                val conf = scores?.getOrNull(idx)?.takeIf { it >= 0f }
                result.add(SpeechCandidate(text = merged, confidence = conf))
            }
        }
        if (result.isEmpty()) {
            val fallback = accumulatedPrefix.ifBlank { _state.value.transcript }.trim()
            if (fallback.isNotBlank()) {
                result.add(SpeechCandidate(text = fallback, confidence = null))
            }
        }
        return result
    }

    private fun createListener(
        tier: RecognizerTier,
        languageTag: String,
        generation: Int
    ) = object : RecognitionListener {

        override fun onReadyForSpeech(params: Bundle?) {
            if (generation != sessionGeneration) return
            Log.d(TAG, "onReadyForSpeech ($tier, $languageTag)")
            _state.update { it.copy(isListening = true, error = null) }
        }

        override fun onBeginningOfSpeech() {
            if (generation != sessionGeneration) return
            hasReceivedSpeech = true
            cancelResultsWatchdog()
            _state.update { it.copy(isListening = true) }
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (generation != sessionGeneration) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.update { it.copy(rmsLevel = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            if (generation != sessionGeneration) return
            Log.d(TAG, "onEndOfSpeech ($tier) - waiting for onResults, ptt=$isHoldingPushToTalk")
            if (isHoldingPushToTalk) {
                accumulatedPrefix = _state.value.transcript
                hasReceivedSpeech = false
                startCurrentTier()
            } else {
                // Keep waiting for onResults() rather than destroying the recognizer prematurely
                schedulePostEndWatchdog()
            }
        }

        override fun onError(errorCode: Int) {
            if (generation != sessionGeneration) return
            cancelResultsWatchdog()

            val recoverableServiceError = errorCode == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                errorCode == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                errorCode == SpeechRecognizer.ERROR_CLIENT ||
                errorCode == SpeechRecognizer.ERROR_NETWORK ||
                errorCode == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                errorCode == SpeechRecognizer.ERROR_SERVER ||
                errorCode == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                errorCode == 11 /* ERROR_SERVER_DISCONNECTED */ ||
                errorCode == 15 /* ERROR_CANNOT_CHECK_SUPPORT */

            if (!hasReceivedSpeech && recoverableServiceError && advanceToNextTierOrError(errorCode)) {
                return
            }

            if (isHoldingPushToTalk &&
                (errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || errorCode == SpeechRecognizer.ERROR_NO_MATCH)
            ) {
                accumulatedPrefix = _state.value.transcript
                hasReceivedSpeech = false
                startCurrentTier()
                return
            }

            val friendlyMessage = when (errorCode) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue. Please check microphone."
                SpeechRecognizer.ERROR_CLIENT -> "Speech recognizer unavailable. Tap Retry or Type below."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Voice service is offline. Try switching language to en-US or type below."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap mic to speak or hold to talk."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Tap mic to retry."
                SpeechRecognizer.ERROR_SERVER, 11 -> "Speech service unavailable. Tap Retry or Type below."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap mic to speak or hold to talk."
                12, 13 -> "Speech pack for $languageTag unavailable. Try en-US or type below."
                else -> "Speech paused (code $errorCode). Tap mic to speak or type below."
            }

            Log.w(TAG, "onError: code=$errorCode ($tier, $languageTag) - $friendlyMessage")

            val currentTranscript = _state.value.transcript.trim()
            _state.update { current ->
                current.copy(
                    isListening = false,
                    error = if (currentTranscript.isNotBlank()) null else friendlyMessage,
                    candidates = current.candidates.ifEmpty {
                        if (currentTranscript.isNotBlank()) listOf(SpeechCandidate(currentTranscript)) else emptyList()
                    },
                    isFinal = !isHoldingPushToTalk && currentTranscript.isNotBlank()
                )
            }
        }

        override fun onResults(results: Bundle?) {
            if (generation != sessionGeneration) return
            cancelResultsWatchdog()
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
            val candidates = buildCandidates(matches, scores)
            val fullText = candidates.firstOrNull()?.text.orEmpty()
            Log.d(TAG, "onResults ($tier): top=\"$fullText\", candidates=${candidates.size}")

            if (isHoldingPushToTalk) {
                accumulatedPrefix = fullText
                hasReceivedSpeech = false
                _state.update {
                    it.copy(
                        transcript = fullText,
                        candidates = candidates,
                        isListening = true,
                        error = null
                    )
                }
                startCurrentTier()
            } else {
                if (fullText.isNotBlank() && !NaturalLanguageActionParser.isPhraseComplete(fullText)) {
                    accumulatedPrefix = fullText
                    hasReceivedSpeech = false
                    _state.update {
                        it.copy(
                            transcript = fullText,
                            candidates = candidates,
                            isListening = true,
                            error = null
                        )
                    }
                    startCurrentTier()
                } else {
                    _state.update {
                        it.copy(
                            isListening = false,
                            transcript = fullText,
                            candidates = candidates,
                            error = null,
                            isFinal = fullText.isNotBlank()
                        )
                    }
                }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (generation != sessionGeneration) return
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull().orEmpty()
            if (partial.isNotBlank()) {
                hasReceivedSpeech = true
                val fullText = mergePrefixAndSegment(accumulatedPrefix, partial)
                Log.d(TAG, "onPartialResults: \"$fullText\"")
                _state.update {
                    it.copy(
                        transcript = fullText,
                        isListening = true,
                        error = null
                    )
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
