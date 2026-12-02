package com.drnitz.youcan.data.repository

import com.drnitz.youcan.data.local.dao.SessionDao
import com.drnitz.youcan.data.local.dao.StreakFreezeDao
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.local.entity.StreakFreezeEntity
import com.drnitz.youcan.domain.model.DayStudySummary
import com.drnitz.youcan.domain.model.StreakBadgeTier
import com.drnitz.youcan.domain.model.StreakData
import com.drnitz.youcan.domain.model.StreakInsightsSnapshot
import com.drnitz.youcan.domain.model.WeekDayProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

class StreakRepository(
    private val sessionDao: SessionDao,
    private val streakFreezeDao: StreakFreezeDao,
    private val context: android.content.Context? = null
) {

    val allFreezes: Flow<List<StreakFreezeEntity>> = streakFreezeDao.getAllFreezes()

    suspend fun applyStreakFreeze(date: LocalDate) {
        streakFreezeDao.insertFreeze(
            StreakFreezeEntity(dateEpochDay = date.toEpochDay())
        )
        runCatching {
            val appContext = context?.applicationContext ?: com.drnitz.youcan.YoucanApplication.instance
            com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(appContext)
        }
    }

    suspend fun isDateFrozen(date: LocalDate): Boolean {
        return streakFreezeDao.isFrozen(date.toEpochDay()) > 0
    }

    fun observeStreakData(
        dailyGoalMinutes: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<StreakData> {
        return combine(
            sessionDao.getAllSessions(),
            streakFreezeDao.getAllFreezes()
        ) { sessions, freezes ->
            calculateStreak(sessions, freezes, dailyGoalMinutes, zoneId)
        }
    }

    fun calculateStreak(
        sessions: List<com.drnitz.youcan.data.local.entity.FocusSessionEntity>,
        freezes: List<StreakFreezeEntity>,
        dailyGoalMinutes: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = LocalDate.now(zoneId)
    ): StreakData {
        val freezeEpochDays = freezes.map { it.dateEpochDay }.toSet()

        // Map sessions to local dates
        val dayMinutesMap = mutableMapOf<LocalDate, Int>()
        val daySessionsMap = mutableMapOf<LocalDate, MutableList<com.drnitz.youcan.data.local.entity.FocusSessionEntity>>()
        for (session in sessions) {
            val sessionDate = Instant.ofEpochMilli(session.startTime)
                .atZone(zoneId)
                .toLocalDate()
            val minutes = session.durationSeconds / 60
            dayMinutesMap[sessionDate] = (dayMinutesMap[sessionDate] ?: 0) + minutes
            daySessionsMap.getOrPut(sessionDate) { mutableListOf() }.add(session)
        }

        val todayMinutes = dayMinutesMap[today] ?: 0
        val isTodayMet = todayMinutes >= dailyGoalMinutes

        // Build past 30 days summaries for the heatmap calendar
        val past30Days = (0..29).map { offset ->
            val date = today.minusDays(offset.toLong())
            val mins = dayMinutesMap[date] ?: 0
            val isFrozen = freezeEpochDays.contains(date.toEpochDay())
            val met = mins >= dailyGoalMinutes
            val daySessions = daySessionsMap[date] ?: emptyList()
            val topSubject = daySessions
                .groupBy { it.subject }
                .maxByOrNull { entry -> entry.value.sumOf { it.durationSeconds } }
                ?.key ?: ""

            DayStudySummary(
                date = date,
                totalMinutes = mins,
                isGoalMet = met,
                isFrozen = isFrozen,
                topAppName = topSubject
            )
        }.reversed()

        // Calculate current streak
        // Check backwards starting from today (or yesterday if today is not yet met)
        var currentStreak = 0
        var checkDate = if (isTodayMet) today else today.minusDays(1)

        while (true) {
            val mins = dayMinutesMap[checkDate] ?: 0
            val isFrozen = freezeEpochDays.contains(checkDate.toEpochDay())

            if (mins >= dailyGoalMinutes) {
                currentStreak++
                checkDate = checkDate.minusDays(1)
            } else if (isFrozen) {
                // Streak freeze protects this day without breaking or incrementing streak
                checkDate = checkDate.minusDays(1)
            } else {
                // If today wasn't met, and yesterday also failed, current streak is 0
                break
            }
        }

        // Calculate longest streak historically
        val sortedDates = dayMinutesMap.keys.union(
            freezeEpochDays.map { LocalDate.ofEpochDay(it) }
        ).sorted()

        var longestStreak = 0
        var tempStreak = 0
        var prevDate: LocalDate? = null

        for (date in sortedDates) {
            val mins = dayMinutesMap[date] ?: 0
            val isFrozen = freezeEpochDays.contains(date.toEpochDay())
            val qualifies = mins >= dailyGoalMinutes || isFrozen

            if (qualifies) {
                if (prevDate == null || date == prevDate.plusDays(1)) {
                    if (mins >= dailyGoalMinutes) tempStreak++
                } else {
                    tempStreak = if (mins >= dailyGoalMinutes) 1 else 0
                }
                prevDate = date
                if (tempStreak > longestStreak) {
                    longestStreak = tempStreak
                }
            } else {
                tempStreak = 0
                prevDate = null
            }
        }

        if (currentStreak > longestStreak) {
            longestStreak = currentStreak
        }

        return StreakData(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            todayMinutes = todayMinutes,
            dailyGoalMinutes = dailyGoalMinutes,
            isGoalMetToday = isTodayMet,
            past30Days = past30Days,
            totalFrozenDays = freezes.size
        )
    }

    companion object {
        val BADGE_TIERS = listOf(
            StreakBadgeTier("Spark", 1, "Complete your first focus goal day"),
            StreakBadgeTier("Consistent", 3, "Stay on target 3 days in a row"),
            StreakBadgeTier("Challenger", 7, "Full 7-day consistency streak"),
            StreakBadgeTier("Builder", 14, "Two straight weeks of deep work"),
            StreakBadgeTier("Iron Focus", 30, "30-day discipline milestone"),
            StreakBadgeTier("Unstoppable", 60, "60-day mastery run")
        )

        /**
         * Derives week-over-week comparison telemetry, Monday-to-Sunday daily completion circles,
         * and badge milestone progress strictly from recorded session history.
         */
        fun computeStreakInsights(
            sessions: List<FocusSessionEntity>,
            streakData: StreakData,
            freezes: List<StreakFreezeEntity> = emptyList(),
            zoneId: ZoneId = ZoneId.systemDefault(),
            today: LocalDate = LocalDate.now(zoneId)
        ): StreakInsightsSnapshot {
            val freezeEpochDays = freezes.map { it.dateEpochDay }.toSet()
            val dayMinutesMap = mutableMapOf<LocalDate, Int>()
            var totalAllTimeSeconds = 0L

            for (session in sessions) {
                val date = Instant.ofEpochMilli(session.startTime).atZone(zoneId).toLocalDate()
                val mins = session.durationSeconds / 60
                dayMinutesMap[date] = (dayMinutesMap[date] ?: 0) + mins
                totalAllTimeSeconds += session.durationSeconds.coerceAtLeast(0)
            }

            val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val prevWeekStart = weekStart.minusWeeks(1)
            val weekLetters = listOf("M", "T", "W", "T", "F", "S", "S")

            val currentWeekDays = (0..6).map { offset ->
                val date = weekStart.plusDays(offset.toLong())
                val mins = dayMinutesMap[date] ?: 0
                val isFrozen = freezeEpochDays.contains(date.toEpochDay())
                val isGoalMet = streakData.dailyGoalMinutes > 0 && mins >= streakData.dailyGoalMinutes
                WeekDayProgress(
                    date = date,
                    dayInitial = weekLetters[offset],
                    dayOfMonth = date.dayOfMonth,
                    minutes = mins,
                    isGoalMet = isGoalMet,
                    isFrozen = isFrozen,
                    isFuture = date.isAfter(today),
                    isToday = date == today
                )
            }

            val currentWeekMins = currentWeekDays.map { it.minutes }
            val previousWeekMins = (0..6).map { offset ->
                dayMinutesMap[prevWeekStart.plusDays(offset.toLong())] ?: 0
            }

            val thisWeekTotal = currentWeekMins.sum()
            val lastWeekTotal = previousWeekMins.sum()
            val deltaPercent = if (lastWeekTotal > 0) {
                (((thisWeekTotal - lastWeekTotal).toFloat() / lastWeekTotal.toFloat()) * 100f).roundToInt()
            } else {
                null
            }

            // Consecutive calendar weeks where at least 1 day met the focus goal (or frozen)
            var weekStreakCount = 0
            var cursorWeek = weekStart
            while (true) {
                val weekQualified = (0..6).any { offset ->
                    val d = cursorWeek.plusDays(offset.toLong())
                    !d.isAfter(today) && (
                        (dayMinutesMap[d] ?: 0) >= streakData.dailyGoalMinutes ||
                            freezeEpochDays.contains(d.toEpochDay())
                        )
                }
                if (weekQualified) {
                    weekStreakCount++
                    cursorWeek = cursorWeek.minusWeeks(1)
                } else {
                    break
                }
            }

            val topSubjectThisWeek = sessions
                .asSequence()
                .filter {
                    val d = Instant.ofEpochMilli(it.startTime).atZone(zoneId).toLocalDate()
                    !d.isBefore(weekStart) && !d.isAfter(today)
                }
                .groupBy { it.subject.ifBlank { "General Focus" } }
                .maxByOrNull { (_, list) -> list.sumOf { it.durationSeconds } }
                ?.key ?: ""

            val milestoneDays = maxOf(streakData.currentStreak, streakData.longestStreak)
            val unlocked = BADGE_TIERS.filter { milestoneDays >= it.requiredDays }
            val currentBadge = unlocked.lastOrNull() ?: StreakBadgeTier("Starter", 0, "Complete your first goal day")
            val nextBadge = BADGE_TIERS.firstOrNull { milestoneDays < it.requiredDays }
            val daysToNext = nextBadge?.let { (it.requiredDays - milestoneDays).coerceAtLeast(1) } ?: 0

            val insightMessages = buildList {
                when {
                    deltaPercent != null && deltaPercent > 0 ->
                        add("You focused $deltaPercent% more this week than last week (${thisWeekTotal}m vs ${lastWeekTotal}m).")
                    deltaPercent != null && deltaPercent < 0 ->
                        add("This week sits at ${thisWeekTotal}m vs ${lastWeekTotal}m last week. One session closes the gap.")
                    thisWeekTotal > 0 ->
                        add("You logged ${thisWeekTotal}m of focus across ${currentWeekDays.count { it.minutes > 0 }} day(s) this week.")
                }
                if (topSubjectThisWeek.isNotBlank()) {
                    add("Top focus track this week: $topSubjectThisWeek.")
                }
                if (nextBadge != null) {
                    add("$daysToNext more streak day(s) unlocks the ${nextBadge.title} medal.")
                }
            }

            return StreakInsightsSnapshot(
                currentWeekDays = currentWeekDays,
                currentWeekMinutes = currentWeekMins,
                previousWeekMinutes = previousWeekMins,
                thisWeekTotalMinutes = thisWeekTotal,
                lastWeekTotalMinutes = lastWeekTotal,
                weekOverWeekDeltaPercent = deltaPercent,
                activeDays30d = streakData.past30Days.count { it.totalMinutes > 0 },
                totalSessionsCount = sessions.size,
                totalMinutesAllTime = (totalAllTimeSeconds / 60L).toInt(),
                currentWeekStreakCount = weekStreakCount,
                currentBadge = currentBadge,
                nextBadge = nextBadge,
                daysToNextBadge = daysToNext,
                topSubjectThisWeek = topSubjectThisWeek,
                insightMessages = insightMessages
            )
        }
    }
}
