package com.drnitz.youcan.domain.model

import androidx.compose.runtime.Immutable
import com.drnitz.youcan.data.quotes.CalmingQuotes
import com.drnitz.youcan.data.quotes.ComputerScienceQuotes
import com.drnitz.youcan.data.quotes.EngineeringQuotes
import com.drnitz.youcan.data.quotes.GeneralQuotes
import com.drnitz.youcan.data.quotes.HappyQuotes
import com.drnitz.youcan.data.quotes.MedicalQuotes
import com.drnitz.youcan.data.quotes.MotivationalQuotes
import com.drnitz.youcan.data.quotes.StudentQuotes
import java.time.LocalDate

enum class TimerPhase(val displayName: String) {
    FOCUS("Focus"),
    SHORT_BREAK("Short Break"),
    LONG_BREAK("Long Break")
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

@Immutable
data class TimerSnapshot(
    val phase: TimerPhase = TimerPhase.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
    val currentCycle: Int = 1,
    val totalCycles: Int = 4,
    val subject: String = "General Study",
    val note: String = "",
    val targetEndRealtime: Long = 0L
)

@Immutable
data class HourlyUsageStat(
    val hour: Int, // 0..23
    val focusMinutes: Int = 0,
    val distractingMinutes: Int = 0,
    val productiveAppMinutes: Int = 0
)

@Immutable
data class DayStudySummary(
    val date: LocalDate,
    val totalMinutes: Int,
    val isGoalMet: Boolean,
    val isFrozen: Boolean,
    val topAppName: String = ""
)

@Immutable
data class WeekDayProgress(
    val date: LocalDate,
    val dayInitial: String,
    val dayOfMonth: Int,
    val minutes: Int,
    val isGoalMet: Boolean,
    val isFrozen: Boolean,
    val isFuture: Boolean,
    val isToday: Boolean
)

@Immutable
data class StreakBadgeTier(
    val title: String,
    val requiredDays: Int,
    val subtitle: String
)

@Immutable
data class StreakInsightsSnapshot(
    val currentWeekDays: List<WeekDayProgress> = emptyList(),
    val currentWeekMinutes: List<Int> = List(7) { 0 },
    val previousWeekMinutes: List<Int> = List(7) { 0 },
    val thisWeekTotalMinutes: Int = 0,
    val lastWeekTotalMinutes: Int = 0,
    val weekOverWeekDeltaPercent: Int? = null,
    val activeDays30d: Int = 0,
    val totalSessionsCount: Int = 0,
    val totalMinutesAllTime: Int = 0,
    val currentWeekStreakCount: Int = 0,
    val currentBadge: StreakBadgeTier = StreakBadgeTier("Starter", 0, "Complete your first goal day"),
    val nextBadge: StreakBadgeTier? = StreakBadgeTier("Spark", 1, "Build your first day streak"),
    val daysToNextBadge: Int = 1,
    val topSubjectThisWeek: String = "",
    val insightMessages: List<String> = emptyList()
)

@Immutable
data class StreakData(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val todayMinutes: Int = 0,
    val dailyGoalMinutes: Int = 120,
    val isGoalMetToday: Boolean = false,
    val past30Days: List<DayStudySummary> = emptyList(),
    val totalFrozenDays: Int = 0
)

@Immutable
data class CountdownPhaseItem(
    val id: Long = 0L,
    val countdownId: Long = 0L,
    val orderIndex: Int = 0,
    val title: String,
    val durationDays: Int,
    val colorHex: Long = 0xFF7EB09B
)

@Immutable
data class CountdownDailyStarItem(
    val id: Long = 0L,
    val countdownId: Long = 0L,
    val dateEpochDay: Long,
    val focusedMinutes: Int,
    val targetMinutes: Int,
    val phaseTitle: String = "",
    val earnedStar: Boolean = false
)

@Immutable
data class ActivePhaseStatus(
    val phase: CountdownPhaseItem,
    val phaseIndex: Int,
    val totalPhases: Int,
    val dayInPhase: Int,
    val startDayOffset: Int,
    val endDayOffset: Int
)

@Immutable
data class CountdownItem(
    val id: Long = 0L,
    val title: String,
    val targetEpochMillis: Long,
    val subject: String = "",
    val reminderOffsetsMinutes: List<Int> = listOf(1440, 60),
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val dailyTargetMinutes: Int = 0,
    val startEpochMillis: Long = createdAtEpochMillis,
    val phases: List<CountdownPhaseItem> = emptyList(),
    val stars: List<CountdownDailyStarItem> = emptyList(),
    val todayFocusedMinutes: Int = 0,
    val totalFocusedMinutes: Int = 0,
    val activePhase: ActivePhaseStatus? = null
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() >= targetEpochMillis

    val earnedStarsCount: Int
        get() = stars.count { it.earnedStar }

    val activeFocusTag: String
        get() = activePhase?.phase?.title?.ifBlank { subject } ?: subject.ifBlank { title }
}

@Immutable
data class StudyReminderItem(
    val id: Long = 0L,
    val title: String,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: List<Int> = emptyList(), // 1=Mon .. 7=Sun
    val oneOffDate: LocalDate? = null,
    val isEnabled: Boolean = true,
    val linkedPlanId: Long? = null,
    val isCompleted: Boolean = false
)

@Immutable
enum class TaskPriority(val displayName: String, val level: Int) {
    LOW("Low", 0),
    MEDIUM("Medium", 1),
    HIGH("High", 2),
    URGENT("Urgent", 3);

    companion object {
        fun fromString(value: String): TaskPriority {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: MEDIUM
        }
    }
}

@Immutable
data class SubTask(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val isCompleted: Boolean = false,
    val durationMinutes: Int = 0,
    val movedToDateEpochDay: Long? = null,
    val movedFromDateEpochDay: Long? = null
) {
    val isResolved: Boolean
        get() = isCompleted || movedToDateEpochDay != null
}

@Immutable
data class TaskItem(
    val id: Long = 0L,
    val task: String,
    val date: LocalDate = LocalDate.now(),
    val isCompleted: Boolean = false,
    val targetMinutes: Int = 0,
    val estimatedMinutes: Int = targetMinutes,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val subtasks: List<SubTask> = emptyList(),
    val hasReminder: Boolean = false,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val startMinuteOfDay: Int? = null,
    val endMinuteOfDay: Int? = null,
    val categoryLabel: String = "",
    val seriesKey: String = "",
    val movedToDateEpochDay: Long? = null,
    val movedFromDateEpochDay: Long? = null,
    val linkedReminderId: Long? = null
) {
    val resolvedSubtasksCount: Int
        get() = subtasks.count { it.isResolved }

    val completionFraction: Float
        get() = when {
            subtasks.isNotEmpty() -> (resolvedSubtasksCount.toFloat() / subtasks.size.toFloat()).coerceIn(0f, 1f)
            isCompleted || movedToDateEpochDay != null -> 1f
            else -> 0f
        }

    val completionPercent: Int
        get() = (completionFraction * 100f).toInt().coerceIn(0, 100)

    val isEffectivelyDone: Boolean
        get() = if (subtasks.isNotEmpty()) {
            subtasks.all { it.isResolved }
        } else {
            isCompleted || movedToDateEpochDay != null
        }

    val scheduleDurationMinutes: Int
        get() = when {
            startMinuteOfDay != null && endMinuteOfDay != null && endMinuteOfDay > startMinuteOfDay ->
                endMinuteOfDay - startMinuteOfDay
            subtasks.any { it.durationMinutes > 0 } ->
                subtasks.sumOf { it.durationMinutes.coerceAtLeast(0) }
            estimatedMinutes > 0 -> estimatedMinutes
            else -> targetMinutes
        }

    val reminderFormatted: String?
        get() {
            if (!hasReminder || reminderHour == null || reminderMinute == null) return null
            val h = reminderHour
            val m = reminderMinute
            val amPm = if (h >= 12) "PM" else "AM"
            val displayHour = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            return String.format("%d:%02d %s", displayHour, m, amPm)
        }
}

typealias DailyPlanItem = TaskItem

@Immutable
enum class QuoteCategory(
    val id: String,
    val displayName: String,
    val description: String
) {
    MEDICAL("medical", "Medical", "Healing, compassion, clinical dedication, and human care"),
    STUDENTS("students", "Students", "Academic rigor, study habits, and learning mindset"),
    MOTIVATIONAL("motivational", "Motivational", "Grit, resilience, discipline, and perseverance"),
    HAPPY("happy", "Happy", "Joy, gratitude, kindness, and everyday wonder"),
    CALMING("calming", "Calming", "Stillness, stoicism, peace of mind, and breathing room"),
    ENGINEERING("engineering", "Engineering", "Builders, inventors, precision, and problem solving"),
    COMPUTER_SCIENCE("computer_science", "Computer Science", "Algorithms, clean code, systems, and computing pioneers"),
    GENERAL("general", "General", "Timeless philosophy, wisdom, and life reflections");

    companion object {
        fun fromId(id: String?): QuoteCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GENERAL
    }
}

@Immutable
data class Quote(
    val text: String,
    val author: String,
    val category: QuoteCategory = QuoteCategory.GENERAL
)

object QuoteProvider {
    val quotesByCategory: Map<QuoteCategory, List<Quote>> by lazy {
        mapOf(
            QuoteCategory.MEDICAL to MedicalQuotes.list,
            QuoteCategory.STUDENTS to StudentQuotes.list,
            QuoteCategory.MOTIVATIONAL to MotivationalQuotes.list,
            QuoteCategory.HAPPY to HappyQuotes.list,
            QuoteCategory.CALMING to CalmingQuotes.list,
            QuoteCategory.ENGINEERING to EngineeringQuotes.list,
            QuoteCategory.COMPUTER_SCIENCE to ComputerScienceQuotes.list,
            QuoteCategory.GENERAL to GeneralQuotes.list
        )
    }

    val quotes: List<Quote> by lazy {
        quotesByCategory.values.flatten()
    }

    fun getQuotesForCategory(category: QuoteCategory): List<Quote> {
        return quotesByCategory[category] ?: GeneralQuotes.list
    }

    fun getQuoteForDate(date: LocalDate = LocalDate.now(), category: QuoteCategory = QuoteCategory.GENERAL): Quote {
        val pool = getQuotesForCategory(category)
        if (pool.isEmpty()) return quotes.first()
        val index = (date.toEpochDay() % pool.size).toInt().let { if (it < 0) it + pool.size else it }
        return pool[index]
    }

    fun getQuoteByIndex(index: Int, category: QuoteCategory? = null): Quote {
        val pool = if (category != null) getQuotesForCategory(category) else quotes
        if (pool.isEmpty()) return Quote("Stay focused.", "YouCan", QuoteCategory.GENERAL)
        val safeIndex = (index % pool.size).let { if (it < 0) it + pool.size else it }
        return pool[safeIndex]
    }
}

enum class AppUsageCategory {
    NEUTRAL,
    PRODUCTIVE,
    DISTRACTING
}

@Immutable
data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val totalTimeMillis: Long,
    val inSessionTimeMillis: Long = 0L,
    val outSessionTimeMillis: Long = 0L,
    val isDistracting: Boolean = false,
    val isProductive: Boolean = false
) {
    val category: AppUsageCategory
        get() = when {
            isProductive -> AppUsageCategory.PRODUCTIVE
            isDistracting -> AppUsageCategory.DISTRACTING
            else -> AppUsageCategory.NEUTRAL
        }
}
