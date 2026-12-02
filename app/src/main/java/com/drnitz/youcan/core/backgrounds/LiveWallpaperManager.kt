package com.drnitz.youcan.core.backgrounds

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.preferences.BackgroundType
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LiveWallpaperPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val url: String,
    val fileName: String,
    val expectedBytes: Long,
    val licenseLabel: String
)

sealed class LiveWallpaperDownloadState {
    data object NotDownloaded : LiveWallpaperDownloadState()
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : LiveWallpaperDownloadState()
    data class Ready(val filePath: String, val sizeBytes: Long) : LiveWallpaperDownloadState()
    data class Error(val message: String) : LiveWallpaperDownloadState()
}

/**
 * Manages curated CC0 / Public-Domain looping focus video wallpapers stored on demand in
 * app-private storage, plus copying user-selected local videos for persistent playback.
 */
class LiveWallpaperManager(
    private val context: Context,
    private val preferences: AppPreferences? = null
) {
    companion object {
        private const val TAG = "YoucanLiveWallpaper"
        private const val WALLPAPER_DIR_NAME = "live_wallpapers"
        private const val CUSTOM_VIDEO_FILE = "custom_focus_video.mp4"
        private const val MIN_VALID_BYTES = 16 * 1024L
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000

        val PRESETS: List<LiveWallpaperPreset> = listOf(
            LiveWallpaperPreset(
                id = "rain_night_window",
                title = "Night Rain Window",
                subtitle = "Soft raindrops on city glass",
                category = "Calm",
                url = "https://upload.wikimedia.org/wikipedia/commons/9/95/Raindrops_against_the_window_in_the_night_city%2C_Las_Palmas.webm",
                fileName = "rain_night_window.webm",
                expectedBytes = 6_490_046L,
                licenseLabel = "CC0"
            )
        )

        fun findPreset(id: String): LiveWallpaperPreset =
            PRESETS.find { it.id == id } ?: PRESETS.first()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private val wallpaperDir: File
        get() = File(context.filesDir, WALLPAPER_DIR_NAME)

    private val _presetStates = MutableStateFlow(
        PRESETS.associate { it.id to LiveWallpaperDownloadState.NotDownloaded as LiveWallpaperDownloadState }
    )
    val presetStates: StateFlow<Map<String, LiveWallpaperDownloadState>> = _presetStates.asStateFlow()

    init {
        scope.launch {
            _presetStates.value = computeInitialStates()
        }
    }

    private fun computeInitialStates(): Map<String, LiveWallpaperDownloadState> {
        return PRESETS.associate { preset ->
            val file = presetFile(preset)
            val state = if (isFileValid(file, preset.expectedBytes)) {
                LiveWallpaperDownloadState.Ready(file.absolutePath, file.length())
            } else {
                LiveWallpaperDownloadState.NotDownloaded
            }
            preset.id to state
        }
    }

    private fun presetFile(preset: LiveWallpaperPreset): File = File(wallpaperDir, preset.fileName)

    private fun isFileValid(file: File, expectedBytes: Long): Boolean {
        val threshold = (expectedBytes * 0.85).toLong().coerceAtLeast(MIN_VALID_BYTES)
        return file.exists() && file.length() >= threshold
    }

    fun getReadyPresetPath(presetId: String): String? {
        val preset = PRESETS.find { it.id == presetId } ?: return null
        val file = presetFile(preset)
        return if (isFileValid(file, preset.expectedBytes)) file.absolutePath else null
    }

    fun resolveActiveVideoSource(
        backgroundType: BackgroundType,
        liveWallpaperId: String,
        customVideoUri: String
    ): String? {
        return when (backgroundType) {
            BackgroundType.LIVE_VIDEO -> getReadyPresetPath(liveWallpaperId)
            BackgroundType.CUSTOM_VIDEO -> {
                val localFile = File(wallpaperDir, CUSTOM_VIDEO_FILE)
                if (customVideoUri == localFile.toURI().toString() || customVideoUri == localFile.absolutePath) {
                    if (localFile.exists() && localFile.length() > MIN_VALID_BYTES) localFile.absolutePath else null
                } else {
                    customVideoUri.takeIf { it.isNotBlank() }
                }
            }
            else -> null
        }
    }

    fun downloadPreset(presetId: String, activateOnReady: Boolean = true) {
        val preset = PRESETS.find { it.id == presetId } ?: return
        if (activeJobs[presetId]?.isActive == true) return

        val existing = presetFile(preset)
        if (isFileValid(existing, preset.expectedBytes)) {
            updatePresetState(presetId, LiveWallpaperDownloadState.Ready(existing.absolutePath, existing.length()))
            if (activateOnReady) {
                scope.launch { preferences?.selectLiveWallpaper(presetId) }
            }
            return
        }

        val job = scope.launch {
            try {
                if (!hasInternetConnection()) {
                    updatePresetState(
                        presetId,
                        LiveWallpaperDownloadState.Error("Internet connection needed once to download this live wallpaper.")
                    )
                    return@launch
                }

                if (!wallpaperDir.exists()) wallpaperDir.mkdirs()
                val target = presetFile(preset)
                val tmpFile = File(wallpaperDir, "${preset.fileName}.tmp")
                if (tmpFile.exists()) tmpFile.delete()

                updatePresetState(
                    presetId,
                    LiveWallpaperDownloadState.Downloading(0f, 0L, preset.expectedBytes)
                )

                downloadSingleFile(preset.url, tmpFile) { downloaded, total ->
                    if (!isActive) throw CancellationException("Cancelled")
                    val denom = if (total > 0L) total else preset.expectedBytes
                    val progress = (downloaded.toFloat() / denom.toFloat()).coerceIn(0f, 0.99f)
                    updatePresetState(
                        presetId,
                        LiveWallpaperDownloadState.Downloading(progress, downloaded, denom)
                    )
                }

                if (!isActive) throw CancellationException("Cancelled")
                if (!tmpFile.exists() || !isFileValid(tmpFile, preset.expectedBytes)) {
                    tmpFile.delete()
                    throw IllegalStateException("Downloaded video file was incomplete.")
                }

                if (target.exists()) target.delete()
                if (!tmpFile.renameTo(target)) {
                    tmpFile.copyTo(target, overwrite = true)
                    tmpFile.delete()
                }

                updatePresetState(
                    presetId,
                    LiveWallpaperDownloadState.Ready(target.absolutePath, target.length())
                )
                if (activateOnReady) {
                    preferences?.selectLiveWallpaper(presetId)
                }
            } catch (ce: CancellationException) {
                updatePresetState(presetId, LiveWallpaperDownloadState.NotDownloaded)
                throw ce
            } catch (e: IOException) {
                Log.e(TAG, "Failed downloading wallpaper $presetId", e)
                updatePresetState(
                    presetId,
                    LiveWallpaperDownloadState.Error("Internet connection needed once to download this live wallpaper.")
                )
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error downloading $presetId", e)
                updatePresetState(
                    presetId,
                    LiveWallpaperDownloadState.Error(e.message ?: "Unable to download live wallpaper.")
                )
            }
        }
        activeJobs[presetId] = job
    }

    fun cancelDownload(presetId: String) {
        activeJobs.remove(presetId)?.cancel()
        val preset = PRESETS.find { it.id == presetId } ?: return
        scope.launch {
            runCatching { File(wallpaperDir, "${preset.fileName}.tmp").delete() }
            val existing = presetFile(preset)
            updatePresetState(
                presetId,
                if (isFileValid(existing, preset.expectedBytes)) {
                    LiveWallpaperDownloadState.Ready(existing.absolutePath, existing.length())
                } else {
                    LiveWallpaperDownloadState.NotDownloaded
                }
            )
        }
    }

    fun deletePreset(presetId: String) {
        activeJobs.remove(presetId)?.cancel()
        val preset = PRESETS.find { it.id == presetId } ?: return
        scope.launch {
            runCatching {
                presetFile(preset).delete()
                File(wallpaperDir, "${preset.fileName}.tmp").delete()
            }
            updatePresetState(presetId, LiveWallpaperDownloadState.NotDownloaded)
        }
    }

    suspend fun importCustomVideo(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!wallpaperDir.exists()) wallpaperDir.mkdirs()
            val target = File(wallpaperDir, CUSTOM_VIDEO_FILE)
            val tmp = File(wallpaperDir, "$CUSTOM_VIDEO_FILE.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    output.fd.sync()
                }
            } ?: return@withContext null

            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target.absolutePath
        }.getOrElse { e ->
            Log.e(TAG, "Failed importing custom video", e)
            null
        }
    }

    private fun updatePresetState(id: String, state: LiveWallpaperDownloadState) {
        _presetStates.update { current -> current + (id to state) }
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
        onBytes: (downloaded: Long, total: Long) -> Unit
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
                    setRequestProperty("User-Agent", "Youcan-Android/1.0 (https://github.com/drnitz/youcan)")
                    connect()
                }
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect ($code) without Location")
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
                    val buffer = ByteArray(32 * 1024)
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
