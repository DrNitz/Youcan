package com.drnitz.youcan.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.core.util.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class RainParticle(
    val xRatio: Float,
    val startYRatio: Float,
    val length: Float,
    val speed: Float,
    val alpha: Float,
    val delay: Float
)

@Composable
fun ThemeSwitch(
    theme: String,
    onThemeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    defaultEffect: String = "rain",
    width: Dp = 82.dp,
    height: Dp = 42.dp
) {
    ThemeSwitch(
        isDark = theme.equals("dark", ignoreCase = true),
        onThemeChange = { isDark: Boolean -> onThemeChange(if (isDark) "dark" else "light") },
        modifier = modifier,
        defaultEffect = defaultEffect,
        width = width,
        height = height
    )
}

@Composable
fun ThemeSwitch(
    isDark: Boolean,
    onThemeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    defaultEffect: String = "rain",
    width: Dp = 82.dp,
    height: Dp = 42.dp
) {
    val haptic = rememberHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    var effectTrigger by remember { mutableIntStateOf(0) }
    val rainAnim = remember { Animatable(0f) }

    LaunchedEffect(isDark) {
        if (effectTrigger > 0 && defaultEffect == "rain") {
            rainAnim.snapTo(0f)
            rainAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 950, easing = LinearEasing)
            )
        }
    }

    val thumbProgress by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ThemeThumbOffset"
    )

    val thumbScale by animateFloatAsState(
        targetValue = if (thumbProgress in 0.15f..0.85f) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "ThemeThumbScale"
    )

    val rotation by animateFloatAsState(
        targetValue = if (isDark) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ThemeIconRotation"
    )

    val trackColor by animateColorAsState(
        targetValue = if (isDark) Color(0xFF141923) else Color(0xFFE2E8F0),
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "ThemeTrackColor"
    )

    val outlineColor by animateColorAsState(
        targetValue = if (isDark) Color(0x3338BDF8) else Color(0x1F000000),
        animationSpec = tween(320),
        label = "ThemeOutlineColor"
    )

    val particles = remember {
        val rand = Random(42)
        List(24) {
            RainParticle(
                xRatio = rand.nextFloat(),
                startYRatio = -0.35f + rand.nextFloat() * 0.45f,
                length = 10f + rand.nextFloat() * 16f,
                speed = 1.0f + rand.nextFloat() * 1.5f,
                alpha = 0.35f + rand.nextFloat() * 0.55f,
                delay = rand.nextFloat() * 0.35f
            )
        }
    }

    val thumbSize = height - 8.dp
    val maxTravel = width - thumbSize - 8.dp

    Box(
        modifier = modifier
            .size(width, height)
            .clip(RoundedCornerShape(height / 2))
            .drawBehind {
                drawRect(trackColor)
                drawRoundRect(
                    color = outlineColor,
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius((height / 2).toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.toggleCheck()
                effectTrigger++
                onThemeChange(!isDark)
            }
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            if (thumbProgress < 0.6f) {
                val starsAlpha = (1f - thumbProgress / 0.6f).coerceIn(0f, 1f) * 0.55f
                val starCol = Color(0xFF64748B).copy(alpha = starsAlpha)
                drawCircle(starCol, 1.2.dp.toPx(), Offset(w * 0.68f, h * 0.35f))
                drawCircle(starCol, 1.6.dp.toPx(), Offset(w * 0.82f, h * 0.62f))
                drawCircle(starCol, 1.0.dp.toPx(), Offset(w * 0.74f, h * 0.75f))
            }

            if (thumbProgress > 0.4f) {
                val dayAlpha = ((thumbProgress - 0.4f) / 0.6f).coerceIn(0f, 1f) * 0.45f
                val rayCol = Color(0xFFFBBF24).copy(alpha = dayAlpha)
                drawCircle(rayCol, 1.4.dp.toPx(), Offset(w * 0.22f, h * 0.32f))
                drawCircle(rayCol, 1.0.dp.toPx(), Offset(w * 0.32f, h * 0.68f))
            }

            val p = rainAnim.value
            if (p > 0f && p < 1f) {
                val rainBaseColor = if (isDark) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                val slantX = 6.dp.toPx()

                particles.forEach { drop ->
                    val localP = ((p - drop.delay) / (1f - drop.delay)).coerceIn(0f, 1f)
                    if (localP > 0f) {
                        val currentY = (drop.startYRatio + localP * (1.3f * drop.speed)) * h
                        val currentX = drop.xRatio * w + localP * slantX

                        val dropAlpha = if (localP < 0.8f) {
                            drop.alpha
                        } else {
                            drop.alpha * (1f - (localP - 0.8f) / 0.2f)
                        }

                        if (currentY in -20f..(h + 10f)) {
                            drawLine(
                                color = rainBaseColor.copy(alpha = dropAlpha.coerceIn(0f, 1f)),
                                start = Offset(currentX, currentY),
                                end = Offset(currentX + slantX * 0.35f, currentY + drop.length.dp.toPx()),
                                strokeWidth = 1.3.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            if (currentY >= h * 0.78f && localP > 0.7f) {
                                val splashProgress = (localP - 0.7f) / 0.3f
                                val rippleRadius = (splashProgress * 5.dp.toPx()).coerceAtLeast(0.5f)
                                val splashAlpha = (1f - splashProgress) * drop.alpha * 0.8f
                                drawOval(
                                    color = rainBaseColor.copy(alpha = splashAlpha.coerceIn(0f, 1f)),
                                    topLeft = Offset(currentX - rippleRadius, (h - 2.dp.toPx()) - rippleRadius * 0.4f),
                                    size = Size(rippleRadius * 2, rippleRadius * 0.8f),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }

        val travelOffset = maxTravel * thumbProgress
        Box(
            modifier = Modifier
                .offset(x = travelOffset)
                .size(thumbSize)
                .scale(thumbScale)
                .clip(CircleShape)
                .graphicsLayer { rotationZ = rotation }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                if (thumbProgress < 0.5f) {
                    val sunFraction = 1f - thumbProgress * 2f
                    val sunColor = Color(0xFFF59E0B)
                    val glowColor = Color(0xFFFBBF24)

                    drawCircle(
                        color = glowColor.copy(alpha = 0.95f * sunFraction),
                        radius = radius * 0.92f,
                        center = center
                    )
                    drawCircle(
                        color = sunColor.copy(alpha = sunFraction),
                        radius = radius * 0.55f,
                        center = center
                    )

                    val rayCount = 8
                    val rayLength = radius * 0.28f
                    val rayStart = radius * 0.68f
                    for (i in 0 until rayCount) {
                        val angle = (i * (360f / rayCount)) * (Math.PI / 180f)
                        val startX = center.x + (cos(angle) * rayStart).toFloat()
                        val startY = center.y + (sin(angle) * rayStart).toFloat()
                        val endX = center.x + (cos(angle) * (rayStart + rayLength)).toFloat()
                        val endY = center.y + (sin(angle) * (rayStart + rayLength)).toFloat()
                        drawLine(
                            color = sunColor.copy(alpha = sunFraction),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    val moonFraction = (thumbProgress - 0.5f) * 2f
                    val moonBgColor = Color(0xFF1E293B)
                    val moonCrescentColor = Color(0xFFF1F5F9)

                    drawCircle(
                        color = moonBgColor.copy(alpha = moonFraction),
                        radius = radius * 0.92f,
                        center = center
                    )

                    val outerRadius = radius * 0.52f
                    val outerPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                center.x - outerRadius,
                                center.y - outerRadius,
                                center.x + outerRadius,
                                center.y + outerRadius
                            )
                        )
                    }

                    val cutRadius = radius * 0.46f
                    val cutOffset = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f)
                    val cutPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                cutOffset.x - cutRadius,
                                cutOffset.y - cutRadius,
                                cutOffset.x + cutRadius,
                                cutOffset.y + cutRadius
                            )
                        )
                    }

                    val crescent = Path().apply {
                        op(outerPath, cutPath, PathOperation.Difference)
                    }

                    drawPath(
                        path = crescent,
                        color = moonCrescentColor.copy(alpha = moonFraction)
                    )

                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.85f * moonFraction),
                        radius = 1.3.dp.toPx(),
                        center = Offset(center.x + radius * 0.38f, center.y - radius * 0.22f)
                    )
                }
            }
        }
    }
}
