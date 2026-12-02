package com.drnitz.youcan.core.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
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
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed class MascotModelsDownloadState {
    data object NotDownloaded : MascotModelsDownloadState()
    data class Downloading(
        val progress: Float,
        val currentModelName: String,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : MascotModelsDownloadState()
    data object Ready : MascotModelsDownloadState()
    data class Error(val message: String) : MascotModelsDownloadState()
}

/**
 * Manages one-time downloads and caching of free, open-source ONNX models for
 * on-device background removal (`u2netp.onnx`, ~4.4 MB) and cartoonization
 * (`cartoonizer.onnx`, ~5.6 MB; optional `face_paint_512_v2_0.onnx`, ~8.2 MB).
 */
class MascotModelManager(private val context: Context) {

    companion object {
        private const val TAG = "YoucanMascotModels"
        private const val DIR_NAME = "mascot_models"

        const val SEGMENTATION_FILE = "u2netp.onnx"
        const val SEGMENTATION_URL =
            "https://huggingface.co/edgetools/u2netp/resolve/main/u2netp.onnx"
        const val SEGMENTATION_BYTES = 4_574_861L

        const val CARTOONIZER_FILE = "cartoonizer.onnx"
        const val CARTOONIZER_URL =
            "https://huggingface.co/spaces/sayakpaul/cartoonizer-demo-onnx/resolve/main/cartoonizer.onnx"
        const val CARTOONIZER_BYTES = 5_886_605L

        const val ANIME_FILE = "face_paint_512_v2_0.onnx"
        const val ANIME_URL =
            "https://huggingface.co/akhaliq/AnimeGANv2-ONNX/resolve/main/face_paint_512_v2_0.onnx"
        const val ANIME_BYTES = 8_594_990L

        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val modelDir: File
        get() = File(context.filesDir, DIR_NAME)

    val segmentationModelFile: File
        get() = File(modelDir, SEGMENTATION_FILE)

    val cartoonizerModelFile: File
        get() = File(modelDir, CARTOONIZER_FILE)

    val animeModelFile: File
        get() = File(modelDir, ANIME_FILE)

    private val _state =
        MutableStateFlow<MascotModelsDownloadState>(MascotModelsDownloadState.NotDownloaded)
    val state: StateFlow<MascotModelsDownloadState> = _state.asStateFlow()

    init {
        scope.launch {
            _state.value = computeInitialState()
        }
    }

    private fun computeInitialState(): MascotModelsDownloadState {
        return if (isCoreReady()) MascotModelsDownloadState.Ready else MascotModelsDownloadState.NotDownloaded
    }

    fun isSegmentationReady(): Boolean = isFileReady(segmentationModelFile, SEGMENTATION_BYTES)
    fun isCartoonizerReady(): Boolean = isFileReady(cartoonizerModelFile, CARTOONIZER_BYTES)
    fun isAnimeReady(): Boolean = isFileReady(animeModelFile, ANIME_BYTES)
    fun isCoreReady(): Boolean = isSegmentationReady() && isCartoonizerReady()

    fun totalDiskBytes(): Long {
        if (!modelDir.exists()) return 0L
        return modelDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }

    private fun isFileReady(file: File, expectedBytes: Long): Boolean {
        return file.exists() && file.length() >= (expectedBytes * 0.90).toLong()
    }

    fun startCoreDownload(onReady: (() -> Unit)? = null) {
        if (downloadJob?.isActive == true) return
        if (isCoreReady()) {
            _state.value = MascotModelsDownloadState.Ready
            onReady?.invoke()
            return
        }

        downloadJob = scope.launch {
            val ok = downloadSpecs(
                listOf(
                    ModelSpec("Background Remover", SEGMENTATION_URL, segmentationModelFile, SEGMENTATION_BYTES),
                    ModelSpec("Cartoonizer AI", CARTOONIZER_URL, cartoonizerModelFile, CARTOONIZER_BYTES)
                )
            )
            if (ok) {
                _state.value = MascotModelsDownloadState.Ready
                withContext(Dispatchers.Main) { onReady?.invoke() }
            }
        }
    }

    suspend fun ensureAnimeModelReady(): Boolean = withContext(Dispatchers.IO) {
        if (isAnimeReady()) return@withContext true
        val ok = downloadSpecs(
            listOf(
                ModelSpec("Anime Portrait AI", ANIME_URL, animeModelFile, ANIME_BYTES)
            )
        )
        if (ok && isCoreReady()) {
            _state.value = MascotModelsDownloadState.Ready
        }
        ok
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = computeInitialState()
    }

    fun deleteAllModels() {
        downloadJob?.cancel()
        downloadJob = null
        scope.launch {
            runCatching { modelDir.deleteRecursively() }
            _state.value = MascotModelsDownloadState.NotDownloaded
        }
    }

    private data class ModelSpec(
        val label: String,
        val url: String,
        val destination: File,
        val expectedBytes: Long
    )

    private suspend fun downloadSpecs(specs: List<ModelSpec>): Boolean = withContext(Dispatchers.IO) {
        try {
            val pending = specs.filter { !isFileReady(it.destination, it.expectedBytes) }
            if (pending.isEmpty()) return@withContext true

            if (!hasInternetConnection()) {
                _state.value = MascotModelsDownloadState.Error(
                    "Connect to the internet once to download the offline ONNX mascot models (~10 MB)."
                )
                return@withContext false
            }

            if (!modelDir.exists()) modelDir.mkdirs()

            val totalExpected = pending.sumOf { it.expectedBytes }.coerceAtLeast(1L)
            var completedBefore = 0L

            for (spec in pending) {
                val tmp = File(modelDir, "${spec.destination.name}.tmp")
                if (tmp.exists()) tmp.delete()

                downloadSingleFile(spec.url, tmp) { downloadedForFile, fileTotal ->
                    if (!isActive) throw CancellationException("Cancelled")
                    val currentTotal = if (fileTotal > 0L) fileTotal else spec.expectedBytes
                    val aggregateDownloaded = completedBefore + downloadedForFile
                    val aggregateTotal = maxOf(totalExpected, completedBefore + currentTotal)
                    _state.value = MascotModelsDownloadState.Downloading(
                        progress = (aggregateDownloaded.toFloat() / aggregateTotal.toFloat()).coerceIn(0f, 0.99f),
                        currentModelName = spec.label,
                        downloadedBytes = aggregateDownloaded,
                        totalBytes = aggregateTotal
                    )
                }

                if (!isFileReady(tmp, spec.expectedBytes)) {
                    tmp.delete()
                    throw IllegalStateException("Downloaded ${spec.label} file is incomplete.")
                }

                if (spec.destination.exists()) spec.destination.delete()
                if (!tmp.renameTo(spec.destination)) {
                    tmp.copyTo(spec.destination, overwrite = true)
                    tmp.delete()
                }
                completedBefore += spec.destination.length()
            }
            true
        } catch (ce: CancellationException) {
            _state.value = computeInitialState()
            throw ce
        } catch (e: IOException) {
            Log.e(TAG, "ONNX model download network error", e)
            _state.value = MascotModelsDownloadState.Error(
                "Network error while downloading ONNX mascot models. Please try again."
            )
            false
        } catch (e: Exception) {
            Log.e(TAG, "ONNX model download failed", e)
            _state.value = MascotModelsDownloadState.Error(
                e.message?.takeIf { it.isNotBlank() } ?: "Unable to download mascot AI models."
            )
            false
        }
    }

    private fun hasInternetConnection(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    private fun downloadSingleFile(
        url: String,
        destination: File,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        var currentUrl = url
        var redirects = 0
        var connection: HttpURLConnection

        while (true) {
            connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Youcan-Android")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || redirects >= 6) {
                    throw IOException("Too many redirects while downloading model")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                break
            }
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("HTTP $responseCode while downloading model")
            }
            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, totalBytes)
                    }
                    output.flush()
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
