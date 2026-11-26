package com.drnitz.youcan.ui.countdowns

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.core.designsystem.components.PinSoftCard
import com.drnitz.youcan.core.designsystem.components.PinTactileButton
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownTimeCalculator
import com.drnitz.youcan.ui.navigation.LucideIcons
import com.drnitz.youcan.widget.CountdownWidgetReceiver
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class CountdownUnitMode {
    DAYS,
    FULL_BREAKDOWN,
    TOTAL_HOURS
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModernCountdownCard(
    countdown: CountdownItem,
    onDelete: () -> Unit,
    onStartFocus: (subject: String) -> Unit,
    onEdit: (() -> Unit)? = null,
    onToggleReminderOffset: ((CountdownItem, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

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

    var displayMode by remember { mutableIntStateOf(0) }

    val isPast = remaining.isPast
    val isCrimsonAlert = !isPast && remaining.totalSeconds < 48 * 3600
    val urgencyColor = when {
        isPast -> MaterialTheme.colorScheme.error
        remaining.months > 0 -> Color(0xFF10B981)
        remaining.days > 14 -> Color(0xFF10B981)
        remaining.days in 7..14 -> Color(0xFFF59E0B)
        remaining.days in 2..6 -> Color(0xFFF97316)
        else -> Color(0xFFEF4444)
    }

    val pulseTransition = rememberInfiniteTransition(label = "CardAlertPulse")
    val pulseAlpha by if (isCrimsonAlert) {
        pulseTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "CardPulseAlpha"
        )
    } else {
        rememberUpdatedState(1f)
    }

    val baseline = if (countdown.createdAtEpochMillis in 1 until countdown.targetEpochMillis) {
        countdown.createdAtEpochMillis
    } else {
        countdown.targetEpochMillis - (30L * 24 * 3600 * 1000)
    }
    val totalWindow = (countdown.targetEpochMillis - baseline).coerceAtLeast(1000L)
    val elapsedWindow = (currentTimeMillis - baseline).coerceAtLeast(0L)
    val progressElapsed = (elapsedWindow.toFloat() / totalWindow.toFloat()).coerceIn(0f, 1f)

    val dateFormatted = remember(countdown.targetEpochMillis) {
        Instant.ofEpochMilli(countdown.targetEpochMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MMM d, yyyy • h:mm a"))
    }

    PinSoftCard(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isCrimsonAlert) {
                    Modifier.border(
                        width = 1.dp,
                        color = urgencyColor.copy(alpha = pulseAlpha),
                        shape = RoundedCornerShape(20.dp)
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = urgencyColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = countdown.subject.ifBlank { "Milestone" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = urgencyColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        if (isCrimsonAlert) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(urgencyColor.copy(alpha = pulseAlpha))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = countdown.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = dateFormatted,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (onEdit != null) {
                        IconButton(
                            onClick = {
                                haptic.lightClick()
                                onEdit()
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Roadmap",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            haptic.lightClick()
                            WidgetPinningHelper.pinWidget(
                                context,
                                CountdownWidgetReceiver::class.java,
                                countdown.title
                            )
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Pin,
                            contentDescription = "Pin Widget",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.lightClick()
                            val shareText = "🎯 ${countdown.title} (${countdown.subject.ifBlank { "Study" }})\n" +
                                    if (isPast) "Deadline passed on $dateFormatted."
                                    else "⏱️ ${remaining.toFullString()} remaining!\nStay focused with Youcan."
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, countdown.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Milestone"))
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Share2,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.lightClick()
                            onDelete()
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Trash2,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isPast) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (countdown.earnedStarsCount > 0) "Completed • ★ ${countdown.earnedStarsCount} Stars Archived" else "Completed / Deadline Passed",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp)
                    )
                }
                if (countdown.phases.isNotEmpty() || countdown.dailyTargetMinutes > 0 || countdown.earnedStarsCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    CountdownRoadmapPanel(
                        countdown = countdown,
                        accentColor = urgencyColor,
                        isPast = true
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.lightClick()
                            displayMode = (displayMode + 1) % 3
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (displayMode) {
                            0 -> {
                                val daysLeft = remaining.totalSeconds / 86400
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$daysLeft",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 24.sp
                                        ),
                                        color = urgencyColor
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (daysLeft == 1L) "Day Left" else "Days Left",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = String.format("%02dh : %02dm", remaining.hours, remaining.minutes),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            1 -> {
                                Text(
                                    text = String.format("%02dd : %02dh : %02dm : %02ds", remaining.days, remaining.hours, remaining.minutes, remaining.seconds),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    ),
                                    color = urgencyColor
                                )
                                Text(
                                    text = "Tap to cycle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            else -> {
                                val totalHours = remaining.totalSeconds / 3600
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$totalHours",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 24.sp
                                        ),
                                        color = urgencyColor
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Hours Left",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "High Urgency",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = urgencyColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { progressElapsed },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = urgencyColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.4f)
                )

                if (countdown.phases.isNotEmpty() || countdown.dailyTargetMinutes > 0 || countdown.earnedStarsCount > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    CountdownRoadmapPanel(
                        countdown = countdown,
                        accentColor = urgencyColor,
                        isPast = false
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val reminderOffsets = listOf(
                        43200 to "1m",
                        10080 to "1w",
                        4320 to "3d",
                        1440 to "1d",
                        120 to "2h"
                    )

                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        reminderOffsets.forEach { (offsetMins, label) ->
                            val isActive = countdown.reminderOffsetsMinutes.contains(offsetMins)
                            MinTouchTargetBox(
                                onClick = {
                                    haptic.lightClick()
                                    onToggleReminderOffset?.invoke(countdown, offsetMins)
                                },
                                enabled = onToggleReminderOffset != null,
                                clipShape = RoundedCornerShape(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isActive) urgencyColor.copy(alpha = 0.2f)
                                            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 10.sp
                                        ),
                                        color = if (isActive) urgencyColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }

                    PinTactileButton(
                        onClick = {
                            haptic.success()
                            onStartFocus(countdown.activeFocusTag)
                        },
                        shape = RoundedCornerShape(10.dp),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Play,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (countdown.activePhase != null) countdown.activePhase.phase.title else "Focus",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}
