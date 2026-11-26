package com.drnitz.youcan.ui.studyroom

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.TimerPhase
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus

/**
 * Slanted study tablet resting on the desk displaying live focus timer digits.
 * Tap to start/pause, long-press to pick custom duration.
 */
@Composable
fun DeskTabletTimer(
    snapshot: TimerSnapshot,
    onToggleTimer: () -> Unit,
    onSelectDuration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = snapshot.status == TimerStatus.RUNNING
    val infiniteTransition = rememberInfiniteTransition(label = "TabletPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = if (isRunning) 0.95f else 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ScreenPulse"
    )

    InteractiveHotspot(
        onClick = onToggleTimer,
        onLongClick = onSelectDuration,
        badgeLabel = if (isRunning) "PAUSE" else "START",
        modifier = modifier
    ) {
        // Outer metallic tablet chassis
        Surface(
            modifier = Modifier
                .width(136.dp)
                .height(96.dp)
                .rotate(-2.5f)
                .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF1E2024),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF383C44))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0F141A),
                                Color(0xFF161E28)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        if (isRunning) MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha * 0.6f)
                        else Color(0xFF2B3340),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top status bar with camera dot and phase pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4A5568))
                        )

                        val phaseColor = when (snapshot.phase) {
                            TimerPhase.FOCUS -> Color(0xFFE5855E) // Warm terracotta / amber
                            TimerPhase.SHORT_BREAK -> Color(0xFF68D391) // Soft mint green
                            TimerPhase.LONG_BREAK -> Color(0xFF63B3ED) // Soft sky cyan
                        }

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = phaseColor.copy(alpha = 0.18f),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, phaseColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = when (snapshot.phase) {
                                    TimerPhase.FOCUS -> "FOCUS"
                                    TimerPhase.SHORT_BREAK -> "TEA BREAK"
                                    TimerPhase.LONG_BREAK -> "REST"
                                },
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = phaseColor,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    // Main live countdown timer digits
                    val mins = snapshot.remainingSeconds / 60
                    val secs = snapshot.remainingSeconds % 60
                    val formattedTime = "%02d:%02d".format(mins, secs)

                    Text(
                        text = formattedTime,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (isRunning) Color(0xFFFFF6EB) else Color(0xFFC7CBD1),
                        letterSpacing = 1.sp
                    )

                    // Bottom subject or cycle indicator
                    Text(
                        text = if (snapshot.subject.isNotBlank()) snapshot.subject else "Study Session",
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        color = Color(0xFF8A93A0)
                    )
                }
            }
        }
    }
}
