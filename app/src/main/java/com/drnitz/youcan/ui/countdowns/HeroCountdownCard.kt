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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
fun HeroCountdownCard(
    countdown: CountdownItem,
    onStartFocus: (subject: String) -> Unit,
    onEdit: (() -> Unit)? = null,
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

    val pulseTransition = rememberInfiniteTransition(label = "HeroAlertPulse")
    val pulseAlpha by if (isCrimsonAlert) {
        pulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AlertPulseAlpha"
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
            .format(DateTimeFormatter.ofPattern("EEEE, MMM d 'at' h:mm a"))
    }

    PinSoftCard(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isCrimsonAlert) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = urgencyColor.copy(alpha = pulseAlpha),
                        shape = RoundedCornerShape(24.dp)
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(24.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            urgencyColor.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = urgencyColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = countdown.subject.ifBlank { "Milestone" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = urgencyColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (isCrimsonAlert) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(urgencyColor.copy(alpha = pulseAlpha))
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = countdown.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.3).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = dateFormatted,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (isPast) {
                    Text(
                        text = "Passed",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        ),
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            val daysNum = remaining.totalSeconds / 86400
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "$daysNum",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = FontFamily.SansSerif,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 44.sp,
                                        letterSpacing = (-1).sp
                                    ),
                                    color = urgencyColor
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (daysNum == 1L) "DAY LEFT" else "DAYS LEFT",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = urgencyColor.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = String.format("%02dh : %02dm : %02ds", remaining.hours, remaining.minutes, remaining.seconds),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Timeline Progress",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                        Text(
                            text = "${(progressElapsed * 100).toInt()}% elapsed",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = urgencyColor
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = { progressElapsed },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = urgencyColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                    )
                }

                if (countdown.phases.isNotEmpty() || countdown.dailyTargetMinutes > 0 || countdown.earnedStarsCount > 0) {
                    Spacer(modifier = Modifier.height(14.dp))
                    CountdownRoadmapPanel(
                        countdown = countdown,
                        accentColor = urgencyColor,
                        isPast = isPast
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeFocusTag = countdown.activeFocusTag
                    PinTactileButton(
                        onClick = {
                            haptic.success()
                            onStartFocus(activeFocusTag)
                        },
                        shape = RoundedCornerShape(14.dp),
                        containerColor = urgencyColor,
                        contentColor = Color.White,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Play,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (countdown.activePhase != null) "Focus: ${countdown.activePhase.phase.title}" else "Start Focus",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = LucideIcons.Sparkles,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Active Target",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
