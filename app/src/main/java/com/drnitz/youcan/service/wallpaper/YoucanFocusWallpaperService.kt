package com.drnitz.youcan.service.wallpaper

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.toArgb
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.drnitz.youcan.core.backgrounds.LiveWallpaperManager
import com.drnitz.youcan.core.designsystem.previewColors
import com.drnitz.youcan.data.preferences.AppPreferences
import com.drnitz.youcan.data.preferences.BackgroundType
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.timer.TimerStateManager
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Android System Home & Lock Screen Live Wallpaper synced with the user's chosen Youcan Focus
 * background (looping video if downloaded/picked, or serene animated canvas) and active timer.
 */
class YoucanFocusWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = FocusWallpaperEngine()

    @OptIn(UnstableApi::class)
    inner class FocusWallpaperEngine : Engine() {

        private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val prefs = AppPreferences(applicationContext)
        private val wallpaperManager = LiveWallpaperManager(applicationContext, prefs)
        private val mainHandler = Handler(Looper.getMainLooper())
        private val renderThread = HandlerThread("YoucanWallpaperRender").apply { start() }
        private val renderHandler = Handler(renderThread.looper)

        @Volatile
        private var currentPrefs = UserPreferences()
        @Volatile
        private var timerSnapshot = TimerSnapshot()
        @Volatile
        private var isVisibleEngine = false
        @Volatile
        private var surfaceReady = false
        @Volatile
        private var activeVideoPath: String? = null
        @Volatile
        private var failedVideoPath: String? = null
        private var exoPlayer: ExoPlayer? = null
        private var startTimeMs = System.currentTimeMillis()

        private var cachedWidth = 0f
        private var cachedHeight = 0f
        private var cachedBgColor = 0
        private var cachedPrimaryColor = 0
        private var cachedSecondaryColor = 0
        private var cachedBgShader: LinearGradient? = null
        private var cachedOrb1Shader: RadialGradient? = null
        private var cachedOrb2Shader: RadialGradient? = null

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = Color.WHITE
            isFakeBoldText = true
        }

        private val drawRunnable = object : Runnable {
            override fun run() {
                if (!isVisibleEngine || !surfaceReady || activeVideoPath != null) return
                drawCanvasFrame()
                val delayMs = if (isPowerSaveOrReducedMotion()) 120L else 33L
                renderHandler.postDelayed(this, delayMs)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            serviceScope.launch {
                prefs.userPreferencesFlow.collectLatest { updated ->
                    currentPrefs = updated
                    syncVideoOrCanvasMode()
                }
            }
            serviceScope.launch {
                TimerStateManager.snapshot.collectLatest { snap ->
                    timerSnapshot = snap
                    if (isVisibleEngine && surfaceReady && activeVideoPath == null) {
                        scheduleCanvasRedraw()
                    }
                }
            }
        }

        private fun scheduleCanvasRedraw() {
            renderHandler.removeCallbacks(drawRunnable)
            renderHandler.post(drawRunnable)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            syncVideoOrCanvasMode()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceReady = true
            if (activeVideoPath != null) {
                exoPlayer?.setVideoSurface(holder.surface)
            } else if (isVisibleEngine) {
                scheduleCanvasRedraw()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            renderHandler.removeCallbacks(drawRunnable)
            exoPlayer?.clearVideoSurface()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisibleEngine = visible
            if (visible) {
                if (activeVideoPath != null) {
                    if (!isPowerSaveOrReducedMotion()) {
                        exoPlayer?.play()
                    }
                } else {
                    scheduleCanvasRedraw()
                }
            } else {
                renderHandler.removeCallbacks(drawRunnable)
                exoPlayer?.pause()
            }
        }

        override fun onDestroy() {
            renderHandler.removeCallbacksAndMessages(null)
            renderThread.quitSafely()
            mainHandler.removeCallbacksAndMessages(null)
            releasePlayer()
            serviceScope.cancel()
            super.onDestroy()
        }

        private fun syncVideoOrCanvasMode() {
            val resolved = wallpaperManager.resolveActiveVideoSource(
                backgroundType = currentPrefs.backgroundType,
                liveWallpaperId = currentPrefs.liveWallpaperId,
                customVideoUri = currentPrefs.customVideoUri
            )
            if (resolved != failedVideoPath) {
                failedVideoPath = null
            }
            val effective = if (resolved == failedVideoPath) null else resolved

            if (effective == activeVideoPath && (effective == null || exoPlayer != null)) {
                return
            }

            activeVideoPath = effective
            if (effective != null) {
                renderHandler.removeCallbacks(drawRunnable)
                startVideoPlayer(effective)
            } else {
                releasePlayer()
                if (isVisibleEngine && surfaceReady) {
                    scheduleCanvasRedraw()
                }
            }
        }

        private fun startVideoPlayer(source: String) {
            val uri = if (source.startsWith("/")) Uri.fromFile(File(source)) else Uri.parse(source)
            val player = exoPlayer ?: ExoPlayer.Builder(applicationContext).build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    false
                )
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        failedVideoPath = activeVideoPath
                        activeVideoPath = null
                        releasePlayer()
                        if (isVisibleEngine && surfaceReady) {
                            scheduleCanvasRedraw()
                        }
                    }
                })
            }.also { exoPlayer = it }

            player.setMediaItem(MediaItem.fromUri(uri))
            if (surfaceReady) {
                player.setVideoSurface(surfaceHolder.surface)
            }
            player.prepare()
            player.playWhenReady = isVisibleEngine && !isPowerSaveOrReducedMotion()
        }

        private fun releasePlayer() {
            exoPlayer?.let { p ->
                runCatching { p.clearVideoSurface() }
                runCatching { p.release() }
            }
            exoPlayer = null
        }

        private fun isPowerSaveOrReducedMotion(): Boolean {
            if (currentPrefs.reducedMotionOverride) return true
            val pm = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            return pm?.isPowerSaveMode == true
        }

        private fun drawCanvasFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
                if (canvas == null) return
                renderFocusScene(canvas)
            } catch (_: Throwable) {
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        private fun renderFocusScene(canvas: Canvas) {
            val w = canvas.width.toFloat()
            val h = canvas.height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = if (isPowerSaveOrReducedMotion()) {
                0.2f
            } else {
                ((System.currentTimeMillis() - startTimeMs) % 24_000L) / 24_000f * (2f * PI.toFloat())
            }

            val (themeBg, themePrimary, themeSecondary) = currentPrefs.pomodoroTheme.previewColors()
            val bgDeep = if (currentPrefs.backgroundType == BackgroundType.AMOLED) {
                Color.BLACK
            } else {
                themeBg.toArgb()
            }
            val primaryColor = themePrimary.toArgb()
            val secondaryColor = themeSecondary.toArgb()

            // Rebuild shaders only when canvas dimensions or theme colors change
            if (w != cachedWidth || h != cachedHeight ||
                bgDeep != cachedBgColor || primaryColor != cachedPrimaryColor ||
                secondaryColor != cachedSecondaryColor
            ) {
                cachedWidth = w
                cachedHeight = h
                cachedBgColor = bgDeep
                cachedPrimaryColor = primaryColor
                cachedSecondaryColor = secondaryColor
                cachedBgShader = LinearGradient(
                    0f, 0f, w * 0.4f, h,
                    intArrayOf(bgDeep, Color.rgb(10, 14, 24), Color.rgb(6, 8, 16)),
                    null,
                    Shader.TileMode.CLAMP
                )
                val r1 = w.coerceAtLeast(h) * 0.55f
                cachedOrb1Shader = RadialGradient(
                    0f, 0f, r1,
                    intArrayOf(withAlpha(primaryColor, 95), withAlpha(primaryColor, 0)),
                    null,
                    Shader.TileMode.CLAMP
                )
                val r2 = w.coerceAtLeast(h) * 0.50f
                cachedOrb2Shader = RadialGradient(
                    0f, 0f, r2,
                    intArrayOf(withAlpha(secondaryColor, 85), withAlpha(secondaryColor, 0)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }

            // Base atmospheric gradient
            paint.shader = cachedBgShader
            canvas.drawRect(0f, 0f, w, h, paint)

            if (currentPrefs.backgroundType != BackgroundType.AMOLED) {
                // Drifting aurora/glow orbs synced with theme colors (translated around cached zero-centered shaders)
                val cx1 = w * (0.32f + 0.18f * cos(t))
                val cy1 = h * (0.28f + 0.12f * sin(t * 0.8f))
                val r1 = w.coerceAtLeast(h) * 0.55f
                paint.shader = cachedOrb1Shader
                canvas.save()
                canvas.translate(cx1, cy1)
                canvas.drawCircle(0f, 0f, r1, paint)
                canvas.restore()

                val cx2 = w * (0.72f + 0.16f * sin(t * 1.1f))
                val cy2 = h * (0.68f + 0.10f * cos(t * 0.9f))
                val r2 = w.coerceAtLeast(h) * 0.50f
                paint.shader = cachedOrb2Shader
                canvas.save()
                canvas.translate(cx2, cy2)
                canvas.drawCircle(0f, 0f, r2, paint)
                canvas.restore()

                // Soft drifting stars / ambient particles
                paint.shader = null
                starPaint.color = Color.WHITE
                for (i in 0 until 26) {
                    val fx = ((i * 173 + 29) % 100) / 100f
                    val fy = (((i * 257 + 43) % 100) / 100f + (t / (2f * PI.toFloat())) * (0.04f + (i % 3) * 0.02f)) % 1f
                    val alpha = (55 + 75 * ((sin(t * 2f + i) + 1f) * 0.5f)).toInt().coerceIn(25, 160)
                    starPaint.alpha = alpha
                    canvas.drawCircle(fx * w, fy * h, (1.5f + (i % 3) * 1.1f) * (w / 400f).coerceAtLeast(1f), starPaint)
                }
            }

            // Optional serene live focus status pill when a Pomodoro timer is active
            if (timerSnapshot.status == TimerStatus.RUNNING) {
                val mins = timerSnapshot.remainingSeconds / 60
                val secs = timerSnapshot.remainingSeconds % 60
                val subj = timerSnapshot.subject.ifBlank { "Focus Session" }
                val label = String.format(Locale.US, "%s • %02d:%02d", subj, mins, secs)

                val scale = (w / 1080f).coerceIn(0.65f, 1.5f)
                badgeTextPaint.textSize = 36f * scale
                val textWidth = badgeTextPaint.measureText(label)
                val pillW = textWidth + 68f * scale
                val pillH = 74f * scale
                val left = (w - pillW) / 2f
                val top = h * 0.14f

                badgeBgPaint.color = Color.argb(145, 18, 22, 32)
                val rect = RectF(left, top, left + pillW, top + pillH)
                canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, badgeBgPaint)

                badgeTextPaint.color = Color.argb(230, 245, 247, 250)
                val textY = top + (pillH / 2f) - ((badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f)
                canvas.drawText(label, w / 2f, textY, badgeTextPaint)
            }
        }

        private fun withAlpha(color: Int, alpha: Int): Int {
            return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
        }
    }
}
