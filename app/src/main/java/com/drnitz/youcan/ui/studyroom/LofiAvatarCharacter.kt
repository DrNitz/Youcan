package com.drnitz.youcan.ui.studyroom

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Cozy Lofi Anime studying girl avatar with gentle idle breathing animation,
 * headphones, and study posture.
 */
@Composable
fun LofiAvatarCharacter(
    isStudying: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "AvatarBreathing")
    val breathOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BreathY"
    )

    Box(
        modifier = modifier.size(width = 120.dp, height = 150.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 120.dp, height = 150.dp)
                .offset(y = breathOffset.dp)
        ) {
            val w = size.width
            val h = size.height

            // 1. Cozy study chair back
            drawRoundRect(
                color = Color(0xFF2C2420),
                topLeft = Offset(w * 0.18f, h * 0.35f),
                size = Size(w * 0.64f, h * 0.60f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(14f, 14f)
            )

            // 2. Character Torso / Oversized Cozy Sweater
            val sweaterColor = Color(0xFF708B75) // Cozy sage / matcha knit sweater
            val sweaterShadow = Color(0xFF536A58)

            val torsoPath = Path().apply {
                moveTo(w * 0.30f, h * 0.58f)
                cubicTo(w * 0.22f, h * 0.72f, w * 0.20f, h * 0.90f, w * 0.22f, h * 0.98f)
                lineTo(w * 0.78f, h * 0.98f)
                cubicTo(w * 0.80f, h * 0.90f, w * 0.78f, h * 0.72f, w * 0.70f, h * 0.58f)
                close()
            }
            drawPath(torsoPath, sweaterColor)

            // Sweater collar & folds
            drawPath(
                Path().apply {
                    moveTo(w * 0.40f, h * 0.55f)
                    lineTo(w * 0.50f, h * 0.62f)
                    lineTo(w * 0.60f, h * 0.55f)
                },
                sweaterShadow,
                style = Stroke(width = 3.5f)
            )

            // 3. Hair (Ponytail and base)
            val hairColor = Color(0xFF382923) // Deep chestnut brown
            val hairHighlight = Color(0xFF5A443A)

            // Ponytail flowing behind
            drawOval(
                color = hairColor,
                topLeft = Offset(w * 0.22f, h * 0.25f),
                size = Size(w * 0.25f, h * 0.38f)
            )

            // 4. Neck & Face (soft skin tone)
            val skinTone = Color(0xFFFFDFC4)
            val skinShadow = Color(0xFFF0C7A6)

            // Neck
            drawRect(
                color = skinShadow,
                topLeft = Offset(w * 0.44f, h * 0.46f),
                size = Size(w * 0.12f, h * 0.12f)
            )

            // Head / Face tilted downward toward study desk
            drawOval(
                color = skinTone,
                topLeft = Offset(w * 0.35f, h * 0.22f),
                size = Size(w * 0.30f, h * 0.30f)
            )

            // Soft blush on cheek
            drawCircle(
                color = Color(0xFFFFB4A2).copy(alpha = 0.60f),
                radius = 4f,
                center = Offset(w * 0.54f, h * 0.40f)
            )

            // Closed/focused study eyelid
            drawLine(
                color = Color(0xFF4A3728),
                start = Offset(w * 0.51f, h * 0.35f),
                end = Offset(w * 0.57f, h * 0.36f),
                strokeWidth = 2.0f
            )

            // Main hair fringe / bangs
            val bangsPath = Path().apply {
                moveTo(w * 0.34f, h * 0.24f)
                cubicTo(w * 0.40f, h * 0.16f, w * 0.60f, h * 0.16f, w * 0.66f, h * 0.24f)
                cubicTo(w * 0.64f, h * 0.33f, w * 0.58f, h * 0.34f, w * 0.52f, h * 0.28f)
                cubicTo(w * 0.46f, h * 0.35f, w * 0.38f, h * 0.33f, w * 0.34f, h * 0.24f)
                close()
            }
            drawPath(bangsPath, hairColor)

            // 5. Over-Ear Study Headphones
            val headphoneBandColor = Color(0xFF1E242B)
            val headphoneCupColor = Color(0xFFCBD5E1)

            // Headband arc
            drawArc(
                color = headphoneBandColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.33f, h * 0.17f),
                size = Size(w * 0.34f, h * 0.28f),
                style = Stroke(width = 5f)
            )

            // Headphone Ear Cup
            drawOval(
                color = headphoneCupColor,
                topLeft = Offset(w * 0.34f, h * 0.28f),
                size = Size(w * 0.12f, h * 0.16f)
            )
            drawOval(
                color = headphoneBandColor,
                topLeft = Offset(w * 0.36f, h * 0.30f),
                size = Size(w * 0.08f, h * 0.12f)
            )

            // 6. Right Arm leaning forward toward notebook with pencil
            val armPath = Path().apply {
                moveTo(w * 0.64f, h * 0.68f)
                cubicTo(w * 0.74f, h * 0.78f, w * 0.78f, h * 0.90f, w * 0.72f, h * 0.98f)
                lineTo(w * 0.62f, h * 0.98f)
                cubicTo(w * 0.66f, h * 0.88f, w * 0.62f, h * 0.78f, w * 0.55f, h * 0.70f)
                close()
            }
            drawPath(armPath, sweaterColor)

            // Hand resting on desk
            drawCircle(
                color = skinTone,
                radius = 6f,
                center = Offset(w * 0.70f, h * 0.96f)
            )
        }
    }
}
