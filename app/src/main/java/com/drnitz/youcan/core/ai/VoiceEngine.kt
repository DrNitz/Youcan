package com.drnitz.youcan.core.ai

import kotlinx.coroutines.flow.StateFlow

/**
 * Unified interface for speech-to-text backends so Youcan can seamlessly switch between
 * the built-in Android SpeechRecognizer and the optional offline Sherpa-ONNX neural ASR engine.
 */
interface VoiceEngine {
    val state: StateFlow<VoiceSpeechState>
    fun isAvailable(): Boolean
    fun startListening(pushToTalk: Boolean = false)
    fun stopListening()
    fun setPushToTalk(active: Boolean)
    fun finalizeCurrentTranscript()
    fun setManualTranscript(text: String)
    fun setLanguageOverride(languageTag: String?)
    fun setContext(voiceContext: VoiceContext) {}
    fun reset()
    fun destroy()
}
