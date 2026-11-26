package com.drnitz.youcan.ui.countdowns

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.PinSoftCard
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownTimeCalculator
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Editorial, Human-Designed Countdown Card.
 *
 * Live multi-unit ticker calculating exact Months, Days, Hours, Minutes, and Seconds.
 * Dynamic urgency shifts, timeline progress, and clean milestone controls.
 */
@Composable
fun CountdownCard(
    countdown: CountdownItem,
    onDelete: () -> Unit,
    onToggleReminderOffset: ((CountdownItem, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Live clock ticker
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(countdown.targetEpochMillis) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val remaining = remember(countdown.targetEpochMillis, currentTimeMillis) {
        CountdownTimeCalculator.calculate(countdown.targetEpochMillis, currentTimeMillis)
    }

    val isPast = remaining.isPast
    val isCrimsonAlert = !isPast && remaining.totalSeconds < 48 * 3600
    val urgencyColor = when {
        isPast -> MaterialTheme.colorScheme.error
        remaining.months > 0 -> Color(0xFF7EB09B) // Serene Sage / Ice Blue
        remaining.days > 14 -> Color(0xFF7EB09B)
        remaining.days in 7..14 -> Color(0xFFE2B774) // Warm Honey / Amber
        remaining.days in 2..6 -> Color(0xFFE07A5F) // Terracotta / High Alert
        else -> Color(0xFFE53935) // Crimson Alert (< 48 hrs)
    }

    // Crimson pulse animation for < 48 hours
    val pulseTransition = rememberInfiniteTransition(label = "countdown_pulse")
    val pulseAlpha by if (isCrimsonAlert) {
        pulseTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alert_pulse"
        )
    } else {
        rememberUpdatedState(1f)
    }

    // Time Dilation Progress: % elapsed from baseline/creation to target deadline
    val baseline = if (countdown.createdAtEpochMillis in 1 until countdown.targetEpochMillis) {
        countdown.createdAtEpochMillis
    } else {
        countdown.targetEpochMillis - (30L * 24 * 3600 * 1000) // Fallback: 30-day window
    }
    val totalWindow = (countdown.targetEpochMillis - baseline).coerceAtLeast(1000L)
    val elapsedWindow = (currentTimeMillis - baseline).coerceAtLeast(0L)
    val progressElapsed = (elapsedWindow.toFloat() / totalWindow.toFloat()).coerceIn(0f, 1f)

    val dateStr = Instant.ofEpochMilli(countdown.targetEpochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a"))

    PinSoftCard(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isCrimsonAlert) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = urgencyColor.copy(alpha = pulseAlpha),
                        shape = RoundedCornerShape(22.dp)
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row: Subject, Title, and Action Buttons (Share, Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (countdown.subject.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = countdown.subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Text(
                        text = countdown.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Quick Pin to Home Screen button
                    IconButton(
                        onClick = {
                            com.drnitz.youcan.core.util.WidgetPinningHelper.pinWidget(
                                context,
                                com.drnitz.youcan.widget.CountdownWidgetReceiver::class.java,
                                "Countdown Widget"
                            )
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = "Pin Countdown Widget",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Milestone Shareable Badge button
                    IconButton(
                        onClick = {
                            val shareText = "🎯 Milestone Countdown: ${countdown.title} (${countdown.subject.ifBlank { "Study" }})\n" +
                                if (isPast) {
                                    "Deadline passed on $dateStr."
                                } else {
                                    "⏱️ ${remaining.toFullString()} until deadline!\nTrack your goals with Youcan."
                                }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Milestone: ${countdown.title}")
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            val shareIntent = Intent.createChooser(sendIntent, "Share Milestone")
                            context.startActivity(shareIntent)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share milestone",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete countdown",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Granular Time Dials (Months, Days, Hours, Mins, Secs)
            if (isPast) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f))
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Deadline passed",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (remaining.months > 0) {
                        DialUnitBox(
                            value = remaining.months.toString(),
                            label = "MONTHS",
                            accentColor = urgencyColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DialUnitBox(
                        value = remaining.days.toString(),
                        label = "DAYS",
                        accentColor = urgencyColor,
                        modifier = Modifier.weight(1f)
                    )
                    DialUnitBox(
                        value = remaining.hours.toString(),
                        label = "HOURS",
                        accentColor = urgencyColor,
                        modifier = Modifier.weight(1f)
                    )
                    DialUnitBox(
                        value = remaining.minutes.toString(),
                        label = "MINS",
                        accentColor = urgencyColor,
                        modifier = Modifier.weight(1f)
                    )
                    DialUnitBox(
                        value = remaining.seconds.toString(),
                        label = "SECS",
                        accentColor = urgencyColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Time Dilation Progress Gauge
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCrimsonAlert) "Urgent, ${remaining.totalSeconds / 3600}h left" else "Timeline progress",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = urgencyColor
                    )
                    Text(
                        text = "${(progressElapsed * 100).toInt()}% elapsed",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                LinearProgressIndicator(
                    progress = { progressElapsed },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = urgencyColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                )
            }

            // Inline Reminder Offsets
            if (onToggleReminderOffset != null && !isPast) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Alert Milestones",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val availableOffsets = listOf(
                    10080 to "7d before",
                    4320 to "3d before",
                    1440 to "1d before",
                    120 to "2h before"
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(availableOffsets) { (offsetMins, label) ->
                        val isEnabled = countdown.reminderOffsetsMinutes.contains(offsetMins)
                        FilterChip(
                            selected = isEnabled,
                            onClick = { onToggleReminderOffset(countdown, offsetMins) },
                            leadingIcon = if (isEnabled) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            } else null,
                            label = { Text(label, fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = urgencyColor.copy(alpha = 0.22f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialUnitBox(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = accentColor
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}
