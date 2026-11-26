package com.drnitz.youcan.core.ai

import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.domain.model.DailyAgendaSnapshot
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object AgendaSnapshotFormatter {

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")
    private val dateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d")

    fun toSpokenSummary(snapshot: DailyAgendaSnapshot, currentTime: LocalTime = LocalTime.now()): String {
        val parts = mutableListOf<String>()

        // 1. Time-aware greeting
        val greeting = when {
            currentTime.hour < 12 -> "Good morning!"
            currentTime.hour < 17 -> "Good afternoon!"
            else -> "Good evening!"
        }
        parts.add(greeting)

        // 2. Tasks breakdown
        val pending = snapshot.pendingTasks
        val completed = snapshot.completedTasks
        when {
            pending.isEmpty() && completed.isNotEmpty() -> {
                parts.add("You've completed all ${completed.size} tasks for today! Great job.")
            }
            pending.isEmpty() && completed.isEmpty() -> {
                parts.add("You have no tasks scheduled for today.")
            }
            else -> {
                val taskNames = pending.take(3).joinToString(", ") { it.task }
                val countText = if (pending.size == 1) "1 pending task" else "${pending.size} pending tasks"
                val highPriority = pending.firstOrNull { it.priority.equals("HIGH", ignoreCase = true) }
                val priorityNote = if (highPriority != null) " notably ${highPriority.task}, which is high priority." else "."
                parts.add("You have $countText: $taskNames$priorityNote")

                if (completed.isNotEmpty()) {
                    parts.add("You have already finished ${completed.size} tasks so far.")
                }
            }
        }

        // 3. Reminders
        if (snapshot.activeReminders.isNotEmpty()) {
            val first = snapshot.activeReminders.first()
            val timeStr = LocalTime.of(first.hour, first.minute).format(timeFormatter)
            if (snapshot.activeReminders.size == 1) {
                parts.add("You have a reminder at $timeStr for ${first.title}.")
            } else {
                parts.add("You have ${snapshot.activeReminders.size} reminders today, starting with ${first.title} at $timeStr.")
            }
        }

        // 4. Milestone / Countdown
        snapshot.nearestCountdown?.let { countdown ->
            val days = snapshot.nearestCountdownDays ?: 0L
            val milestoneText = when (days) {
                0L -> "Your milestone ${countdown.title} is today!"
                1L -> "Your milestone ${countdown.title} is tomorrow!"
                else -> "Your next milestone, ${countdown.title}, is in $days days."
            }
            parts.add(milestoneText)
        }

        // 5. Focus & Streak
        if (snapshot.todayFocusMinutes > 0) {
            val streakNote = if (snapshot.currentStreak > 0) " on a ${snapshot.currentStreak}-day streak" else ""
            parts.add("You have logged ${snapshot.todayFocusMinutes} minutes of focus today$streakNote.")
        } else if (snapshot.currentStreak > 0) {
            parts.add("Your streak is ${snapshot.currentStreak} days.")
        }

        return parts.joinToString(" ")
    }

    fun toSpokenCountdown(countdown: ExamCountdownEntity?, queryTitle: String? = null): String {
        if (countdown == null) {
            val cleanQuery = queryTitle?.trim().orEmpty()
            return if (cleanQuery.isNotEmpty() && !cleanQuery.equals("Milestone", ignoreCase = true)) {
                "I couldn't find an upcoming countdown matching $cleanQuery."
            } else {
                "You don't have any upcoming countdowns set."
            }
        }
        val targetDate = Instant.ofEpochMilli(countdown.targetEpochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val today = java.time.LocalDate.now()
        val days = ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0)
        val formattedTarget = targetDate.format(dateFormatter)

        return when (days) {
            0L -> "${countdown.title} is today!"
            1L -> "${countdown.title} is tomorrow, $formattedTarget."
            else -> "There are $days days left until ${countdown.title} on $formattedTarget."
        }
    }

    fun toStructuredMarkdown(snapshot: DailyAgendaSnapshot): String {
        val sb = StringBuilder()
        sb.append("# Today's Agenda (${snapshot.date})\n")
        sb.append("- Tasks: ${snapshot.pendingTasks.size} pending, ${snapshot.completedTasks.size} completed\n")
        if (snapshot.pendingTasks.isNotEmpty()) {
            val names = snapshot.pendingTasks.joinToString(", ") {
                if (it.priority.equals("HIGH", ignoreCase = true)) "${it.task} [HIGH]" else it.task
            }
            sb.append("  - Pending: $names\n")
        }
        if (snapshot.activeReminders.isNotEmpty()) {
            val rems = snapshot.activeReminders.joinToString(", ") {
                "${it.title} (${LocalTime.of(it.hour, it.minute).format(timeFormatter)})"
            }
            sb.append("- Reminders: $rems\n")
        }
        snapshot.nearestCountdown?.let {
            val days = snapshot.nearestCountdownDays ?: 0L
            sb.append("- Nearest Milestone: ${it.title} in $days days\n")
        }
        sb.append("- Focus: ${snapshot.todayFocusMinutes} min logged | Streak: ${snapshot.currentStreak} days\n")
        return sb.toString().trimEnd()
    }
}
