package com.drnitz.youcan.core.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.drnitz.youcan.data.preferences.AppPreferences
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class VoiceModelDownloadState {
    data object NotDownloaded : VoiceModelDownloadState()
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val currentFileName: String
    ) : VoiceModelDownloadState()
    data object Verifying : VoiceModelDownloadState()
    data class Ready(val totalSizeBytes: Long) : VoiceModelDownloadState()
    data class Error(val message: String) : VoiceModelDownloadState()
}

data class VoiceModelPaths(
    val modelDir: File,
    val whisperModelPath: String
)

/**
 * Manages background download, verification, and deletion of the optional offline Whisper Base EN
 * quantized model (`ggml-base.en-q5_1.bin`, ~57 MB) into app-private storage.
 */
class VoiceModelManager(
    private val context: Context,
    private val preferences: AppPreferences? = null
) {
    companion object {
        private const val TAG = "YoucanVoiceModel"
        private const val MODEL_DIR_NAME = "voice_models/whisper_base_en"
        private const val LEGACY_SHERPA_DIR_NAME = "voice_models/zipformer_en"
        const val MODEL_FILE_NAME = "ggml-base.en-q5_1.bin"
        const val MODEL_URL =
            "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.en-q5_1.bin"
        const val MODEL_EXPECTED_BYTES = 59_721_011L
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val modelDir: File
        get() = File(context.filesDir, MODEL_DIR_NAME)

    private val modelFile: File
        get() = File(modelDir, MODEL_FILE_NAME)

    private val _downloadState =
        MutableStateFlow<VoiceModelDownloadState>(VoiceModelDownloadState.NotDownloaded)
    val downloadState: StateFlow<VoiceModelDownloadState> = _downloadState.asStateFlow()

    init {
        scope.launch {
            cleanupLegacySherpaFiles()
            _downloadState.value = computeInitialState()
        }
    }

    private fun cleanupLegacySherpaFiles() {
        runCatching {
            val legacyDir = File(context.filesDir, LEGACY_SHERPA_DIR_NAME)
            if (legacyDir.exists()) {
                legacyDir.deleteRecursively()
                Log.i(TAG, "Cleaned up legacy Sherpa-ONNX model directory")
            }
        }
    }

    private fun computeInitialState(): VoiceModelDownloadState {
        return if (isModelReady()) {
            VoiceModelDownloadState.Ready(currentDiskSizeBytes())
        } else {
            VoiceModelDownloadState.NotDownloaded
        }
    }

    fun isModelReady(): Boolean {
        val file = modelFile
        return file.exists() && file.length() >= (MODEL_EXPECTED_BYTES * 0.90).toLong()
    }

    fun modelPaths(): VoiceModelPaths? {
        if (!isModelReady()) return null
        return VoiceModelPaths(
            modelDir = modelDir,
            whisperModelPath = modelFile.absolutePath
        )
    }

    fun currentDiskSizeBytes(): Long {
        val file = modelFile
        return if (file.exists()) file.length() else 0L
    }

    fun startDownload(enableOnReady: Boolean = false, onReady: (() -> Unit)? = null) {
        if (downloadJob?.isActive == true) return
        if (isModelReady()) {
            _downloadState.value = VoiceModelDownloadState.Ready(currentDiskSizeBytes())
            if (enableOnReady) {
                scope.launch { preferences?.setNeuralAsrEnabled(true) }
            }
            onReady?.let { callback ->
                scope.launch(Dispatchers.Main) { callback() }
            }
            return
        }

        downloadJob = scope.launch {
            try {
                if (!hasInternetConnection()) {
                    _downloadState.value = VoiceModelDownloadState.Error(
                        "Voice assistant needs a one-time internet connection to download the Whisper model."
                    )
                    return@launch
                }
                cleanupLegacySherpaFiles()
                if (!modelDir.exists()) {
                    modelDir.mkdirs()
                }
                val tmpFile = File(modelDir, "$MODEL_FILE_NAME.tmp")
                if (tmpFile.exists()) tmpFile.delete()

                _downloadState.value = VoiceModelDownloadState.Downloading(
                    progress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = MODEL_EXPECTED_BYTES,
                    currentFileName = MODEL_FILE_NAME
                )

                downloadSingleFile(
                    url = MODEL_URL,
                    destination = tmpFile
                ) { downloadedForFile, totalForFile ->
                    if (!isActive) throw CancellationException("Download cancelled")
                    val total = if (totalForFile > 0L) totalForFile else MODEL_EXPECTED_BYTES
                    _downloadState.value = VoiceModelDownloadState.Downloading(
                        progress = (downloadedForFile.toFloat() / total.toFloat()).coerceIn(0f, 0.99f),
                        downloadedBytes = downloadedForFile,
                        totalBytes = total,
                        currentFileName = MODEL_FILE_NAME
                    )
                }

                if (!isActive) throw CancellationException("Download cancelled")
                _downloadState.value = VoiceModelDownloadState.Verifying

                if (!tmpFile.exists() || tmpFile.length() < (MODEL_EXPECTED_BYTES * 0.90).toLong()) {
                    tmpFile.delete()
                    throw IllegalStateException("Downloaded Whisper model looks incomplete")
                }

                val target = modelFile
                if (target.exists()) target.delete()
                if (!tmpFile.renameTo(target)) {
                    tmpFile.copyTo(target, overwrite = true)
                    tmpFile.delete()
                }

                val finalSize = currentDiskSizeBytes()
                if (enableOnReady) {
                    preferences?.setNeuralAsrEnabled(true)
                }
                _downloadState.value = VoiceModelDownloadState.Ready(finalSize)
                onReady?.let { callback ->
                    withContext(Dispatchers.Main) { callback() }
                }
            } catch (ce: CancellationException) {
                Log.i(TAG, "Whisper model download cancelled")
                _downloadState.value = if (isModelReady()) {
                    VoiceModelDownloadState.Ready(currentDiskSizeBytes())
                } else {
                    VoiceModelDownloadState.NotDownloaded
                }
                throw ce
            } catch (e: IOException) {
                Log.e(TAG, "Whisper model download network failure", e)
                _downloadState.value = VoiceModelDownloadState.Error(
                    "Voice assistant needs a one-time internet connection to download the Whisper model."
                )
            } catch (e: Exception) {
                Log.e(TAG, "Whisper model download failed", e)
                _downloadState.value = VoiceModelDownloadState.Error(
                    if (!hasInternetConnection()) {
                        "Voice assistant needs a one-time internet connection to download the Whisper model."
                    } else {
                        e.message?.takeIf { it.isNotBlank() }
                            ?: "Unable to initialize voice assistant right now."
                    }
                )
            }
        }
    }

    fun hasInternetConnection(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        scope.launch {
            runCatching {
                File(modelDir, "$MODEL_FILE_NAME.tmp").delete()
            }
            _downloadState.value = if (isModelReady()) {
                VoiceModelDownloadState.Ready(currentDiskSizeBytes())
            } else {
                VoiceModelDownloadState.NotDownloaded
            }
        }
    }

    fun deleteModel() {
        downloadJob?.cancel()
        downloadJob = null
        scope.launch {
            runCatching {
                modelDir.deleteRecursively()
                cleanupLegacySherpaFiles()
                preferences?.setNeuralAsrEnabled(false)
            }
            _downloadState.value = VoiceModelDownloadState.NotDownloaded
        }
    }

    private fun downloadSingleFile(
        url: String,
        destination: File,
        onBytes: (downloadedForFile: Long, totalForFile: Long) -> Unit
    ) {
        var currentUrl = url
        var redirects = 0
        var connection: HttpURLConnection? = null
        try {
            while (true) {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "Youcan-Android/1.0")
                    connect()
                }
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect ($code) without Location header")
                    connection.disconnect()
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    if (redirects > 8) throw IllegalStateException("Too many redirects")
                } else if (code in 200..299) {
                    break
                } else {
                    connection.disconnect()
                    throw IllegalStateException("Server returned HTTP $code")
                }
            }

            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    var downloaded = 0L
                    var lastEmit = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L) {
                            onBytes(downloaded, total)
                            lastEmit = now
                        }
                    }
                    onBytes(downloaded, total)
                    output.fd.sync()
                }
            }
        } finally {
            connection?.disconnect()
        }
    }
}
