package com.drnitz.youcan.ui.studyroom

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.CountdownItem

/**
 * Miniature flip-calendar desktop milestone badge displaying days remaining to nearest exam.
 * Tapping opens the countdowns and milestone hub.
 */
@Composable
fun DeskCountdownBadge(
    countdown: CountdownItem?,
    onOpenCountdowns: () -> Unit,
    modifier: Modifier = Modifier
) {
    val daysRemaining = androidx.compose.runtime.remember(countdown) {
        if (countdown == null) 0
        else {
            val diff = countdown.targetEpochMillis - System.currentTimeMillis()
            (diff / (1000L * 60 * 60 * 24)).coerceAtLeast(0L).toInt()
        }
    }
    val title = countdown?.title ?: "No Exam Set"

    InteractiveHotspot(
        onClick = onOpenCountdowns,
        badgeLabel = "EXAM",
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Desk Flip-Calendar Plaque
            Surface(
                modifier = Modifier
                    .width(82.dp)
                    .height(70.dp)
                    .shadow(6.dp, RoundedCornerShape(8.dp), ambientColor = Color.Black.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF261D1A), // Dark teak wood backer
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4A3B35))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top header strip
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFC53030) // Vibrant calendar red
                    ) {
                        Text(
                            text = if (countdown != null) title.uppercase() else "TARGET",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 1.5.dp, horizontal = 3.dp),
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Calendar Day Number Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 2.dp),
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFFFFDF8),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFE2D8CC))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (countdown != null) "D-${daysRemaining.coerceAtLeast(0)}" else "SET",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = if (daysRemaining in 1..7) Color(0xFFE53E3E) else Color(0xFF2D3748)
                            )
                            Text(
                                text = if (countdown != null) "DAYS LEFT" else "NEW EXAM",
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF718096),
                                letterSpacing = 0.4.sp
                            )
                        }
                    }
                }
            }

            // Stand support under the calendar
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(Color(0xFF1B1412))
            )
        }
    }
}
