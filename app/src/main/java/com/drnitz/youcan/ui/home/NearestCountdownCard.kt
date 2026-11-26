package com.drnitz.youcan.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.ui.countdowns.CountdownRoadmapPanel

@Composable
fun NearestCountdownCard(
    countdown: CountdownItem?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (countdown == null) return

    val now = System.currentTimeMillis()
    val remaining = com.drnitz.youcan.domain.model.CountdownTimeCalculator.calculate(countdown.targetEpochMillis, now)
    val isPast = remaining.isPast
    val urgencyColor = when {
        isPast -> MaterialTheme.colorScheme.error
        remaining.months > 0 -> Color(0xFF7EB09B)
        remaining.days > 14 -> Color(0xFF7EB09B)
        remaining.days in 7..14 -> Color(0xFFE2B774)
        remaining.days in 2..6 -> Color(0xFFE07A5F)
        else -> Color(0xFFE53935)
    }

    val baseline = if (countdown.createdAtEpochMillis in 1 until countdown.targetEpochMillis) {
        countdown.createdAtEpochMillis
    } else {
        countdown.targetEpochMillis - (30L * 24 * 3600 * 1000)
    }
    val totalWindow = (countdown.targetEpochMillis - baseline).coerceAtLeast(1000L)
    val elapsedWindow = (now - baseline).coerceAtLeast(0L)
    val progressElapsed = (elapsedWindow.toFloat() / totalWindow.toFloat()).coerceIn(0f, 1f)

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(urgencyColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = null,
                            tint = urgencyColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (isPast) "Milestone Reached" else "Nearest Milestone",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = urgencyColor
                    )
                }

                if (countdown.subject.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = countdown.subject.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.1.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = countdown.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Multi-unit Dials (Months/Days/Hours or Days/Hours/Minutes)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (remaining.months > 0) {
                    CountdownUnitBox(value = remaining.months.toString(), label = "MONTHS", accentColor = urgencyColor, modifier = Modifier.weight(1f))
                    CountdownUnitBox(value = remaining.days.toString(), label = "DAYS", accentColor = urgencyColor, modifier = Modifier.weight(1f))
                    CountdownUnitBox(value = remaining.hours.toString(), label = "HOURS", accentColor = urgencyColor, modifier = Modifier.weight(1f))
                } else {
                    CountdownUnitBox(value = remaining.days.toString(), label = "DAYS", accentColor = urgencyColor, modifier = Modifier.weight(1f))
                    CountdownUnitBox(value = remaining.hours.toString(), label = "HOURS", accentColor = urgencyColor, modifier = Modifier.weight(1f))
                    CountdownUnitBox(value = remaining.minutes.toString(), label = "MINS", accentColor = urgencyColor, modifier = Modifier.weight(1f))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { progressElapsed },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = urgencyColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            if (countdown.phases.isNotEmpty() || countdown.dailyTargetMinutes > 0 || countdown.earnedStarsCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                CountdownRoadmapPanel(
                    countdown = countdown,
                    accentColor = urgencyColor,
                    isPast = isPast
                )
            }
        }
    }
}

@Composable
private fun CountdownUnitBox(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
