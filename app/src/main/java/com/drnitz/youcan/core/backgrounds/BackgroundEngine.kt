package com.drnitz.youcan.core.backgrounds

import android.content.Context
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.drnitz.youcan.R
import com.drnitz.youcan.data.preferences.BackgroundType
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun isSystemReduceMotionOrPowerSaving(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isPowerSave = pm?.isPowerSaveMode == true

    val durationScale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1.0f
    )
    val isReduceMotion = durationScale == 0.0f
    return isPowerSave || isReduceMotion
}

@Composable
fun TimerBackgroundView(
    backgroundType: BackgroundType,
    customWallpaperUri: String = "",
    liveVideoSource: String? = null,
    wallpaperBlurRadius: Float = 10f,
    wallpaperDimAlpha: Float = 0.4f,
    reducedMotionOverride: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val motionDisabled by produceState(
        initialValue = isPreview || reducedMotionOverride,
        key1 = reducedMotionOverride,
        key2 = isPreview
    ) {
        value = if (isPreview || reducedMotionOverride) {
            true
        } else {
            withContext(Dispatchers.IO) {
                isSystemReduceMotionOrPowerSaving(context)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (backgroundType) {
            BackgroundType.GENTLE_WAVES -> WavesBackground(animate = !motionDisabled)
            BackgroundType.SOFT_RAIN -> RainBackground(animate = !motionDisabled)
            BackgroundType.DRIFTING_STARS -> StarsBackground(animate = !motionDisabled)
            BackgroundType.PINE_FOREST -> PineForestBackground(animate = !motionDisabled)
            BackgroundType.ZEN_BAMBOO -> ZenBambooBackground(animate = !motionDisabled)
            BackgroundType.WARM_HEARTH -> WarmHearthBackground(animate = !motionDisabled)
            BackgroundType.MATRIX_DIGITAL_RAIN -> MatrixRainBackground(animate = !motionDisabled)
            BackgroundType.VORTEX_SINGULARITY -> VortexSingularityBackground(animate = !motionDisabled)
            BackgroundType.DEEP_SEA_BIOLUMINESCENCE -> DeepSeaBackground(animate = !motionDisabled)
            BackgroundType.AMOLED -> Box(modifier = Modifier.fillMaxSize().background(Color.Black))
            BackgroundType.LIVE_VIDEO,
            BackgroundType.CUSTOM_VIDEO -> {
                if (!liveVideoSource.isNullOrBlank()) {
                    LoopingVideoWallpaperView(
                        source = liveVideoSource,
                        animate = !motionDisabled
                    )
                } else {
                    WavesBackground(animate = !motionDisabled)
                }
            }
            BackgroundType.CUSTOM -> {
                if (customWallpaperUri.isNotBlank()) {
                    AsyncImage(
                        model = customWallpaperUri,
                        contentDescription = "Custom wallpaper",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF141816)))
                }
            }
        }

        // Automatic contrast scrim overlay so foreground text is always WCAG AA readable
        val scrimAlpha = when (backgroundType) {
            BackgroundType.CUSTOM,
            BackgroundType.LIVE_VIDEO,
            BackgroundType.CUSTOM_VIDEO -> wallpaperDimAlpha.coerceIn(0.2f, 0.85f)
            BackgroundType.AMOLED -> 0f
            else -> wallpaperDimAlpha.coerceIn(0.2f, 0.75f)
        }
        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LoopingVideoWallpaperView(
    source: String,
    animate: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPlaybackError by remember(source) { mutableStateOf(false) }

    if (hasPlaybackError) {
        WavesBackground(animate = animate)
        return
    }

    val mediaUri = remember(source) {
        if (source.startsWith("/")) Uri.fromFile(File(source)) else Uri.parse(source)
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                false // Never steal audio focus from Focus ambient sound or music
            )
            playWhenReady = animate
        }
    }

    LaunchedEffect(mediaUri) {
        hasPlaybackError = false
        exoPlayer.setMediaItem(MediaItem.fromUri(mediaUri))
        exoPlayer.prepare()
    }

    LaunchedEffect(animate) {
        if (animate) exoPlayer.play() else exoPlayer.pause()
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val playerListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                hasPlaybackError = true
            }
        }
        exoPlayer.addListener(playerListener)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (animate) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            exoPlayer.removeListener(playerListener)
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.view_wallpaper_player, null, false) as PlayerView).apply {
                player = exoPlayer
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) {
                view.player = exoPlayer
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun WavesBackground(animate: Boolean) {
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "waves")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waves_phase"
        )
        anim
    } else 0f

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(Color(0xFF101719))

        drawSineWave(
            width = w,
            height = h,
            baseHeight = h * 0.72f,
            amplitude = 28f,
            phase = phase,
            color = Color(0x283A6B7C)
        )

        drawSineWave(
            width = w,
            height = h,
            baseHeight = h * 0.80f,
            amplitude = 22f,
            phase = phase + 1.6f,
            color = Color(0x382A5261)
        )
    }
}

private fun DrawScope.drawSineWave(
    width: Float,
    height: Float,
    baseHeight: Float,
    amplitude: Float,
    phase: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(0f, height)
        lineTo(0f, baseHeight)
        val step = 15
        for (x in 0..width.toInt() step step) {
            val y = baseHeight + amplitude * sin((x / width * 2 * PI + phase).toFloat())
            lineTo(x.toFloat(), y)
        }
        lineTo(width, height)
        close()
    }
    drawPath(path, color)
}

@Composable
private fun RainBackground(animate: Boolean) {
    val progress = if (animate) {
        val transition = rememberInfiniteTransition(label = "rain")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rain_progress"
        )
        anim
    } else 0.5f

    // Fixed pseudo-random rain streaks
    val drops = remember {
        (0..40).map { i ->
            val xRatio = (i * 37 % 100) / 100f
            val ySpeed = 0.8f + (i * 17 % 50) / 100f
            val length = 30f + (i * 13 % 40)
            Triple(xRatio, ySpeed, length)
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(Color(0xFF121516))

        for ((xRatio, speed, len) in drops) {
            val currentY = ((progress * speed * h) % h)
            val x = xRatio * w
            drawLine(
                color = Color(0x356A8896),
                start = Offset(x, currentY),
                end = Offset(x, currentY + len),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
private fun StarsBackground(animate: Boolean) {
    val twinkle = if (animate) {
        val transition = rememberInfiniteTransition(label = "stars")
        val anim by transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(3000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "twinkle"
        )
        anim
    } else 0.6f

    val stars = remember {
        (0..50).map { i ->
            val x = (i * 47 % 100) / 100f
            val y = (i * 73 % 100) / 100f
            val radius = 1.2f + (i * 11 % 20) / 10f
            Triple(x, y, radius)
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(Color(0xFF0C0E10))

        for ((xRatio, yRatio, r) in stars) {
            drawCircle(
                color = Color.White.copy(alpha = 0.35f * twinkle),
                radius = r,
                center = Offset(xRatio * w, yRatio * h)
            )
        }
    }
}

@Composable
private fun PineForestBackground(animate: Boolean) {
    val mistOffset = if (animate) {
        val transition = rememberInfiniteTransition(label = "pine_mist")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(18000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mist"
        )
        anim
    } else 0.5f

    // Pre-calculated tree placements (xRatio, heightRatio, layer)
    val trees = remember {
        listOf(
            // Background distant trees (layer 1)
            Triple(0.08f, 0.22f, 1),
            Triple(0.25f, 0.26f, 1),
            Triple(0.42f, 0.20f, 1),
            Triple(0.58f, 0.25f, 1),
            Triple(0.75f, 0.23f, 1),
            Triple(0.92f, 0.27f, 1),
            // Midground trees (layer 2)
            Triple(0.15f, 0.35f, 2),
            Triple(0.35f, 0.40f, 2),
            Triple(0.50f, 0.32f, 2),
            Triple(0.68f, 0.38f, 2),
            Triple(0.85f, 0.36f, 2),
            // Foreground trees (layer 3)
            Triple(0.04f, 0.50f, 3),
            Triple(0.28f, 0.56f, 3),
            Triple(0.62f, 0.52f, 3),
            Triple(0.95f, 0.58f, 3)
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Atmospheric sky gradient: misty pine horizon to deep earth
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0F1713),
                    Color(0xFF14201A),
                    Color(0xFF0D1410),
                    Color(0xFF080D0A)
                )
            )
        )

        // Draw layered pine trees
        for ((xRatio, hRatio, layer) in trees) {
            val treeX = xRatio * w
            val treeBaseY = h
            val treeHeight = hRatio * h
            val treeWidth = treeHeight * 0.42f

            val (pineColor, alpha) = when (layer) {
                1 -> Color(0xFF2C3E34) to 0.45f
                2 -> Color(0xFF1E2E25) to 0.70f
                else -> Color(0xFF111E16) to 0.95f
            }

            // Draw multi-tier pine tree
            val path = Path().apply {
                val topY = treeBaseY - treeHeight
                moveTo(treeX, topY)
                val tiers = 3
                for (t in 1..tiers) {
                    val tierProgress = t.toFloat() / tiers
                    val tierY = topY + treeHeight * tierProgress
                    val tierHalfWidth = (treeWidth * 0.5f) * tierProgress
                    lineTo(treeX + tierHalfWidth, tierY)
                    if (t < tiers) {
                        lineTo(treeX + tierHalfWidth * 0.6f, tierY)
                    }
                }
                lineTo(treeX + treeWidth * 0.08f, treeBaseY)
                lineTo(treeX - treeWidth * 0.08f, treeBaseY)
                for (t in tiers downTo 1) {
                    val tierProgress = t.toFloat() / tiers
                    val tierY = topY + treeHeight * tierProgress
                    val tierHalfWidth = (treeWidth * 0.5f) * tierProgress
                    if (t < tiers) {
                        lineTo(treeX - tierHalfWidth * 0.6f, tierY)
                    }
                    lineTo(treeX - tierHalfWidth, tierY)
                }
                close()
            }
            drawPath(path, color = pineColor.copy(alpha = alpha))
        }

        // Drifting horizontal pine mist band
        val mistCenterX = w * (0.3f + 0.4f * mistOffset)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x357EB09B),
                    Color(0x153A554A),
                    Color.Transparent
                ),
                center = Offset(mistCenterX, h * 0.72f),
                radius = w * 0.75f
            ),
            center = Offset(mistCenterX, h * 0.72f),
            radius = w * 0.75f
        )
    }
}

@Composable
private fun ZenBambooBackground(animate: Boolean) {
    val wind = if (animate) {
        val transition = rememberInfiniteTransition(label = "bamboo_wind")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wind"
        )
        anim
    } else 0f

    val stalks = remember {
        listOf(
            // xRatio, strokeWidth, swayFactor
            Triple(0.08f, 9f, 0.8f),
            Triple(0.24f, 6f, 1.2f),
            Triple(0.40f, 11f, 0.6f),
            Triple(0.60f, 7f, 1.0f),
            Triple(0.78f, 12f, 0.5f),
            Triple(0.92f, 8f, 1.1f)
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Deep serene ink-wash background
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0C130F),
                    Color(0xFF111A15),
                    Color(0xFF0A0F0C)
                )
            )
        )

        for ((idx, stalk) in stalks.withIndex()) {
            val (xRatio, strokeW, sway) = stalk
            val baseX = xRatio * w
            val topSway = sin(wind + idx * 0.9f) * 14f * sway
            val topX = baseX + topSway

            // Draw curving stalk
            val stalkPath = Path().apply {
                moveTo(baseX, h)
                quadraticTo(baseX + topSway * 0.35f, h * 0.5f, topX, 0f)
            }

            drawPath(
                stalkPath,
                color = Color(0x70527360),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW)
            )

            // Draw bamboo nodes (horizontal ring dividers)
            val nodes = 7
            for (n in 1..nodes) {
                val nodeProgress = n.toFloat() / (nodes + 1)
                val nodeY = h * (1f - nodeProgress)
                val nodeX = baseX + (topSway * nodeProgress * 0.7f)
                drawLine(
                    color = Color(0x997EB09B),
                    start = Offset(nodeX - strokeW * 0.8f, nodeY),
                    end = Offset(nodeX + strokeW * 0.8f, nodeY),
                    strokeWidth = strokeW * 0.45f
                )

                // Alternate leaf sprays
                if (n % 2 == 0) {
                    val leafDir = if (n % 4 == 0) 1f else -1f
                    val leafAngle = if (leafDir > 0) 0.5f else -0.5f
                    val leafEnd = Offset(nodeX + leafDir * 36f, nodeY - 14f)
                    drawLine(
                        color = Color(0x656A997D),
                        start = Offset(nodeX, nodeY),
                        end = leafEnd,
                        strokeWidth = 2.5f
                    )
                }
            }
        }
    }
}

@Composable
private fun WarmHearthBackground(animate: Boolean) {
    val progress = if (animate) {
        val transition = rememberInfiniteTransition(label = "hearth_embers")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(7000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "embers"
        )
        anim
    } else 0.5f

    val embers = remember {
        (0..36).map { i ->
            val xRatio = (i * 37 % 100) / 100f
            val yOffset = (i * 59 % 100) / 100f
            val speed = 0.5f + (i * 19 % 20) / 20f
            val radius = 1.5f + (i * 23 % 20) / 7f
            val phase = (i * 1.3f)
            val isGold = i % 2 == 0
            object {
                val x = xRatio
                val y = yOffset
                val s = speed
                val r = radius
                val ph = phase
                val gold = isGold
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Deep charcoal hearth background
        drawRect(Color(0xFF0F0C0A))

        // Ambient hearth glow at the bottom center
        val hearthCenter = Offset(w * 0.5f, h * 0.95f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x55E07A5F),
                    Color(0x259C4E3A),
                    Color.Transparent
                ),
                center = hearthCenter,
                radius = w * 0.85f
            ),
            center = hearthCenter,
            radius = w * 0.85f
        )

        // Rising embers with horizontal turbulence
        for (e in embers) {
            val currentProgress = (e.y - (progress * e.s)) % 1f
            val emberY = if (currentProgress < 0f) (1f + currentProgress) * h else currentProgress * h
            val xSway = sin(progress * 6f + e.ph) * 16f
            val emberX = (e.x * w) + xSway

            // Fade out as embers rise higher
            val heightAlpha = (emberY / h).coerceIn(0.1f, 0.9f)
            val emberColor = if (e.gold) {
                Color(0xFFE2B774).copy(alpha = 0.65f * heightAlpha)
            } else {
                Color(0xFFE07A5F).copy(alpha = 0.75f * heightAlpha)
            }

            drawCircle(
                color = emberColor,
                radius = e.r,
                center = Offset(emberX, emberY)
            )
        }
    }
}

@Composable
private fun MatrixRainBackground(animate: Boolean) {
    val progress = if (animate) {
        val transition = rememberInfiniteTransition(label = "matrix_rain")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rain_fall"
        )
        anim
    } else 0.5f

    val columns = remember {
        (0..24).map { i ->
            val xRatio = (i + 0.5f) / 25f
            val speed = 0.6f + (i * 17 % 20) / 20f
            val offset = (i * 37 % 100) / 100f
            val dropCount = 8 + (i * 7 % 8)
            object {
                val x = xRatio
                val s = speed
                val off = offset
                val drops = dropCount
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(Color(0xFF070B08))

        for (col in columns) {
            val cx = col.x * w
            val currentProgress = (col.off + progress * col.s) % 1f
            val headY = currentProgress * (h + 300f) - 150f

            for (d in 0 until col.drops) {
                val dropY = headY - (d * 18f)
                if (dropY in 0f..h) {
                    val alpha = if (d == 0) 0.95f else (1f - (d.toFloat() / col.drops)).coerceIn(0.1f, 0.7f)
                    val color = if (d == 0) {
                        Color(0xFFE0FFEA)
                    } else {
                        Color(0xFF38B26B).copy(alpha = alpha * 0.7f)
                    }
                    drawCircle(
                        color = color,
                        radius = if (d == 0) 2.6f else 1.8f,
                        center = Offset(cx, dropY)
                    )
                }
            }
        }
    }
}

@Composable
private fun VortexSingularityBackground(animate: Boolean) {
    val angleProgress = if (animate) {
        val transition = rememberInfiniteTransition(label = "singularity_vortex")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vortex_rotation"
        )
        anim
    } else 0f

    val particles = remember {
        (0..48).map { i ->
            val baseRadiusRatio = 0.15f + (i / 48f) * 0.75f
            val initialAngle = (i * 47 % 360) * (PI.toFloat() / 180f)
            val speedFactor = 1.4f / (baseRadiusRatio + 0.2f) // Kepler-like: closer orbits move faster
            val particleSize = 1.2f + (i * 11 % 10) / 5f
            val isAccent = i % 3 == 0
            object {
                val rRatio = baseRadiusRatio
                val ang0 = initialAngle
                val spd = speedFactor
                val size = particleSize
                val accent = isAccent
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val maxR = (w.coerceAtMost(h) / 2f) * 0.95f

        drawRect(Color(0xFF090A0E))

        // Center event horizon & accretion glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x559B51E0), Color(0x224A154B), Color.Transparent),
                center = Offset(cx, cy),
                radius = maxR * 0.5f
            ),
            center = Offset(cx, cy),
            radius = maxR * 0.5f
        )

        for (p in particles) {
            val currentAngle = p.ang0 + (angleProgress * p.spd)
            val r = p.rRatio * maxR
            val px = cx + r * kotlin.math.cos(currentAngle.toDouble()).toFloat()
            val py = cy + r * kotlin.math.sin(currentAngle.toDouble()).toFloat()

            val alpha = (1f - (p.rRatio * 0.5f)).coerceIn(0.25f, 0.9f)
            val color = if (p.accent) {
                Color(0xFFD29BFF).copy(alpha = alpha)
            } else {
                Color(0xFF6C8CFF).copy(alpha = alpha * 0.7f)
            }

            drawCircle(
                color = color,
                radius = p.size,
                center = Offset(px, py)
            )
        }
    }
}

@Composable
private fun DeepSeaBackground(animate: Boolean) {
    val pulse = if (animate) {
        val transition = rememberInfiniteTransition(label = "deep_sea_pulse")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "jelly_drift"
        )
        anim
    } else 0f

    val creatures = remember {
        listOf(
            // xRatio, yRatio, scale, phaseOffset
            Triple(0.22f, 0.35f, 0.9f),
            Triple(0.78f, 0.60f, 0.75f),
            Triple(0.50f, 0.78f, 1.1f)
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Deep abyssal ocean gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF050B14), Color(0xFF081220), Color(0xFF03070D))
            )
        )

        for ((idx, creature) in creatures.withIndex()) {
            val (xR, yR, scale) = creature
            val localPulse = pulse + idx * 1.5f
            val bellBounce = sin(localPulse.toDouble()).toFloat() * 12f * scale
            val cx = xR * w
            val cy = yR * h + bellBounce
            val bellRadius = 38f * scale

            // Bioluminescent glow around creature
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3500E5FF), Color(0x10006688), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = bellRadius * 2.2f
                ),
                center = Offset(cx, cy),
                radius = bellRadius * 2.2f
            )

            // Jellyfish dome
            drawArc(
                color = Color(0x8054E8FF),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                style = Stroke(width = 2.5f),
                topLeft = Offset(cx - bellRadius, cy - bellRadius),
                size = Size(bellRadius * 2, bellRadius * 2)
            )

            // Trailing flowing tentacles
            val tentacleSpread = bellRadius * 0.7f
            for (t in -2..2) {
                val tx = cx + t * (tentacleSpread / 2f)
                val tentaclePath = Path().apply {
                    moveTo(tx, cy)
                    val waveOffset = sin(localPulse + t * 0.8f) * 10f
                    quadraticTo(
                        tx + waveOffset, cy + bellRadius * 1.2f,
                        tx - waveOffset * 0.5f, cy + bellRadius * 2.5f
                    )
                }
                drawPath(
                    path = tentaclePath,
                    color = Color(0x4038D8FF),
                    style = Stroke(width = 1.4f)
                )
            }
        }
    }
}

