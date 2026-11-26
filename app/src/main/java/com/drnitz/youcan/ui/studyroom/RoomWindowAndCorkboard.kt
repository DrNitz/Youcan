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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.Quote
import java.time.LocalTime

/**
 * Paned study room window reflecting real time of day and animated rain streaks.
 * Tapping toggles rain weather & rain ambient audio.
 */
@Composable
fun RoomWindow(
    isRaining: Boolean,
    onToggleRain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentHour = remember { LocalTime.now().hour }
    val (skyColors, isNight) = remember(currentHour) {
        when (currentHour) {
            in 6..9 -> listOf(Color(0xFFFFD194), Color(0xFF70A1FF)) to false
            in 10..16 -> listOf(Color(0xFF89CFF0), Color(0xFFD6F0FF)) to false
            in 17..19 -> listOf(Color(0xFFFF6E7F), Color(0xFFBFE9FF)) to false
            else -> listOf(Color(0xFF0F172A), Color(0xFF1E293B)) to true
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "RainTransition")
    val rainOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "RainOffset"
    )

    InteractiveHotspot(
        onClick = onToggleRain,
        badgeLabel = if (isRaining) "RAIN ON" else "WEATHER",
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .width(118.dp)
                .height(134.dp)
                .shadow(6.dp, RoundedCornerShape(10.dp), ambientColor = Color.Black.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF3E2723), // Dark mahogany window frame
            border = androidx.compose.foundation.BorderStroke(3.dp, Color(0xFF5D4037))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Sky background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(skyColors))
                )

                // Night Stars & Crescent Moon or Daylight Cloud
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (isNight) {
                        // Twinkling stars
                        drawCircle(Color(0xFFFFFBEA), radius = 1.5f, center = Offset(size.width * 0.25f, size.height * 0.25f))
                        drawCircle(Color(0xFFFFFBEA), radius = 1.2f, center = Offset(size.width * 0.72f, size.height * 0.35f))
                        drawCircle(Color(0xFFFFFBEA), radius = 1.8f, center = Offset(size.width * 0.45f, size.height * 0.18f))
                        drawCircle(Color(0xFFFFFBEA), radius = 1.0f, center = Offset(size.width * 0.82f, size.height * 0.15f))
                        // Crescent moon
                        drawCircle(Color(0xFFFFF9DB), radius = 7f, center = Offset(size.width * 0.75f, size.height * 0.25f))
                        drawCircle(skyColors[0], radius = 6.2f, center = Offset(size.width * 0.72f, size.height * 0.23f))
                    } else {
                        // Soft fluffy white cloud
                        drawCircle(Color.White.copy(alpha = 0.65f), radius = 10f, center = Offset(size.width * 0.4f, size.height * 0.3f))
                        drawCircle(Color.White.copy(alpha = 0.65f), radius = 14f, center = Offset(size.width * 0.55f, size.height * 0.28f))
                        drawCircle(Color.White.copy(alpha = 0.65f), radius = 9f, center = Offset(size.width * 0.7f, size.height * 0.31f))
                    }

                    // Rain streaks across window glass
                    if (isRaining) {
                        val drops = listOf(0.18f, 0.34f, 0.52f, 0.68f, 0.84f)
                        drops.forEachIndexed { i, xRatio ->
                            val startY = ((rainOffset + (i * 0.2f)) % 1f) * size.height
                            drawLine(
                                color = Color.White.copy(alpha = 0.55f),
                                start = Offset(size.width * xRatio, startY),
                                end = Offset((size.width * xRatio) - 3f, startY + 14f),
                                strokeWidth = 1.6f
                            )
                        }
                    }

                    // Window Panes (Cross divider)
                    val midX = size.width / 2f
                    val midY = size.height / 2f
                    drawLine(Color(0xFF5D4037), Offset(midX, 0f), Offset(midX, size.height), strokeWidth = 5f)
                    drawLine(Color(0xFF5D4037), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 5f)
                }
            }
        }
    }
}

/**
 * Wall corkboard pinned with pastel sticky notes and inspirational study quote.
 * Tapping opens Quote Sanctuary sheet.
 */
@Composable
fun WallCorkboard(
    quote: Quote?,
    onOpenQuotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    InteractiveHotspot(
        onClick = onOpenQuotes,
        badgeLabel = "SANCTUARY",
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .width(132.dp)
                .height(86.dp)
                .shadow(5.dp, RoundedCornerShape(6.dp), ambientColor = Color.Black.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(6.dp),
            color = Color(0xFFC49A6C), // Natural textured corkboard
            border = androidx.compose.foundation.BorderStroke(2.5.dp, Color(0xFF6D4C41))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
            ) {
                // Pastel yellow sticky note
                Surface(
                    modifier = Modifier
                        .width(108.dp)
                        .height(68.dp)
                        .rotate(-1.5f)
                        .align(Alignment.Center)
                        .shadow(3.dp, RoundedCornerShape(3.dp)),
                    shape = RoundedCornerShape(3.dp),
                    color = Color(0xFFFFF9C4), // Pastel lemon sticky note
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFFFF176))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "\"${quote?.text ?: "Step by step, day by day, consistency wins."}\"",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Serif,
                            lineHeight = 9.5.sp,
                            color = Color(0xFF3E2723),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = quote?.author ?: "Youcan",
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF5D4037),
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }

                // Pushpin on top of note
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .align(Alignment.TopCenter)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935))
                        .border(0.5.dp, Color(0xFFB71C1C), CircleShape)
                )
            }
        }
    }
}
