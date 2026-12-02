package com.drnitz.youcan.core.ai

import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Low-level JNI bridge to the vendored whisper.cpp C++ engine (`libwhisper.so`).
 */
object WhisperLib {
    init {
        System.loadLibrary("whisper")
    }

    external fun initContext(modelPath: String): Long

    external fun freeContext(contextPtr: Long)

    external fun fullTranscribe(contextPtr: Long, numThreads: Int, audioData: FloatArray): String?
}

/**
 * Thread-confined Kotlin wrapper around a native `whisper_context`.
 * Whisper C++ contexts are not thread-safe for concurrent decode calls, so all access runs on a
 * single dedicated native worker dispatcher.
 */
class WhisperContext private constructor(private var ptr: Long) {
    private val released = java.util.concurrent.atomic.AtomicBoolean(false)
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "whisper-native").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    suspend fun transcribe(audioData: FloatArray): String = withContext(dispatcher) {
        check(!released.get() && ptr != 0L) { "WhisperContext has been released" }
        val threads = preferredThreadCount()
        val raw = WhisperLib.fullTranscribe(ptr, threads, audioData)
            ?: throw IllegalStateException("Whisper failed to transcribe audio")
        sanitizeWhisperTranscript(raw)
    }

    suspend fun release() {
        if (!released.compareAndSet(false, true)) return
        try {
            withContext(dispatcher) {
                if (ptr != 0L) {
                    WhisperLib.freeContext(ptr)
                    ptr = 0L
                }
            }
        } finally {
            executor.shutdown()
        }
    }

    fun releaseBlocking() {
        if (!released.compareAndSet(false, true)) return
        // Enqueue native free onto the single-thread executor before shutdown so it
        // never runs concurrently with an in-flight fullTranscribe call or blocks Main.
        try {
            executor.execute {
                if (ptr != 0L) {
                    WhisperLib.freeContext(ptr)
                    ptr = 0L
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            // Executor already shutting down
        } finally {
            executor.shutdown()
        }
    }

    companion object {
        fun open(modelPath: String): WhisperContext {
            val ptr = WhisperLib.initContext(modelPath)
            if (ptr == 0L) {
                throw IllegalStateException("Could not load Whisper model at $modelPath")
            }
            return WhisperContext(ptr)
        }

        private fun preferredThreadCount(): Int {
            val cores = Runtime.getRuntime().availableProcessors()
            return (cores / 2).coerceIn(2, 4)
        }

        private val NOISE_TAG_REGEX = Regex("\\[[A-Z0-9_ -]+\\]|\\([a-z0-9_ -]+\\)")

        internal fun sanitizeWhisperTranscript(raw: String): String {
            return raw
                .replace(NOISE_TAG_REGEX, " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}
