package com.drnitz.youcan.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.AppWindowWidthClass
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberWindowWidthClass
import com.drnitz.youcan.data.local.entity.BreakPassEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.domain.model.StreakData
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@Composable
fun AnalyticsScreen(
    sessions: List<FocusSessionEntity>,
    streakData: StreakData,
    breakPasses: List<BreakPassEntity> = emptyList(),
    modifier: Modifier = Modifier
) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)

    val totalFocusMinutes = remember(sessions) { sessions.sumOf { it.durationSeconds } / 60 }

    // Apportion minutes from raw seconds so subject and circadian breakdowns match totalFocusMinutes
    val past7Days = remember(today) { (0..6).map { today.minusDays(it.toLong()) } }
    val past7DaysMinutes = remember(sessions, past7Days) {
        val secMap = past7Days.associateWith { 0 }.toMutableMap()
        for (session in sessions) {
            val date = Instant.ofEpochMilli(session.startTime).atZone(zone).toLocalDate()
            if (secMap.containsKey(date)) {
                secMap[date] = (secMap[date] ?: 0) + session.durationSeconds
            }
        }
        apportionMinutesBySeconds(secMap)
    }

    val subjectMinutes = remember(sessions, totalFocusMinutes) {
        val secMap = mutableMapOf<String, Int>()
        for (session in sessions) {
            val sub = session.subject.ifBlank { "General Study" }
            secMap[sub] = (secMap[sub] ?: 0) + session.durationSeconds
        }
        apportionMinutesBySeconds(secMap, totalFocusMinutes)
            .entries
            .sortedByDescending { it.value }
            .associate { it.key to it.value }
    }

    val timeSlotMinutes = remember(sessions, totalFocusMinutes) {
        var morningSecs = 0
        var afternoonSecs = 0
        var eveningSecs = 0
        var nightSecs = 0

        for (session in sessions) {
            val hour = Instant.ofEpochMilli(session.startTime).atZone(zone).hour
            when (hour) {
                in 6..11 -> morningSecs += session.durationSeconds
                in 12..17 -> afternoonSecs += session.durationSeconds
                in 18..21 -> eveningSecs += session.durationSeconds
                else -> nightSecs += session.durationSeconds
            }
        }

        val rawSlots = linkedMapOf(
            "Morning (6 AM - 12 PM)" to morningSecs,
            "Afternoon (12 PM - 6 PM)" to afternoonSecs,
            "Evening (6 PM - 10 PM)" to eveningSecs,
            "Night (10 PM - 6 AM)" to nightSecs
        )
        apportionMinutesBySeconds(rawSlots, totalFocusMinutes)
    }
    val totalSessionsCount = sessions.size
    val weekFocusMinutes = remember(past7DaysMinutes) { past7DaysMinutes.values.sum() }
    val avgSessionMinutes = if (totalSessionsCount > 0) totalFocusMinutes / totalSessionsCount else 0
    val goalTarget = streakData.dailyGoalMinutes.coerceAtLeast(1)
    val goalDaysHitThisWeek = remember(past7DaysMinutes, goalTarget) {
        past7DaysMinutes.values.count { it >= goalTarget }
    }

    var celebrationParties by remember { mutableStateOf<List<Party>>(emptyList()) }

    val bottomClearance = rememberBottomOverlayClearance()
    val widthClass = rememberWindowWidthClass()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (streakData.isGoalMetToday || streakData.currentStreak >= 3) {
                item {
                    val primary = MaterialTheme.colorScheme.primary
                    val secondary = MaterialTheme.colorScheme.secondary
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (streakData.isGoalMetToday) "Daily goal reached" else "${streakData.currentStreak}-day study streak",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (streakData.isGoalMetToday) "${formatFocusDuration(streakData.todayMinutes)} completed today" else "Keep the momentum going today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            FilledTonalButton(
                                onClick = {
                                    celebrationParties = listOf(
                                        Party(
                                            speed = 0f,
                                            maxSpeed = 28f,
                                            damping = 0.9f,
                                            spread = 360,
                                            colors = listOf(0xFF7EB09B.toInt(), 0xFFE2B774.toInt(), 0xFF689FB8.toInt()),
                                            emitter = Emitter(duration = 100, TimeUnit.MILLISECONDS).max(75),
                                            position = Position.Relative(0.5, 0.3)
                                        )
                                    )
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = secondary.copy(alpha = 0.16f),
                                    contentColor = secondary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Celebrate",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Summary Card with subtle sky-to-emerald tonal gradient wash
            item {
                val heroGradient = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                        Color.Transparent
                    )
                )
                AnalyticsCard(
                    cornerRadius = 24.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f),
                    backgroundBrush = heroGradient,
                    contentPadding = 20.dp
                ) {
                    Text(
                        text = "Total focused",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = formatFocusDuration(totalFocusMinutes),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = if (totalSessionsCount == 1) "1 session" else "$totalSessionsCount sessions",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HeroMetricItem(
                            label = "Last 7 days",
                            value = formatFocusDuration(weekFocusMinutes),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricItem(
                            label = "Avg session",
                            value = formatFocusDuration(avgSessionMinutes),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricItem(
                            label = "Goal days",
                            value = "$goalDaysHitThisWeek / 7",
                            accentColor = if (goalDaysHitThisWeek > 0) MaterialTheme.colorScheme.primary else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (sessions.isEmpty()) {
                item {
                    AnalyticsCard(
                        cornerRadius = 20.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "No focus sessions yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Complete a focus session or log study time in Streaks to see your 7-day trend, subject split, and peak hours here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                if (widthClass != AppWindowWidthClass.COMPACT) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            WeeklyTrendBarChart(
                                past7DaysMinutes = past7DaysMinutes,
                                dailyGoalMinutes = goalTarget,
                                modifier = Modifier.weight(1f)
                            )
                            SubjectDistributionChart(
                                subjectMinutes = subjectMinutes,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    item {
                        WeeklyTrendBarChart(
                            past7DaysMinutes = past7DaysMinutes,
                            dailyGoalMinutes = goalTarget
                        )
                    }

                    item {
                        SubjectDistributionChart(subjectMinutes = subjectMinutes)
                    }
                }

                item {
                    BestStudyHoursChart(timeSlotMinutes = timeSlotMinutes)
                }
            }

            item {
                BreakPassAnalyticsCard(breakPasses = breakPasses)
            }

            item {
                AchievementTrophiesCard(
                    sessions = sessions,
                    streakData = streakData,
                    onTriggerCelebration = {
                        celebrationParties = listOf(
                            Party(
                                speed = 0f,
                                maxSpeed = 30f,
                                damping = 0.9f,
                                spread = 360,
                                colors = listOf(0xFFF59E0B.toInt(), 0xFF3B82F6.toInt(), 0xFF10B981.toInt()),
                                emitter = Emitter(duration = 100, TimeUnit.MILLISECONDS).max(100),
                                position = Position.Relative(0.5, 0.4)
                            )
                        )
                    }
                )
            }
        }

        if (celebrationParties.isNotEmpty()) {
            KonfettiView(
                modifier = Modifier.fillMaxSize(),
                parties = celebrationParties
            )
        }
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = accentColor ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
