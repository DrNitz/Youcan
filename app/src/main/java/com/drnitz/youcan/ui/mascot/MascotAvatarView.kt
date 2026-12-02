package com.drnitz.youcan.ui.mascot

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.drnitz.youcan.R
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotPrebuiltAssets
import com.drnitz.youcan.domain.model.MascotReactionIcon
import com.drnitz.youcan.domain.model.MascotTapAnimation
import com.drnitz.youcan.domain.model.MascotTapReaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders a truly transparent-background mascot (prebuilt character or custom ONNX PNG)
 * with no enclosing box or circle, optional idle breathing motion, reduced-motion support,
 * keyboard focus support, and interactive click animations plus floating reaction pop-ups.
 */
@Composable
fun MascotAvatar(
    mascot: MascotItem,
    size: Dp = 88.dp,
    animateBreathing: Boolean = true,
    reducedMotion: Boolean = false,
    showStageBackdrop: Boolean = false,
    tapTrigger: Int = 0,
    tapAnimation: MascotTapAnimation = MascotTapAnimation.BOUNCE_HOP,
    tapPopBadge: String? = null,
    tapPopIcon: MascotReactionIcon = MascotReactionIcon.PAW,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val systemAnimatorOff by produceState(initialValue = false, context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            }.getOrDefault(false)
        }
    }
    val allowMotion = animateBreathing && !reducedMotion && !systemAnimatorOff

    val breathProgress: Float
    val idleSway: Float
    if (allowMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "MascotBreath")
        val breath by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "MascotBreathProgress"
        )
        val sway by infiniteTransition.animateFloat(
            initialValue = -1.2f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "MascotIdleSway"
        )
        breathProgress = breath
        idleSway = sway
    } else {
        breathProgress = 0f
        idleSway = 0f
    }

    val tapOffsetY = remember { Animatable(0f) }
    val tapScaleX = remember { Animatable(1f) }
    val tapScaleY = remember { Animatable(1f) }
    val tapRotation = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val badgeAlpha = remember { Animatable(0f) }
    val badgeLift = remember { Animatable(0f) }
    var isKeyboardFocused by remember { mutableStateOf(false) }

    LaunchedEffect(tapTrigger) {
        if (tapTrigger <= 0) return@LaunchedEffect
        coroutineScope {
            if (!reducedMotion && !systemAnimatorOff) {
                launch {
                    burstProgress.snapTo(0f)
                    burstProgress.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
                }
            }

            if (!tapPopBadge.isNullOrBlank()) {
                launch {
                    badgeAlpha.snapTo(1f)
                    badgeLift.snapTo(0f)
                    launch {
                        badgeLift.animateTo(
                            1f,
                            spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                    delay(1150)
                    badgeAlpha.animateTo(0f, tween(280))
                }
            }

            if (reducedMotion || systemAnimatorOff) {
                return@coroutineScope
            }

            when (tapAnimation) {
                MascotTapAnimation.BOUNCE_HOP -> {
                    tapScaleX.animateTo(1.10f, tween(70))
                    tapScaleY.animateTo(0.89f, tween(70))
                    tapOffsetY.animateTo(-18f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                    launch { tapScaleX.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
                    launch { tapScaleY.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
                    tapOffsetY.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
                }
                MascotTapAnimation.WIGGLE_TILT -> {
                    launch {
                        tapScaleX.animateTo(1.09f, tween(90))
                        tapScaleX.animateTo(1f, spring(dampingRatio = 0.6f))
                    }
                    launch {
                        tapScaleY.animateTo(1.09f, tween(90))
                        tapScaleY.animateTo(1f, spring(dampingRatio = 0.6f))
                    }
                    tapRotation.animateTo(-10f, tween(75))
                    tapRotation.animateTo(9f, tween(85))
                    tapRotation.animateTo(-5f, tween(75))
                    tapRotation.animateTo(0f, spring(dampingRatio = 0.5f))
                }
                MascotTapAnimation.PURR_DOUBLE_BOP -> {
                    repeat(2) {
                        launch { tapScaleY.animateTo(0.93f, tween(65)) }
                        tapOffsetY.animateTo(-11f, tween(110, easing = FastOutSlowInEasing))
                        launch { tapScaleY.animateTo(1.04f, tween(70)) }
                        tapOffsetY.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
                    }
                    tapScaleY.animateTo(1f, spring(dampingRatio = 0.6f))
                }
                MascotTapAnimation.SPIN_SPARKLE -> {
                    launch {
                        tapScaleX.animateTo(1.15f, tween(110))
                        tapScaleX.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
                    }
                    launch {
                        tapScaleY.animateTo(1.15f, tween(110))
                        tapScaleY.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
                    }
                    tapRotation.animateTo(-12f, tween(100))
                    tapRotation.animateTo(12f, tween(130))
                    tapRotation.animateTo(0f, spring(dampingRatio = 0.5f))
                }
            }
        }
    }

    val motionModifier = Modifier.graphicsLayer {
        val breathOffset = if (allowMotion) -2.5.dp.toPx() * breathProgress else 0f
        val breathScaleY = if (allowMotion) 1f + (0.016f * breathProgress) else 1f
        val breathScaleX = if (allowMotion) 1f - (0.008f * breathProgress) else 1f
        val swayDeg = if (allowMotion) idleSway else 0f

        translationY = breathOffset + tapOffsetY.value.dp.toPx()
        scaleX = breathScaleX * tapScaleX.value
        scaleY = breathScaleY * tapScaleY.value
        rotationZ = swayDeg + tapRotation.value
    }

    val customFileMeta by produceState<Pair<File, Long>?>(initialValue = null, mascot.imagePath) {
        val rawPath = mascot.imagePath?.takeUnless { it.startsWith("prebuilt://") }
        value = if (rawPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val f = File(rawPath)
                if (f.exists()) f to f.lastModified() else null
            }
        }
    }
    val customFile = customFileMeta?.first
    val customFileMtime = customFileMeta?.second ?: 0L

    val tapModifier = if (onTap != null) {
        Modifier
            .onFocusChanged { state -> isKeyboardFocused = state.isFocused }
            .focusable()
            .then(
                if (isKeyboardFocused) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .semantics {
                role = Role.Button
                contentDescription = "Interact with ${mascot.name}"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(tapModifier),
        contentAlignment = Alignment.Center
    ) {
        if (showStageBackdrop) {
            val matColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
            val matAccentColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            val floorShadowColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val haloRadius = this.size.minDimension * 0.41f
                val haloCenter = Offset(center.x, center.y + this.size.height * 0.04f)
                drawCircle(
                    color = matColor,
                    radius = haloRadius,
                    center = haloCenter
                )
                drawCircle(
                    color = matAccentColor,
                    radius = haloRadius * 0.86f,
                    center = haloCenter
                )
                val ovalW = this.size.width * 0.54f
                val ovalH = this.size.height * 0.075f
                drawOval(
                    color = floorShadowColor,
                    topLeft = Offset(center.x - ovalW * 0.5f, this.size.height * 0.90f - ovalH * 0.5f),
                    size = Size(ovalW, ovalH)
                )
            }
        }

        if (tapTrigger > 0 && !reducedMotion && !systemAnimatorOff && burstProgress.value in 0.01f..0.99f) {
            val primaryColor = MaterialTheme.colorScheme.primary
            val tertiaryColor = MaterialTheme.colorScheme.tertiary
            val secondaryColor = MaterialTheme.colorScheme.secondary
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = burstProgress.value
                val radiusMax = this.size.minDimension * 0.56f
                val alpha = (1f - p).coerceIn(0f, 1f)
                val colors = listOf(primaryColor, tertiaryColor, secondaryColor)
                val count = 8
                for (i in 0 until count) {
                    val angleRad = (i * (360f / count) + (tapTrigger * 23f)) * (Math.PI / 180.0)
                    val dist = radiusMax * (0.35f + 0.65f * p)
                    val cx = center.x + (cos(angleRad) * dist).toFloat()
                    val cy = center.y + (sin(angleRad) * dist).toFloat()
                    val dotRadius = (4.5.dp.toPx() * (1f - 0.55f * p)).coerceAtLeast(1.5f)
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = alpha * 0.85f),
                        radius = dotRadius,
                        center = Offset(cx, cy)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(motionModifier),
            contentAlignment = Alignment.Center
        ) {
            when {
                mascot.imagePath == MascotPrebuiltAssets.CAT_URI -> {
                    Image(
                        painter = painterResource(id = R.drawable.mascot_prebuilt_cat),
                        contentDescription = mascot.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                mascot.isPrebuilt || customFile == null -> {
                    Image(
                        painter = painterResource(id = R.drawable.mascot_prebuilt_coach),
                        contentDescription = mascot.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    val request = remember(customFile.absolutePath, customFileMtime) {
                        ImageRequest.Builder(context)
                            .data(customFile)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = mascot.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (!tapPopBadge.isNullOrBlank() && badgeAlpha.value > 0.02f) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(0, (-12 - (badgeLift.value * 18f)).dp.roundToPx())
                    }
                    .graphicsLayer {
                        alpha = badgeAlpha.value
                        val s = 0.80f + (0.20f * badgeLift.value)
                        scaleX = s
                        scaleY = s
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = reactionIconVector(tapPopIcon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = tapPopBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

private fun reactionIconVector(icon: MascotReactionIcon): ImageVector = when (icon) {
    MascotReactionIcon.PAW -> Icons.Rounded.Pets
    MascotReactionIcon.BOLT -> Icons.Rounded.Bolt
    MascotReactionIcon.SPA -> Icons.Rounded.Spa
    MascotReactionIcon.HEART -> Icons.Rounded.Favorite
    MascotReactionIcon.SHIELD -> Icons.Rounded.Security
    MascotReactionIcon.TIMER -> Icons.Rounded.Timer
    MascotReactionIcon.CHAT -> Icons.Rounded.ChatBubbleOutline
    MascotReactionIcon.STRENGTH -> Icons.Rounded.FitnessCenter
}

enum class MascotBubbleTailPlacement {
    BOTTOM,
    START,
    NONE
}

/**
 * Cute, compact organic cloud thought bubble with subtle hand-inked double accent strokes
 * and trailing thought circles pointing either down toward a stacked mascot (BOTTOM)
 * or toward the start edge (START).
 */
@Composable
fun MascotSpeechBubble(
    speakerName: String = "",
    speakerRole: String? = null,
    message: String,
    modifier: Modifier = Modifier,
    animateEntrance: Boolean = false,
    isCustomMessage: Boolean = false,
    tailPlacement: MascotBubbleTailPlacement = MascotBubbleTailPlacement.BOTTOM,
    maxBubbleWidth: Dp = 248.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    borderColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
    onClick: (() -> Unit)? = null
) {
    // Kept in signature for source compatibility with callers; rendered uncluttered like a real cloud bubble.
    @Suppress("UNUSED_VARIABLE")
    val roleRef = speakerRole
    @Suppress("UNUSED_VARIABLE")
    val customRef = isCustomMessage

    val popProgress = remember(animateEntrance) { Animatable(if (animateEntrance) 0f else 1f) }
    LaunchedEffect(animateEntrance, message) {
        if (animateEntrance) {
            popProgress.snapTo(0.88f)
            popProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    var isFocused by remember { mutableStateOf(false) }
    val shadowColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.09f)
    val accentStrokeColor = borderColor.copy(alpha = 0.48f)

    val clickModifier = if (onClick != null) {
        Modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .then(
                if (isFocused) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                } else {
                    Modifier
                }
            )
            .semantics {
                role = Role.Button
                contentDescription = if (speakerName.isNotBlank()) {
                    "$speakerName says: $message"
                } else {
                    message
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    } else {
        Modifier
    }

    val startPadding = when (tailPlacement) {
        MascotBubbleTailPlacement.START -> 32.dp
        MascotBubbleTailPlacement.BOTTOM, MascotBubbleTailPlacement.NONE -> 22.dp
    }
    val bottomPadding = when (tailPlacement) {
        MascotBubbleTailPlacement.BOTTOM -> 32.dp
        MascotBubbleTailPlacement.START -> 24.dp
        MascotBubbleTailPlacement.NONE -> 20.dp
    }
    val minHeightDp = when (tailPlacement) {
        MascotBubbleTailPlacement.BOTTOM -> 84.dp
        MascotBubbleTailPlacement.START -> 74.dp
        MascotBubbleTailPlacement.NONE -> 68.dp
    }

    Box(
        modifier = modifier
            .widthIn(min = 144.dp, max = maxBubbleWidth)
            .defaultMinSize(minHeight = minHeightDp)
            .graphicsLayer {
                if (animateEntrance) {
                    val p = popProgress.value
                    scaleX = p
                    scaleY = p
                    alpha = ((p - 0.88f) / 0.12f).coerceIn(0f, 1f)
                    transformOrigin = if (tailPlacement == MascotBubbleTailPlacement.BOTTOM) {
                        TransformOrigin(0.5f, 0.92f)
                    } else {
                        TransformOrigin(0.08f, 0.75f)
                    }
                }
            }
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            val isRtl = layoutDirection == LayoutDirection.Rtl
            fun mapX(x: Float): Float = if (isRtl) w - x else x
            fun mappedOval(left: Float, top: Float, right: Float, bottom: Float): Path {
                val l = if (isRtl) w - right else left
                val r = if (isRtl) w - left else right
                return Path().apply { addOval(Rect(l, top, r, bottom)) }
            }

            val tailStartReserve = if (tailPlacement == MascotBubbleTailPlacement.START) {
                15.dp.toPx().coerceAtMost(w * 0.14f)
            } else {
                3.dp.toPx()
            }
            val tailBottomReserve = when (tailPlacement) {
                MascotBubbleTailPlacement.BOTTOM -> 19.dp.toPx().coerceAtMost(h * 0.25f)
                MascotBubbleTailPlacement.START -> 10.dp.toPx().coerceAtMost(h * 0.16f)
                MascotBubbleTailPlacement.NONE -> 4.dp.toPx()
            }
            val padEdge = 3.dp.toPx()

            val cLeft = tailStartReserve
            val cTop = padEdge
            val cRight = (w - padEdge).coerceAtLeast(cLeft + 24f)
            val cBottom = (h - tailBottomReserve).coerceAtLeast(cTop + 24f)
            val cw = cRight - cLeft
            val ch = cBottom - cTop

            // Core interior ensures short wrapped text stays cleanly inside the plump cloud
            val coreLeft = if (isRtl) w - (cRight - cw * 0.08f) else cLeft + cw * 0.08f
            val coreRight = if (isRtl) w - (cLeft + cw * 0.08f) else cRight - cw * 0.08f
            val coreRect = Rect(
                left = coreLeft,
                top = cTop + ch * 0.14f,
                right = coreRight,
                bottom = cBottom - ch * 0.13f
            )
            var cloudPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = coreRect,
                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                    )
                )
            }

            // Full pillowy cloud lobes tailored for cute rounded proportions
            val lobes = listOf(
                mappedOval(cLeft, cTop + ch * 0.22f, cLeft + cw * 0.36f, cTop + ch * 0.86f),
                mappedOval(cLeft + cw * 0.10f, cTop, cLeft + cw * 0.56f, cTop + ch * 0.64f),
                mappedOval(cLeft + cw * 0.42f, cTop + ch * 0.02f, cLeft + cw * 0.86f, cTop + ch * 0.64f),
                mappedOval(cLeft + cw * 0.64f, cTop + ch * 0.20f, cRight, cTop + ch * 0.78f),
                mappedOval(cLeft + cw * 0.48f, cTop + ch * 0.40f, cLeft + cw * 0.94f, cBottom),
                mappedOval(cLeft + cw * 0.16f, cTop + ch * 0.42f, cLeft + cw * 0.62f, cBottom + ch * 0.02f),
                mappedOval(cLeft + cw * 0.05f, cTop + ch * 0.08f, cLeft + cw * 0.38f, cTop + ch * 0.56f)
            )
            lobes.forEach { lobe ->
                cloudPath = Path.combine(PathOperation.Union, cloudPath, lobe)
            }

            val shadowOffsetPx = 2.5.dp.toPx()
            withTransform({ translate(left = 0f, top = shadowOffsetPx) }) {
                drawPath(path = cloudPath, color = shadowColor)
            }

            drawPath(path = cloudPath, color = containerColor)
            drawPath(
                path = cloudPath,
                color = borderColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Delicate secondary sketch arcs matching hand-drawn cloud reference
            val sketchStroke = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
            fun arcRect(left: Float, top: Float, right: Float, bottom: Float): Pair<Offset, Size> {
                val l = min(mapX(left), mapX(right))
                val r = kotlin.math.max(mapX(left), mapX(right))
                return Offset(l, top) to Size(r - l, bottom - top)
            }

            val (tlTopLeft, tlSize) = arcRect(
                cLeft + cw * 0.13f,
                cTop + 3.dp.toPx(),
                cLeft + cw * 0.53f,
                cTop + ch * 0.60f
            )
            drawArc(
                color = accentStrokeColor,
                startAngle = if (isRtl) 295f else 205f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = tlTopLeft,
                size = tlSize,
                style = sketchStroke
            )

            val (trTopLeft, trSize) = arcRect(
                cLeft + cw * 0.45f,
                cTop + ch * 0.05f,
                cLeft + cw * 0.84f,
                cTop + ch * 0.62f
            )
            drawArc(
                color = accentStrokeColor,
                startAngle = if (isRtl) 215f else 285f,
                sweepAngle = 46f,
                useCenter = false,
                topLeft = trTopLeft,
                size = trSize,
                style = sketchStroke
            )

            when (tailPlacement) {
                MascotBubbleTailPlacement.BOTTOM -> {
                    val bigCenter = Offset(mapX(cLeft + cw * 0.44f), cBottom + 5.dp.toPx())
                    val bigRx = 6.dp.toPx()
                    val bigRy = 4.8.dp.toPx()
                    val bigTopLeft = Offset(bigCenter.x - bigRx, bigCenter.y - bigRy)
                    val bigSize = Size(bigRx * 2f, bigRy * 2f)
                    drawOval(color = shadowColor, topLeft = bigTopLeft.copy(y = bigTopLeft.y + 1.5.dp.toPx()), size = bigSize)
                    drawOval(color = containerColor, topLeft = bigTopLeft, size = bigSize)
                    drawOval(color = borderColor, topLeft = bigTopLeft, size = bigSize, style = Stroke(width = 1.8.dp.toPx()))

                    val smallCenter = Offset(mapX(cLeft + cw * 0.49f), cBottom + 13.5.dp.toPx())
                    val smallRx = 3.8.dp.toPx()
                    val smallRy = 3.1.dp.toPx()
                    val smallTopLeft = Offset(smallCenter.x - smallRx, smallCenter.y - smallRy)
                    val smallSize = Size(smallRx * 2f, smallRy * 2f)
                    drawOval(color = containerColor, topLeft = smallTopLeft, size = smallSize)
                    drawOval(color = borderColor, topLeft = smallTopLeft, size = smallSize, style = Stroke(width = 1.6.dp.toPx()))
                }
                MascotBubbleTailPlacement.START -> {
                    val bigCenter = Offset(mapX(cLeft + 4.dp.toPx()), h - 9.5.dp.toPx())
                    val bigRx = 6.dp.toPx()
                    val bigRy = 4.8.dp.toPx()
                    val bigTopLeft = Offset(bigCenter.x - bigRx, bigCenter.y - bigRy)
                    val bigSize = Size(bigRx * 2f, bigRy * 2f)
                    drawOval(color = shadowColor, topLeft = bigTopLeft.copy(y = bigTopLeft.y + 1.5.dp.toPx()), size = bigSize)
                    drawOval(color = containerColor, topLeft = bigTopLeft, size = bigSize)
                    drawOval(color = borderColor, topLeft = bigTopLeft, size = bigSize, style = Stroke(width = 1.8.dp.toPx()))

                    val smallCenter = Offset(mapX(5.5.dp.toPx()), h - 4.dp.toPx())
                    val smallRx = 3.6.dp.toPx()
                    val smallRy = 3.0.dp.toPx()
                    val smallTopLeft = Offset(smallCenter.x - smallRx, smallCenter.y - smallRy)
                    val smallSize = Size(smallRx * 2f, smallRy * 2f)
                    drawOval(color = containerColor, topLeft = smallTopLeft, size = smallSize)
                    drawOval(color = borderColor, topLeft = smallTopLeft, size = smallSize, style = Stroke(width = 1.6.dp.toPx()))
                }
                MascotBubbleTailPlacement.NONE -> Unit
            }
        }

        AnimatedContent(
            targetState = message,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "CloudBubbleText",
            modifier = Modifier.padding(
                start = startPadding,
                end = 22.dp,
                top = 18.dp,
                bottom = bottomPadding
            )
        ) { currentText ->
            Text(
                text = currentText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Companion stage placing the cute cloud thought bubble directly on top of a grounded mascot cutout.
 */
@Composable
fun MascotSpeechCompanion(
    mascot: MascotItem,
    message: String,
    avatarSize: Dp = 156.dp,
    maxBubbleWidth: Dp = 248.dp,
    animateBubble: Boolean = false,
    reducedMotion: Boolean = false,
    tapCount: Int = 0,
    tapReaction: MascotTapReaction? = null,
    onMascotClick: (() -> Unit)? = null,
    onBubbleClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MascotSpeechBubble(
            speakerName = mascot.name,
            speakerRole = mascot.relationship.label,
            message = message,
            animateEntrance = animateBubble && !reducedMotion,
            isCustomMessage = mascot.resolvedCustomMessages.isNotEmpty() && tapCount == 0,
            tailPlacement = MascotBubbleTailPlacement.BOTTOM,
            maxBubbleWidth = maxBubbleWidth,
            onClick = onBubbleClick
        )

        Spacer(modifier = Modifier.height(2.dp))

        MascotAvatar(
            mascot = mascot,
            size = avatarSize,
            animateBreathing = true,
            reducedMotion = reducedMotion,
            showStageBackdrop = true,
            tapTrigger = tapCount,
            tapAnimation = tapReaction?.animationStyle ?: MascotTapAnimation.BOUNCE_HOP,
            tapPopBadge = tapReaction?.popBadge,
            tapPopIcon = tapReaction?.popIcon ?: MascotReactionIcon.CHAT,
            onTap = onMascotClick
        )
    }
}
