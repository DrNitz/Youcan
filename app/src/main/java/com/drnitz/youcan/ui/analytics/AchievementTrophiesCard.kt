package com.drnitz.youcan.ui.analytics

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.domain.model.StreakData
import java.time.Instant
import java.time.ZoneId

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val isUnlocked: Boolean,
    val currentProgress: Int,
    val targetProgress: Int,
    val progressLabel: String,
    val accentColor: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AchievementTrophiesCard(
    sessions: List<FocusSessionEntity>,
    streakData: StreakData,
    onTriggerCelebration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val zone = remember { ZoneId.systemDefault() }

    val achievements = remember(sessions, streakData) {
        val totalSessions = sessions.size
        val totalHours = sessions.sumOf { it.durationSeconds } / 3600
        val maxDurationMins = sessions.maxOfOrNull { it.durationSeconds / 60 } ?: 0
        val distinctSubjects = sessions.map { it.subject.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size

        val hasEarlyBird = sessions.any {
            val hour = Instant.ofEpochMilli(it.startTime).atZone(zone).hour
            hour in 5..8
        }

        val hasNightOwl = sessions.any {
            val hour = Instant.ofEpochMilli(it.startTime).atZone(zone).hour
            hour >= 22 || hour in 0..4
        }

        val bestStreak = maxOf(streakData.currentStreak, streakData.longestStreak)

        listOf(
            AchievementItem(
                id = "first_step",
                title = "First Step",
                description = "Complete your very first focus session.",
                icon = Icons.Rounded.Timer,
                isUnlocked = totalSessions >= 1,
                currentProgress = minOf(totalSessions, 1),
                targetProgress = 1,
                progressLabel = "$totalSessions / 1",
                accentColor = Color(0xFF7EB09B)
            ),
            AchievementItem(
                id = "quarter_century",
                title = "Quarter Century",
                description = "Log 25 focused study sessions.",
                icon = Icons.Rounded.MilitaryTech,
                isUnlocked = totalSessions >= 25,
                currentProgress = minOf(totalSessions, 25),
                targetProgress = 25,
                progressLabel = "$totalSessions / 25",
                accentColor = Color(0xFF689FB8)
            ),
            AchievementItem(
                id = "centurion",
                title = "Centurion",
                description = "Reach the elite milestone of 100 focus sessions.",
                icon = Icons.Rounded.WorkspacePremium,
                isUnlocked = totalSessions >= 100,
                currentProgress = minOf(totalSessions, 100),
                targetProgress = 100,
                progressLabel = "$totalSessions / 100",
                accentColor = Color(0xFFE2B774)
            ),
            AchievementItem(
                id = "deep_work",
                title = "Deep Work",
                description = "Sustain single focus uninterrupted for 60+ minutes.",
                icon = Icons.Rounded.Psychology,
                isUnlocked = maxDurationMins >= 60,
                currentProgress = minOf(maxDurationMins, 60),
                targetProgress = 60,
                progressLabel = "${maxDurationMins}m / 60m",
                accentColor = Color(0xFF9B87BA)
            ),
            AchievementItem(
                id = "marathoner",
                title = "Marathoner",
                description = "Endure a monumental 90+ minute deep dive.",
                icon = Icons.Rounded.FitnessCenter,
                isUnlocked = maxDurationMins >= 90,
                currentProgress = minOf(maxDurationMins, 90),
                targetProgress = 90,
                progressLabel = "${maxDurationMins}m / 90m",
                accentColor = Color(0xFFD67A66)
            ),
            AchievementItem(
                id = "week_warrior",
                title = "7-Day Warrior",
                description = "Forge an unbreakable 7-day focus streak.",
                icon = Icons.Rounded.LocalFireDepartment,
                isUnlocked = bestStreak >= 7,
                currentProgress = minOf(bestStreak, 7),
                targetProgress = 7,
                progressLabel = "$bestStreak / 7 days",
                accentColor = Color(0xFFE07A5F)
            ),
            AchievementItem(
                id = "titan_streak",
                title = "Titan of Discipline",
                description = "Reach a legendary 14-day study streak.",
                icon = Icons.Rounded.Shield,
                isUnlocked = bestStreak >= 14,
                currentProgress = minOf(bestStreak, 14),
                targetProgress = 14,
                progressLabel = "$bestStreak / 14 days",
                accentColor = Color(0xFFF3C969)
            ),
            AchievementItem(
                id = "early_bird",
                title = "Early Bird",
                description = "Begin and complete a focus session before 8:00 AM.",
                icon = Icons.Rounded.LightMode,
                isUnlocked = hasEarlyBird,
                currentProgress = if (hasEarlyBird) 1 else 0,
                targetProgress = 1,
                progressLabel = if (hasEarlyBird) "Completed" else "0 / 1",
                accentColor = Color(0xFFE2B774)
            ),
            AchievementItem(
                id = "night_owl",
                title = "Night Owl",
                description = "Conduct a high-focus session past 10:00 PM.",
                icon = Icons.Rounded.Bedtime,
                isUnlocked = hasNightOwl,
                currentProgress = if (hasNightOwl) 1 else 0,
                targetProgress = 1,
                progressLabel = if (hasNightOwl) "Completed" else "0 / 1",
                accentColor = Color(0xFF7B68EE)
            ),
            AchievementItem(
                id = "polymath",
                title = "Polymath",
                description = "Study across 4 or more different subject domains.",
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                isUnlocked = distinctSubjects >= 4,
                currentProgress = minOf(distinctSubjects, 4),
                targetProgress = 4,
                progressLabel = "$distinctSubjects / 4 subjects",
                accentColor = Color(0xFF88A282)
            ),
            AchievementItem(
                id = "hourly_titan",
                title = "50-Hour Master",
                description = "Accumulate 50+ total hours of deep work.",
                icon = Icons.Rounded.HourglassBottom,
                isUnlocked = totalHours >= 50,
                currentProgress = minOf(totalHours, 50),
                targetProgress = 50,
                progressLabel = "${totalHours}h / 50h",
                accentColor = Color(0xFF5E81AC)
            )
        )
    }

    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredAchievements = remember(achievements, selectedFilter) {
        when (selectedFilter) {
            "UNLOCKED" -> achievements.filter { it.isUnlocked }
            "LOCKED" -> achievements.filter { !it.isUnlocked }
            else -> achievements
        }
    }

    val unlockedCount = remember(achievements) { achievements.count { it.isUnlocked } }

    AnalyticsCard(modifier = modifier.animateContentSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Milestones",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$unlockedCount of ${achievements.size} unlocked",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == "ALL",
                onClick = { selectedFilter = "ALL" },
                label = {
                    Text(
                        text = "All (${achievements.size})",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.heightIn(min = 32.dp)
            )
            FilterChip(
                selected = selectedFilter == "UNLOCKED",
                onClick = { selectedFilter = "UNLOCKED" },
                label = {
                    Text(
                        text = "Unlocked ($unlockedCount)",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.heightIn(min = 32.dp)
            )
            FilterChip(
                selected = selectedFilter == "LOCKED",
                onClick = { selectedFilter = "LOCKED" },
                label = {
                    Text(
                        text = "In progress (${achievements.size - unlockedCount})",
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.heightIn(min = 32.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (filteredAchievements.isEmpty()) {
            Text(
                text = if (selectedFilter == "UNLOCKED") {
                    "No milestones unlocked yet — complete a focus session to unlock First Step."
                } else {
                    "Every milestone has been unlocked."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredAchievements, key = { it.id }) { item ->
                    TrophyBadgeTile(
                        item = item,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (item.isUnlocked) {
                                onTriggerCelebration()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrophyBadgeTile(
    item: AchievementItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (item.targetProgress > 0) {
        (item.currentProgress.toFloat() / item.targetProgress.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)

    Surface(
        modifier = modifier.width(152.dp),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (item.isUnlocked) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (item.isUnlocked) item.accentColor.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (item.isUnlocked) {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    item.accentColor.copy(alpha = 0.12f),
                                    Color.Transparent
                                )
                            )
                        )
                    } else Modifier
                )
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.isUnlocked) item.accentColor.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.isUnlocked) item.icon else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (item.isUnlocked) item.accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = if (item.isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(item.accentColor, item.accentColor.copy(alpha = 0.72f))
                                )
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.progressLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (item.isUnlocked) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Unlocked",
                        tint = item.accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
