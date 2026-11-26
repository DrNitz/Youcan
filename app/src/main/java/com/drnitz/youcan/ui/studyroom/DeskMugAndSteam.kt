package com.drnitz.youcan.ui.studyroom

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Ceramic study mug with animated rising steam.
 * Tapping starts a 5-minute tea break or serves as a mindfulness moment.
 */
@Composable
fun DeskMugAndSteam(
    onStartTeaBreak: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "SteamTransition")

    val steamPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SteamPhase"
    )

    InteractiveHotspot(
        onClick = onStartTeaBreak,
        badgeLabel = "5m TEA",
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Rising Steam Canvas
            Canvas(
                modifier = Modifier
                    .width(36.dp)
                    .height(28.dp)
            ) {
                val width = size.width
                val height = size.height

                // Draw 2 soft wavy steam plumes
                for (strand in 0..1) {
                    val strandOffset = strand * 10f
                    val path = Path().apply {
                        val startX = (width * 0.42f) + strandOffset
                        moveTo(startX, height)
                        for (y in height.toInt() downTo 0 step 4) {
                            val progress = 1f - (y / height)
                            val sway = sin(steamPhase + (progress * 4f) + strand) * (5f * progress)
                            lineTo(startX + sway, y.toFloat())
                        }
                    }

                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.38f - (strand * 0.12f)),
                        style = Stroke(width = 2.2f)
                    )
                }
            }

            // Ceramic Mug with Handle and Cork Coaster
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mug Body
                Surface(
                    modifier = Modifier
                        .size(width = 30.dp, height = 32.dp)
                        .shadow(4.dp, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 2.dp, topEnd = 2.dp)),
                    shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 2.dp, topEnd = 2.dp),
                    color = Color(0xFFD9774F), // Cozy warm terracotta
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB85934))
                ) {
                    // Hot Tea Liquid Rim
                    Box(
                        modifier = Modifier
                            .size(width = 26.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF5D3A29))
                    )
                }

                // Mug Handle
                Box(
                    modifier = Modifier
                        .size(width = 8.dp, height = 18.dp)
                        .offset(x = (-1).dp)
                        .border(
                            2.2.dp,
                            Color(0xFFB85934),
                            RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)
                        )
                )
            }

            // Cork Coaster under mug
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFB38F6A))
            )
        }
    }
}
