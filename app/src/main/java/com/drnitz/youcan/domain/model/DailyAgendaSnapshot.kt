package com.drnitz.youcan.domain.model

import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DailyAgendaSnapshot(
    val date: LocalDate,
    val pendingTasks: List<DailyPlanEntity>,
    val completedTasks: List<DailyPlanEntity>,
    val activeReminders: List<StudyReminderEntity>,
    val nearestCountdown: ExamCountdownEntity?,
    val allCountdowns: List<ExamCountdownEntity>,
    val currentStreak: Int,
    val todayFocusMinutes: Int,
    val dailyGoalMinutes: Int = 120
) {
    val totalTasksCount: Int get() = pendingTasks.size + completedTasks.size
    val completedTasksCount: Int get() = completedTasks.size

    val nearestCountdownDays: Long?
        get() = nearestCountdown?.let { cd ->
            val targetDate = Instant.ofEpochMilli(cd.targetEpochMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            ChronoUnit.DAYS.between(date, targetDate).coerceAtLeast(0)
        }
}
