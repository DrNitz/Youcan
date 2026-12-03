package com.drnitz.youcan.widget

import android.content.Context
import android.content.SharedPreferences
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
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

enum class QuoteSourceMode(val id: String, val label: String) {
    ALL("ALL", "All Quotes"),
    FAVORITES_ONLY("FAVORITES_ONLY", "Favorites Only"),
    CUSTOM_ONLY("CUSTOM_ONLY", "My Quotes Only");

    companion object {
        fun fromId(id: String?): QuoteSourceMode =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

object WidgetHelpers {

    private const val PREFS_NAME = "youcan_widget_prefs"
    private const val KEY_QUOTE_SYNC_DAY = "quote_sync_epoch_day"
    private const val KEY_QUOTE_SYNC_CATEGORY = "quote_sync_category"
    private const val KEY_QUOTE_SYNC_INDEX = "quote_sync_index"
    private const val KEY_QUOTE_SOURCE_MODE = "quote_source_mode"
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
        if (lastSync <= 0L) return "SYNCED"
        val timeText = Instant.ofEpochMilli(lastSync)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("HH:mm"))
        return "SYNCED $timeText"
    }

    fun computeWeeklyDayMinutes(
        sessions: List<com.drnitz.youcan.data.local.entity.FocusSessionEntity>,
        today: LocalDate,
        zoneId: ZoneId
    ): List<Int> {
        val startOfWeek = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val totals = MutableList(7) { 0 }
        for (session in sessions) {
            val date = Instant.ofEpochMilli(session.startTime).atZone(zoneId).toLocalDate()
            val idx = ChronoUnit.DAYS.between(startOfWeek, date).toInt()
            if (idx in 0..6) {
                totals[idx] += (session.durationSeconds / 60).coerceAtLeast(0)
            }
        }
        return totals
    }

    fun resolveQuoteSourceMode(sp: SharedPreferences): QuoteSourceMode =
        QuoteSourceMode.fromId(sp.getString(KEY_QUOTE_SOURCE_MODE, null))

    fun getQuoteSourceMode(context: Context): QuoteSourceMode =
        resolveQuoteSourceMode(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun setQuoteSourceMode(context: Context, mode: QuoteSourceMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUOTE_SOURCE_MODE, mode.id)
            .apply()
        syncedQuoteRevision.value = syncedQuoteRevision.value + 1L
    }

    /** Splits multi-line custom quote drafts cleanly while stripping common bullet/list markers. */
    fun parseBulkCustomQuotes(rawInput: String): List<String> {
        return rawInput.lineSequence()
            .map { line ->
                line.trim()
                    .replace(Regex("""^(?:[-*•]+|\d+[.)])\s*"""), "")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    fun buildQuotePool(
        category: QuoteCategory,
        activeMantras: List<UserMantraEntity>,
        favoriteQuotes: List<FavoriteQuoteEntity> = emptyList(),
        sourceMode: QuoteSourceMode = QuoteSourceMode.ALL
    ): List<Quote> {
        val base = QuoteProvider.getQuotesForCategory(category)
        val mantraQuotes = activeMantras.map {
            Quote(text = it.text, author = "Personal Mantra", category = category)
        }
        return when (sourceMode) {
            QuoteSourceMode.CUSTOM_ONLY -> {
                if (mantraQuotes.isNotEmpty()) mantraQuotes else base
            }
            QuoteSourceMode.FAVORITES_ONLY -> {
                if (favoriteQuotes.isNotEmpty()) {
                    favoriteQuotes.map { fav ->
                        val favCategory = QuoteCategory.entries.firstOrNull {
                            it.id.equals(fav.category, ignoreCase = true) ||
                                it.name.equals(fav.category, ignoreCase = true)
                        } ?: category
                        Quote(text = fav.quoteText, author = fav.author, category = favCategory)
                    }
                } else {
                    if (mantraQuotes.isEmpty()) base else mantraQuotes + base
                }
            }
            QuoteSourceMode.ALL -> {
                if (mantraQuotes.isEmpty()) base else mantraQuotes + base
            }
        }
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
        val startAnchor = when {
            countdown.startEpochMillis > 0L && countdown.targetEpochMillis > countdown.startEpochMillis ->
                countdown.startEpochMillis
            countdown.createdAtEpochMillis > 0L && countdown.targetEpochMillis > countdown.createdAtEpochMillis ->
                countdown.createdAtEpochMillis
            else -> 0L
        }
        if (startAnchor <= 0L) {
            return 0.15f
        }
        val span = (countdown.targetEpochMillis - startAnchor).coerceAtLeast(1L)
        val elapsed = (nowMillis - startAnchor).coerceIn(0L, span)
        return (elapsed.toFloat() / span.toFloat()).coerceIn(0.05f, 1.0f)
    }

    /**
     * Single source of truth for all countdown widget styles (Retro Calendar, Flipping Calendar,
     * Concentric Circles, Progress Bar) so displayed days/hours always match the app's real countdown.
     */
    fun computeCountdownMetrics(
        countdown: ExamCountdownEntity,
        nowMillis: Long = System.currentTimeMillis(),
        today: LocalDate = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CountdownWidgetMetrics {
        val remainingMillis = (countdown.targetEpochMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = remainingMillis / 60_000L
        val totalHours = totalMinutes / 60L
        val daysLeft = totalHours / 24L
        val calendarDays = calculateCalendarDaysRemaining(countdown.targetEpochMillis, today, zoneId)
        val bigValue = when {
            daysLeft > 0L -> daysLeft.toString()
            totalHours > 0L -> "${totalHours}h"
            totalMinutes > 0L -> "${totalMinutes}m"
            else -> "NOW"
        }
        val unitLabel = when {
            daysLeft > 1L -> "DAYS"
            daysLeft == 1L -> "DAY"
            totalHours > 1L -> "HOURS"
            totalHours == 1L -> "HOUR"
            totalMinutes > 0L -> "MINS"
            else -> "DUE"
        }
        val concentricTop = when {
            daysLeft > 0L -> "${daysLeft}d"
            totalHours > 0L -> "${totalHours}h"
            totalMinutes > 0L -> "${totalMinutes}m"
            else -> "NOW"
        }
        val headerDate = Instant.ofEpochMilli(countdown.targetEpochMillis)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("MMM d"))
            .uppercase()
        val kicker = when (calendarDays) {
            0L -> "IT'S TODAY"
            1L -> "TOMORROW"
            else -> "COUNTDOWN"
        }
        return CountdownWidgetMetrics(
            daysLeft = daysLeft,
            totalHoursLeft = totalHours,
            calendarDays = calendarDays,
            progress = computeCountdownProgress(countdown, nowMillis),
            bigValueText = bigValue,
            unitLabel = unitLabel,
            concentricTopText = concentricTop,
            headerDateText = headerDate,
            badgeText = formatCountdownBadge(countdown.targetEpochMillis, today, zoneId, nowMillis),
            subtitleText = formatCountdownSubtitle(countdown, nowMillis, today, zoneId),
            kickerText = kicker
        )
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

data class CountdownWidgetMetrics(
    val daysLeft: Long,
    val totalHoursLeft: Long,
    val calendarDays: Long,
    val progress: Float,
    val bigValueText: String,
    val unitLabel: String,
    val concentricTopText: String,
    val headerDateText: String,
    val badgeText: String,
    val subtitleText: String,
    val kickerText: String
)

data class GlanceWidgetBinding(
    val widget: androidx.glance.appwidget.GlanceAppWidget,
    val isPreset: Boolean,
    val presetLabel: String
)
