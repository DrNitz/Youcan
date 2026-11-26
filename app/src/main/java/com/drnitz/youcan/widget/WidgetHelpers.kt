package com.drnitz.youcan.widget

import android.content.Context
import android.content.SharedPreferences
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.QuoteProvider
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object WidgetHelpers {

    private const val PREFS_NAME = "youcan_widget_prefs"
    private const val KEY_QUOTE_SYNC_DAY = "quote_sync_epoch_day"
    private const val KEY_QUOTE_SYNC_CATEGORY = "quote_sync_category"
    private const val KEY_QUOTE_SYNC_INDEX = "quote_sync_index"
    private const val KEY_LAST_SYNC_MILLIS = "widget_last_sync_millis"

    val syncedQuoteRevision = MutableStateFlow(0L)

    fun recordSyncTimestamp(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit().putLong(KEY_LAST_SYNC_MILLIS, nowMillis).apply()
    }

    fun formatSyncStatusLabel(
        sp: SharedPreferences,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val lastSync = sp.getLong(KEY_LAST_SYNC_MILLIS, 0L)
        if (lastSync <= 0L) return "● SYNCED"
        val timeText = Instant.ofEpochMilli(lastSync)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("HH:mm"))
        return "● SYNCED $timeText"
    }

    fun buildQuotePool(
        category: QuoteCategory,
        activeMantras: List<UserMantraEntity>
    ): List<Quote> {
        val base = QuoteProvider.getQuotesForCategory(category)
        if (activeMantras.isEmpty()) return base
        val mantraQuotes = activeMantras.map {
            Quote(text = it.text, author = "Personal Mantra", category = category)
        }
        return mantraQuotes + base
    }

    fun resolveSyncedQuoteIndex(
        sp: SharedPreferences,
        category: QuoteCategory,
        totalQuotes: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (totalQuotes <= 0) return 0
        val defaultIdx = resolveDefaultQuoteIndex(totalQuotes, today)
        val savedDay = sp.getLong(KEY_QUOTE_SYNC_DAY, Long.MIN_VALUE)
        val savedCat = sp.getString(KEY_QUOTE_SYNC_CATEGORY, null)
        val raw = if (savedDay == today.toEpochDay() && savedCat == category.id) {
            sp.getInt(KEY_QUOTE_SYNC_INDEX, defaultIdx)
        } else {
            defaultIdx
        }
        return ((raw % totalQuotes) + totalQuotes) % totalQuotes
    }

    fun getSyncedQuoteIndex(
        context: Context,
        category: QuoteCategory,
        totalQuotes: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return resolveSyncedQuoteIndex(sp, category, totalQuotes, today)
    }

    fun setSyncedQuoteIndex(
        context: Context,
        category: QuoteCategory,
        index: Int,
        totalQuotes: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (totalQuotes <= 0) return 0
        val safeIdx = ((index % totalQuotes) + totalQuotes) % totalQuotes
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putLong(KEY_QUOTE_SYNC_DAY, today.toEpochDay())
            .putString(KEY_QUOTE_SYNC_CATEGORY, category.id)
            .putInt(KEY_QUOTE_SYNC_INDEX, safeIdx)
            .apply()
        syncedQuoteRevision.value = syncedQuoteRevision.value + 1L
        return safeIdx
    }

    fun advanceSyncedQuoteIndex(
        context: Context,
        category: QuoteCategory,
        totalQuotes: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (totalQuotes <= 0) return 0
        val current = getSyncedQuoteIndex(context, category, totalQuotes, today)
        return setSyncedQuoteIndex(context, category, current + 1, totalQuotes, today)
    }

    fun calculateCalendarDaysRemaining(
        targetEpochMillis: Long,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val targetDate = Instant.ofEpochMilli(targetEpochMillis).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0L)
    }

    fun formatCountdownBadge(
        targetEpochMillis: Long,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val remainingMillis = (targetEpochMillis - nowMillis).coerceAtLeast(0L)
        if (remainingMillis == 0L) return "DUE NOW"
        val totalMinutes = remainingMillis / 60_000L
        val totalHours = totalMinutes / 60L
        val days = totalHours / 24L
        val hours = totalHours % 24L
        val minutes = totalMinutes % 60L
        return when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${minutes}m"
            else -> "${minutes.coerceAtLeast(1L)}m left"
        }
    }

    fun formatCountdownSubtitle(
        countdown: ExamCountdownEntity,
        nowMillis: Long = System.currentTimeMillis(),
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dateStr = Instant.ofEpochMilli(countdown.targetEpochMillis)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("MMM d"))
        val diffDays = calculateCalendarDaysRemaining(countdown.targetEpochMillis, today, zoneId)
        val hoursPart = when {
            diffDays == 0L -> "TODAY"
            diffDays == 1L -> "TOMORROW • $dateStr"
            else -> dateStr
        }
        val cleanSubject = countdown.subject.trim()
        return if (cleanSubject.isNotEmpty()) "$hoursPart • $cleanSubject" else hoursPart
    }

    fun computeCountdownProgress(
        countdown: ExamCountdownEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Float {
        val span = (countdown.targetEpochMillis - countdown.createdAtEpochMillis).coerceAtLeast(1L)
        if (countdown.createdAtEpochMillis <= 0L || countdown.targetEpochMillis <= countdown.createdAtEpochMillis) {
            return 0.15f
        }
        val elapsed = (nowMillis - countdown.createdAtEpochMillis).coerceIn(0L, span)
        return (elapsed.toFloat() / span.toFloat()).coerceIn(0.05f, 1.0f)
    }

    fun prioritizeTasksForWidget(tasks: List<DailyPlanEntity>): List<DailyPlanEntity> {
        return tasks.sortedWith(compareBy<DailyPlanEntity> { it.isCompleted }.thenBy { it.id })
    }

    fun prioritizeRemindersForWidget(reminders: List<StudyReminderEntity>): List<StudyReminderEntity> {
        return reminders.sortedWith(
            compareByDescending<StudyReminderEntity> { it.isEnabled }
                .thenBy { it.hour }
                .thenBy { it.minute }
        )
    }

    fun resolveDefaultQuoteIndex(totalQuotes: Int, today: LocalDate = LocalDate.now()): Int {
        if (totalQuotes <= 0) return 0
        return ((today.toEpochDay() % totalQuotes).toInt() + totalQuotes) % totalQuotes
    }

    fun resolveQuoteIndex(
        sp: SharedPreferences,
        appWidgetId: Int,
        glanceKey: String,
        totalQuotes: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        val defaultIdx = resolveDefaultQuoteIndex(totalQuotes, today)
        val raw = when {
            appWidgetId > 0 && sp.contains("quote_index_$appWidgetId") -> sp.getInt("quote_index_$appWidgetId", defaultIdx)
            sp.contains("quote_index_$glanceKey") -> sp.getInt("quote_index_$glanceKey", defaultIdx)
            else -> defaultIdx
        }
        return if (totalQuotes > 0) ((raw % totalQuotes) + totalQuotes) % totalQuotes else 0
    }

    fun resolveCountdownIndex(
        sp: SharedPreferences,
        appWidgetId: Int,
        glanceKey: String,
        upcomingCount: Int
    ): Int {
        if (upcomingCount <= 0) return 0
        val raw = when {
            appWidgetId > 0 && sp.contains("countdown_index_$appWidgetId") -> sp.getInt("countdown_index_$appWidgetId", 0)
            else -> sp.getInt("countdown_index_$glanceKey", 0)
        }
        return ((raw % upcomingCount) + upcomingCount) % upcomingCount
    }

    fun formatTaskReminderTime(hour: Int, minute: Int): String {
        val amPm = if (hour >= 12) "PM" else "AM"
        val h = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "$h:${String.format("%02d", minute)}$amPm"
    }

    fun formatReminderDaysSummary(daysOfWeek: String): String {
        return when {
            daysOfWeek.isBlank() -> "One-off"
            daysOfWeek == "1,2,3,4,5,6,7" -> "Daily"
            daysOfWeek == "1,2,3,4,5" -> "Weekdays"
            daysOfWeek == "6,7" -> "Weekends"
            else -> daysOfWeek.split(",").mapNotNull {
                when (it.trim()) {
                    "1" -> "Mon"
                    "2" -> "Tue"
                    "3" -> "Wed"
                    "4" -> "Thu"
                    "5" -> "Fri"
                    "6" -> "Sat"
                    "7" -> "Sun"
                    else -> null
                }
            }.joinToString(", ")
        }
    }

    fun glanceWidgetForReceiverClass(className: String?): GlanceWidgetBinding {
        return when (className) {
            TasksWidgetReceiver::class.java.name -> GlanceWidgetBinding(TasksGlanceWidget(), isPreset = true, presetLabel = "Tasks Checklist")
            RemindersWidgetReceiver::class.java.name -> GlanceWidgetBinding(RemindersGlanceWidget(), isPreset = true, presetLabel = "Study Reminders")
            CountdownWidgetReceiver::class.java.name -> GlanceWidgetBinding(CountdownGlanceWidget(), isPreset = true, presetLabel = "Countdowns")
            StreakWidgetReceiver::class.java.name -> GlanceWidgetBinding(StreakGlanceWidget(), isPreset = true, presetLabel = "Focus Streak")
            DashboardWidgetReceiver::class.java.name -> GlanceWidgetBinding(DashboardGlanceWidget(), isPreset = false, presetLabel = "Daily Dashboard")
            AnalyticsWidgetReceiver::class.java.name -> GlanceWidgetBinding(AnalyticsGlanceWidget(), isPreset = true, presetLabel = "Weekly Analytics")
            QuoteWidgetReceiver::class.java.name -> GlanceWidgetBinding(QuoteGlanceWidget(), isPreset = true, presetLabel = "Daily Quote")
            UsageWidgetReceiver::class.java.name -> GlanceWidgetBinding(UsageGlanceWidget(), isPreset = true, presetLabel = "Digital Balance")
            else -> GlanceWidgetBinding(YoucanGlanceWidget(), isPreset = false, presetLabel = "Custom Widget")
        }
    }
}

data class GlanceWidgetBinding(
    val widget: androidx.glance.appwidget.GlanceAppWidget,
    val isPreset: Boolean,
    val presetLabel: String
)
