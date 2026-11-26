package com.drnitz.youcan.data.repository

import com.drnitz.youcan.core.ai.VoiceContext
import com.drnitz.youcan.core.ai.VoiceTextMatcher
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.domain.model.DailyAgendaSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

class VoiceAgendaRepository(
    private val database: YoucanDatabase,
    private val streakRepository: StreakRepository? = null
) {
    suspend fun getDailyAgendaSnapshot(
        date: LocalDate = LocalDate.now(),
        dailyGoalMinutes: Int = 120
    ): DailyAgendaSnapshot = withContext(Dispatchers.IO) {
        val zoneId = ZoneId.systemDefault()
        val todayEpochDay = date.toEpochDay()
        val nowMillis = System.currentTimeMillis()

        val allPlans = database.dailyPlanDao().getPlansForDaySync(todayEpochDay)
        val pendingTasks = allPlans.filter { !it.isCompleted }
        val completedTasks = allPlans.filter { it.isCompleted }

        val enabledReminders = database.reminderDao().getEnabledRemindersSync()
        val todayDayOfWeek = date.dayOfWeek.value.toString()
        val todayReminders = enabledReminders.filter { reminder ->
            isReminderActiveToday(reminder, todayEpochDay, todayDayOfWeek)
        }

        val upcomingCountdowns = database.countdownDao().getAllUpcomingCountdownsSync(nowMillis)
        val nearestCountdown = upcomingCountdowns.firstOrNull()

        val startOfDayMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endOfDayMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1
        val todayStudySeconds = database.sessionDao().getTotalStudySecondsSync(startOfDayMillis, endOfDayMillis) ?: 0L
        val todayFocusMinutes = (todayStudySeconds / 60).toInt()

        val currentStreak = runCatching {
            val sessions = database.sessionDao().getAllSessionsSync()
            val freezes = database.streakFreezeDao().getAllFreezesSync()
            val streakRepo = streakRepository ?: StreakRepository(database.sessionDao(), database.streakFreezeDao())
            val streakData = streakRepo.calculateStreak(sessions, freezes, dailyGoalMinutes, zoneId, date)
            streakData.currentStreak
        }.getOrDefault(0)

        DailyAgendaSnapshot(
            date = date,
            pendingTasks = pendingTasks,
            completedTasks = completedTasks,
            activeReminders = todayReminders,
            nearestCountdown = nearestCountdown,
            allCountdowns = upcomingCountdowns,
            currentStreak = currentStreak,
            todayFocusMinutes = todayFocusMinutes,
            dailyGoalMinutes = dailyGoalMinutes
        )
    }

    suspend fun getVoiceContext(date: LocalDate = LocalDate.now()): VoiceContext = withContext(Dispatchers.IO) {
        val nowMillis = System.currentTimeMillis()
        val upcomingCountdowns = database.countdownDao().getAllUpcomingCountdownsSync(nowMillis)
        val plans = database.dailyPlanDao().getPlansForDaySync(date.toEpochDay())

        VoiceContext(
            countdownTitles = upcomingCountdowns.map { it.title }.distinct(),
            subjects = upcomingCountdowns.mapNotNull { it.subject.takeIf(String::isNotBlank) }.distinct(),
            taskTitles = plans.map { it.task }.distinct()
        )
    }

    suspend fun findCountdown(query: String): ExamCountdownEntity? = withContext(Dispatchers.IO) {
        val nowMillis = System.currentTimeMillis()
        val list = database.countdownDao().getAllUpcomingCountdownsSync(nowMillis)
        if (list.isEmpty()) return@withContext null

        val cleanQuery = VoiceTextMatcher.normalizeForMatch(query)
        val genericQueries = setOf("", "milestone", "countdown", "exam", "next", "nearest", "upcoming")
        if (cleanQuery in genericQueries) {
            return@withContext list.firstOrNull()
        }

        var bestItem: ExamCountdownEntity? = null
        var bestScore = 0f
        for (item in list) {
            val titleScore = VoiceTextMatcher.tokenMatchScore(cleanQuery, item.title)
            val subjectScore = if (item.subject.isNotBlank()) {
                VoiceTextMatcher.tokenMatchScore(cleanQuery, item.subject)
            } else {
                0f
            }
            val score = max(titleScore, subjectScore)
            if (score > bestScore) {
                bestScore = score
                bestItem = item
            }
        }
        if (bestScore >= 0.45f) bestItem else null
    }

    private fun isReminderActiveToday(
        reminder: StudyReminderEntity,
        todayEpochDay: Long,
        todayDayOfWeek: String
    ): Boolean {
        if (!reminder.isEnabled) return false
        if (reminder.daysOfWeek.isBlank()) {
            return reminder.oneOffDateEpochDay == null || reminder.oneOffDateEpochDay == todayEpochDay
        }
        val days = reminder.daysOfWeek.split(",").map { it.trim() }
        return days.contains(todayDayOfWeek)
    }
}
