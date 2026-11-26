package com.drnitz.youcan.ui.countdowns

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.ActivePhaseStatus
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownPhaseItem
import com.drnitz.youcan.domain.model.CountdownRoadmapEngine

@Composable
fun SegmentedPhaseTimelineBar(
    phases: List<CountdownPhaseItem>,
    activePhase: ActivePhaseStatus?,
    modifier: Modifier = Modifier
) {
    if (phases.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(5.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        phases.forEachIndexed { idx, phase ->
            val phaseColor = Color(phase.colorHex)
            val isActive = activePhase?.phaseIndex == idx
            val isCompleted = activePhase != null && idx < activePhase.phaseIndex
            val displayColor by animateColorAsState(
                targetValue = when {
                    isActive -> phaseColor
                    isCompleted -> phaseColor.copy(alpha = 0.72f)
                    else -> phaseColor.copy(alpha = 0.28f)
                },
                animationSpec = tween(240),
                label = "PhaseSegmentColor_$idx"
            )
            Box(
                modifier = Modifier
                    .weight(phase.durationDays.coerceAtLeast(1).toFloat())
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(displayColor)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CountdownRoadmapPanel(
    countdown: CountdownItem,
    accentColor: Color,
    isPast: Boolean,
    modifier: Modifier = Modifier
) {
    val hasPhases = countdown.phases.isNotEmpty()
    val hasDailyGoal = countdown.dailyTargetMinutes > 0
    if (!hasPhases && !hasDailyGoal && countdown.earnedStarsCount == 0) return

    var showAllPhases by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hasPhases) {
            val active = countdown.activePhase
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showAllPhases = !showAllPhases },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active != null) {
                    val phaseColor = Color(active.phase.colorHex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(phaseColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPast) "Final Block: ${active.phase.title}" else "Today: ${active.phase.title}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Day ${active.dayInPhase}/${active.phase.durationDays}",
                            style = MaterialTheme.typography.labelSmall,
                            color = phaseColor
                        )
                    }
                } else {
                    Text(
                        text = "${countdown.phases.size} Blocks",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${countdown.phases.size} stages",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                    Icon(
                        imageVector = if (showAllPhases) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Toggle stages",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            SegmentedPhaseTimelineBar(
                phases = countdown.phases,
                activePhase = countdown.activePhase
            )

            AnimatedVisibility(
                visible = showAllPhases,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    countdown.phases.forEachIndexed { idx, phase ->
                        val isCurrent = countdown.activePhase?.phaseIndex == idx
                        val phaseColor = Color(phase.colorHex)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCurrent) phaseColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            border = BorderStroke(
                                width = if (isCurrent) 1.dp else 0.5.dp,
                                color = if (isCurrent) phaseColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(phaseColor)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${phase.title} • ${phase.durationDays}d",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 10.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        if (hasDailyGoal || countdown.earnedStarsCount > 0) {
            val targetMins = countdown.dailyTargetMinutes.coerceAtLeast(1)
            val todayMins = countdown.todayFocusedMinutes
            val targetMetToday = hasDailyGoal && todayMins >= countdown.dailyTargetMinutes
            val dailyProgress by animateFloatAsState(
                targetValue = if (hasDailyGoal) (todayMins.toFloat() / targetMins.toFloat()).coerceIn(0f, 1f) else 0f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "DailyStarProgress"
            )
            val starGold = Color(0xFFF5B700)

            if (hasDailyGoal && !isPast) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (targetMetToday) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = null,
                            tint = if (targetMetToday) starGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (targetMetToday) {
                                "Today's Star Earned!"
                            } else {
                                "Today: ${CountdownRoadmapEngine.formatDurationShort(todayMins)} / ${CountdownRoadmapEngine.formatDurationShort(countdown.dailyTargetMinutes)}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = if (targetMetToday) starGold else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = starGold.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "★ ${countdown.earnedStarsCount}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = starGold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { dailyProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (targetMetToday) starGold else accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                    strokeCap = StrokeCap.Round
                )
            } else {
                // Archived or Star summary row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = starGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${countdown.earnedStarsCount} Stars Stored",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = starGold
                        )
                    }
                    if (countdown.totalFocusedMinutes > 0) {
                        Text(
                            text = "${CountdownRoadmapEngine.formatDurationShort(countdown.totalFocusedMinutes)} total focused",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val recentStars = countdown.stars.filter { it.earnedStar }.takeLast(7)
            if (recentStars.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    recentStars.forEach { _ ->
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = starGold,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (countdown.earnedStarsCount > recentStars.size) {
                        Text(
                            text = "+${countdown.earnedStarsCount - recentStars.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = starGold
                        )
                    }
                }
            }
        }
    }
}
