package com.drnitz.youcan.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.SessionRepository
import com.drnitz.youcan.data.repository.StreakRepository
import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.domain.model.Quote
import com.drnitz.youcan.domain.model.QuoteProvider
import com.drnitz.youcan.domain.model.StreakData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class WidgetComponent(val displayName: String) {
    TASKS("Tasks Checklist"),
    REMINDERS("Study Reminders"),
    STREAK("Focus Streak"),
    COUNTDOWN("Nearest Countdown"),
    QUOTE("Motivational Quote"),
    USAGE("Screen Time & Usage"),
    ANALYTICS("Weekly Analytics")
}

typealias WidgetType = WidgetComponent

enum class WidgetLayoutMode(val displayName: String) {
    SINGLE("Single Component"),
    COMBO_HORIZONTAL("Side-by-Side (Split)"),
    COMBO_VERTICAL("Stacked (Top & Bottom)")
}

enum class CountdownWidgetStyle(val displayName: String, val subtitle: String) {
    RETRO_CALENDAR("Retro Calendar", "Desk calendar sheet with month header"),
    FLIPPING_CALENDAR("Flip Calendar", "Split-flap tile showing remaining count"),
    CONCENTRIC_CIRCLES("Concentric Rings", "Dual radial rings with centered timer"),
    PROGRESS_BAR("Progress Bar", "Minimal numerals with clean progress bar")
}

enum class ScheduleWidgetStyle(val displayName: String, val subtitle: String) {
    TIMELINE_AXIS("Time Axis", "Schedule count with hourly block timeline"),
    CLEAN_CHECKLIST("Clean Checklist", "Minimal checklist with progress capsule"),
    AGENDA_SPOTLIGHT("Next Up Card", "Calendar day badge spotlighting next block"),
    RINGS_LIST("Completion Rings", "Circular done ring beside today's tasks")
}

enum class QuoteWidgetStyle(val displayName: String, val subtitle: String) {
    EDITORIAL_CARD("Editorial Minimal", "Left accent rule with crisp quote typography"),
    RETRO_PAPER("Retro Note Card", "Large vector quote mark & calm layout"),
    CENTERED_PILL("Centered Focus", "Centered quote above author pill"),
    SPLIT_INK("Contrast Ink", "Accent poster frame with footer credit")
}

enum class WidgetBackgroundTheme(
    val displayName: String,
    val colorHex: Long,
    val subCardHex: Long,
    val borderHex: Long,
    val accentHex: Long,
    val secondaryAccentHex: Long,
    val textPrimaryHex: Long,
    val textMutedHex: Long,
    val trackHex: Long,
    val defaultAlpha: Float = 0.96f,
    val isLight: Boolean = false
) {
    MATTE_BENTO(
        displayName = "Matte Bento",
        colorHex = 0xFF16171A,
        subCardHex = 0xFF212329,
        borderHex = 0xFF2E3138,
        accentHex = 0xFF22E568,
        secondaryAccentHex = 0xFF2CD5FF,
        textPrimaryHex = 0xFFF8FAFC,
        textMutedHex = 0xFF8F95A0,
        trackHex = 0xFF33363E,
        defaultAlpha = 0.98f
    ),
    AMOLED(
        displayName = "True Black AMOLED",
        colorHex = 0xFF000000,
        subCardHex = 0xFF141518,
        borderHex = 0xFF262830,
        accentHex = 0xFF22E568,
        secondaryAccentHex = 0xFF2CD5FF,
        textPrimaryHex = 0xFFF8FAFC,
        textMutedHex = 0xFF8F95A0,
        trackHex = 0xFF272930,
        defaultAlpha = 1.0f
    ),
    CHARCOAL(
        displayName = "Dark Slate",
        colorHex = 0xFF181B22,
        subCardHex = 0xFF232732,
        borderHex = 0xFF343A47,
        accentHex = 0xFF2CD5FF,
        secondaryAccentHex = 0xFF22E568,
        textPrimaryHex = 0xFFF8FAFC,
        textMutedHex = 0xFF94A3B8,
        trackHex = 0xFF313745,
        defaultAlpha = 0.96f
    ),
    FOREST(
        displayName = "Deep Forest",
        colorHex = 0xFF131A17,
        subCardHex = 0xFF1C2622,
        borderHex = 0xFF2B3A33,
        accentHex = 0xFF7EB09B,
        secondaryAccentHex = 0xFF22E568,
        textPrimaryHex = 0xFFF4F7F5,
        textMutedHex = 0xFF9EACA5,
        trackHex = 0xFF2A3832,
        defaultAlpha = 0.95f
    ),
    NAVY(
        displayName = "Midnight Navy",
        colorHex = 0xFF0D1524,
        subCardHex = 0xFF162238,
        borderHex = 0xFF263754,
        accentHex = 0xFF38BDF8,
        secondaryAccentHex = 0xFF34D399,
        textPrimaryHex = 0xFFF8FAFC,
        textMutedHex = 0xFF94A3B8,
        trackHex = 0xFF22334E,
        defaultAlpha = 0.95f
    ),
    WARM_EARTH(
        displayName = "Warm Espresso",
        colorHex = 0xFF1F1A17,
        subCardHex = 0xFF2C2521,
        borderHex = 0xFF3D342F,
        accentHex = 0xFFE2B774,
        secondaryAccentHex = 0xFFD97757,
        textPrimaryHex = 0xFFFAF6F0,
        textMutedHex = 0xFFB0A396,
        trackHex = 0xFF3B322C,
        defaultAlpha = 0.95f
    ),
    FROSTED_GLASS(
        displayName = "Frosted Glass",
        colorHex = 0xFF1B2421,
        subCardHex = 0xFF273430,
        borderHex = 0xFF4B6059,
        accentHex = 0xFF83C5A8,
        secondaryAccentHex = 0xFF2CD5FF,
        textPrimaryHex = 0xFFF8FAFC,
        textMutedHex = 0xFFB3BEB7,
        trackHex = 0xFF384742,
        defaultAlpha = 0.70f
    ),
    WARM_LIGHT_BENTO(
        displayName = "Soft Paper",
        colorHex = 0xFFF5F3EF,
        subCardHex = 0xFFE8E4DC,
        borderHex = 0xFFD2CBC0,
        accentHex = 0xFF189E4C,
        secondaryAccentHex = 0xFF0284C7,
        textPrimaryHex = 0xFF1B1917,
        textMutedHex = 0xFF6B655D,
        trackHex = 0xFFD8D3CA,
        defaultAlpha = 0.98f,
        isLight = true
    )
}

open class YoucanGlanceWidget(
    private val defaultComp1: WidgetComponent = WidgetComponent.TASKS,
    private val defaultComp2: WidgetComponent = WidgetComponent.STREAK,
    private val defaultLayoutMode: WidgetLayoutMode = WidgetLayoutMode.SINGLE,
    private val isPresetWidget: Boolean = false
) : GlanceAppWidget() {

    companion object {
        private val COMPACT_2X2 = DpSize(120.dp, 110.dp)
        private val TALL_2X3 = DpSize(130.dp, 200.dp)
        private val WIDE_4X1 = DpSize(250.dp, 72.dp)
        private val WIDE_4X2 = DpSize(250.dp, 120.dp)
        private val EXPANDED_4X3 = DpSize(260.dp, 210.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_2X2, TALL_2X3, WIDE_4X1, WIDE_4X2, EXPANDED_4X3)
    )

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        super.onDelete(context, glanceId)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(-1)
        if (appWidgetId > 0) {
            WidgetUpdateHelper.cleanupWidgetPrefs(context, intArrayOf(appWidgetId))
        }
    }

    private data class LoadedWidgetState(
        val layoutMode: WidgetLayoutMode,
        val comp1: WidgetComponent,
        val comp2: WidgetComponent,
        val theme: WidgetBackgroundTheme,
        val transparency: Float,
        val dataBundle: WidgetDataBundle
    )

    private suspend fun loadWidgetState(context: Context, id: GlanceId): LoadedWidgetState = withContext(Dispatchers.IO) {
        val sp = context.getSharedPreferences("youcan_widget_prefs", Context.MODE_PRIVATE)
        val glanceKey = id.toString()
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        val validWidgetId = appWidgetId > 0

        val layoutMode = if (isPresetWidget) {
            defaultLayoutMode
        } else {
            val globalMode = sp.getString("widget_layout_mode", null)
            val modeName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_layout_mode", null) else null)
                ?: sp.getString("widget_${glanceKey}_layout_mode", null)
                ?: globalMode
                ?: defaultLayoutMode.name
            runCatching { WidgetLayoutMode.valueOf(modeName) }.getOrDefault(defaultLayoutMode)
        }

        val comp1 = if (isPresetWidget) {
            defaultComp1
        } else {
            val globalComp1 = sp.getString("widget_comp1", null) ?: sp.getString("widget_type", null)
            val comp1Name = (if (validWidgetId) sp.getString("widget_${appWidgetId}_comp1", null) else null)
                ?: sp.getString("widget_${glanceKey}_comp1", null)
                ?: globalComp1
                ?: defaultComp1.name
            runCatching { WidgetComponent.valueOf(comp1Name) }.getOrDefault(defaultComp1)
        }

        val comp2 = if (isPresetWidget) {
            defaultComp2
        } else {
            val globalComp2 = sp.getString("widget_comp2", null)
            val comp2Name = (if (validWidgetId) sp.getString("widget_${appWidgetId}_comp2", null) else null)
                ?: sp.getString("widget_${glanceKey}_comp2", null)
                ?: globalComp2
                ?: defaultComp2.name
            runCatching { WidgetComponent.valueOf(comp2Name) }.getOrDefault(defaultComp2)
        }

        val themeName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_theme", null) else null)
            ?: sp.getString("widget_${glanceKey}_theme", null)
            ?: sp.getString("widget_theme", null)
            ?: if (sp.getBoolean("widget_amoled", false)) {
                WidgetBackgroundTheme.AMOLED.name
            } else {
                WidgetBackgroundTheme.MATTE_BENTO.name
            }
        val theme = runCatching { WidgetBackgroundTheme.valueOf(themeName) }.getOrDefault(WidgetBackgroundTheme.MATTE_BENTO)

        val countdownStyleName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_countdown_style", null) else null)
            ?: sp.getString("widget_${glanceKey}_countdown_style", null)
            ?: sp.getString("widget_countdown_style", null)
            ?: CountdownWidgetStyle.RETRO_CALENDAR.name
        val countdownStyle = runCatching { CountdownWidgetStyle.valueOf(countdownStyleName) }
            .getOrDefault(CountdownWidgetStyle.RETRO_CALENDAR)

        val scheduleStyleName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_schedule_style", null) else null)
            ?: sp.getString("widget_${glanceKey}_schedule_style", null)
            ?: sp.getString("widget_schedule_style", null)
            ?: ScheduleWidgetStyle.TIMELINE_AXIS.name
        val scheduleStyle = runCatching { ScheduleWidgetStyle.valueOf(scheduleStyleName) }
            .getOrDefault(ScheduleWidgetStyle.TIMELINE_AXIS)

        val quoteStyleName = (if (validWidgetId) sp.getString("widget_${appWidgetId}_quote_style", null) else null)
            ?: sp.getString("widget_${glanceKey}_quote_style", null)
            ?: sp.getString("widget_quote_style", null)
            ?: QuoteWidgetStyle.EDITORIAL_CARD.name
        val quoteStyle = runCatching { QuoteWidgetStyle.valueOf(quoteStyleName) }
            .getOrDefault(QuoteWidgetStyle.EDITORIAL_CARD)

        val transparency = when {
            validWidgetId && sp.contains("widget_${appWidgetId}_transparency") ->
                sp.getFloat("widget_${appWidgetId}_transparency", theme.defaultAlpha)
            sp.contains("widget_${glanceKey}_transparency") ->
                sp.getFloat("widget_${glanceKey}_transparency", theme.defaultAlpha)
            sp.contains("widget_transparency") ->
                sp.getFloat("widget_transparency", theme.defaultAlpha)
            else -> theme.defaultAlpha
        }.coerceIn(0.25f, 1.0f)

        val activeComponents = when (layoutMode) {
            WidgetLayoutMode.SINGLE -> setOf(comp1)
            else -> setOf(comp1, comp2)
        }

        val app = context.applicationContext as? YoucanApplication
        val db = app?.database
        val userPrefs = app?.preferences?.userPreferencesFlow?.firstOrNull() ?: UserPreferences()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowMillis = System.currentTimeMillis()
        val zonedNow = Instant.ofEpochMilli(nowMillis).atZone(zone)

        val needSessions = activeComponents.contains(WidgetComponent.STREAK) ||
            activeComponents.contains(WidgetComponent.ANALYTICS)

        val paletteAccent = Color(theme.accentHex)
        val paletteSecondary = Color(theme.secondaryAccentHex)
        val paletteTextPrimary = Color(theme.textPrimaryHex)
        val paletteTextMuted = Color(theme.textMutedHex)
        val paletteTrack = Color(theme.trackHex)
        val paletteSubCard = Color(theme.subCardHex)

        val quoteSourceMode = WidgetHelpers.resolveQuoteSourceMode(sp)

        // Parallelize independent IO reads to minimize widget update latency
        val (
            upcomingCountdowns,
            allSessions,
            allFreezes,
            todayTasks,
            remindersList,
            quoteCustomAndFavs,
            hasUsagePermission,
            usageList
        ) = coroutineScope {
            val countdownsDef = async {
                if (activeComponents.contains(WidgetComponent.COUNTDOWN)) {
                    runCatching { db?.countdownDao()?.getAllUpcomingCountdownsSync(nowMillis) ?: emptyList() }.getOrDefault(emptyList())
                } else emptyList()
            }
            val sessionsDef = async {
                if (needSessions && db != null) {
                    runCatching { db.sessionDao().getAllSessionsSync() }.getOrDefault(emptyList())
                } else emptyList()
            }
            val freezesDef = async {
                if (activeComponents.contains(WidgetComponent.STREAK) && db != null) {
                    runCatching { db.streakFreezeDao().getAllFreezesSync() }.getOrDefault(emptyList())
                } else emptyList()
            }
            val tasksDef = async {
                if (activeComponents.contains(WidgetComponent.TASKS)) {
                    runCatching {
                        WidgetHelpers.prioritizeTasksForWidget(
                            db?.dailyPlanDao()?.getPlansForDaySync(today.toEpochDay()) ?: emptyList()
                        )
                    }.getOrDefault(emptyList())
                } else emptyList()
            }
            val remindersDef = async {
                if (activeComponents.contains(WidgetComponent.REMINDERS)) {
                    runCatching {
                        WidgetHelpers.prioritizeRemindersForWidget(
                            db?.reminderDao()?.getAllRemindersSync() ?: emptyList()
                        )
                    }.getOrDefault(emptyList())
                } else emptyList()
            }
            val quoteDataDef = async {
                if (activeComponents.contains(WidgetComponent.QUOTE) && db != null) {
                    val mantras = runCatching { db.userMantraDao().getAllMantrasSync().filter { it.isActive } }.getOrDefault(emptyList())
                    val favs = if (quoteSourceMode == QuoteSourceMode.FAVORITES_ONLY) {
                        runCatching { db.favoriteQuoteDao().getAllFavoritesSync() }.getOrDefault(emptyList())
                    } else emptyList()
                    mantras to favs
                } else emptyList<com.drnitz.youcan.data.local.entity.UserMantraEntity>() to emptyList<com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity>()
            }
            val perm = if (activeComponents.contains(WidgetComponent.USAGE)) {
                PermissionHelper.hasUsageStatsPermission(context)
            } else true
            val usageDef = async {
                if (activeComponents.contains(WidgetComponent.USAGE) && db != null && perm) {
                    runCatching {
                        UsageRepository(context, db.distractingAppDao(), SessionRepository(db.sessionDao()))
                            .getUsageForDay(today)
                    }.getOrDefault(emptyList())
                } else emptyList()
            }
            Octuple(
                countdownsDef.await(),
                sessionsDef.await(),
                freezesDef.await(),
                tasksDef.await(),
                remindersDef.await(),
                quoteDataDef.await(),
                perm,
                usageDef.await()
            )
        }

        // Countdown phase & star enrichment
        val countdownIndex = WidgetHelpers.resolveCountdownIndex(sp, appWidgetId, glanceKey, upcomingCountdowns.size)
        val nearestCountdown = upcomingCountdowns.getOrNull(countdownIndex)
        val (nearestPhaseSummary, nearestStarsCount) = if (nearestCountdown != null && db != null) {
            runCatching {
                val phaseEntities = db.countdownDao().getPhasesForCountdownSync(nearestCountdown.id)
                val starEntities = db.countdownDao().getDailyStarsForCountdownSync(nearestCountdown.id)
                val starsCount = starEntities.count { it.earnedStar }
                val activePhase = if (phaseEntities.isNotEmpty()) {
                    val items = phaseEntities.map { p ->
                        com.drnitz.youcan.domain.model.CountdownPhaseItem(
                            id = p.id,
                            countdownId = p.countdownId,
                            orderIndex = p.orderIndex,
                            title = p.title,
                            durationDays = p.durationDays,
                            colorHex = p.colorHex
                        )
                    }
                    com.drnitz.youcan.domain.model.CountdownRoadmapEngine.resolveActivePhase(
                        startEpochMillis = nearestCountdown.startEpochMillis,
                        targetEpochMillis = nearestCountdown.targetEpochMillis,
                        phases = items,
                        today = today,
                        zoneId = zone
                    )
                } else null
                val summary = activePhase?.let { "${it.phase.title} (${it.dayInPhase}/${it.phase.durationDays})" } ?: ""
                summary to starsCount
            }.getOrDefault("" to 0)
        } else "" to 0

        // Streak & Weekly Analytics sharing single sessions query
        val streakData = if (activeComponents.contains(WidgetComponent.STREAK) && db != null) {
            StreakRepository(db.sessionDao(), db.streakFreezeDao()).calculateStreak(
                sessions = allSessions,
                freezes = allFreezes,
                dailyGoalMinutes = userPrefs.dailyStudyGoalMinutes,
                zoneId = zone,
                today = today
            )
        } else StreakData()

        val weeklyDayMinutes = if (activeComponents.contains(WidgetComponent.ANALYTICS)) {
            WidgetHelpers.computeWeeklyDayMinutes(allSessions, today, zone)
        } else List(7) { 0 }

        val startOfWeekMillis = today.minusDays(today.dayOfWeek.value.toLong() - 1)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val weekSessions = if (activeComponents.contains(WidgetComponent.ANALYTICS)) {
            allSessions.filter { it.startTime in startOfWeekMillis..nowMillis }
        } else emptyList()
        val weekTotalMinutes = weekSessions.sumOf { it.durationSeconds } / 60
        val weekCompletedCount = weekSessions.count { it.isCompleted }

        val quote = if (activeComponents.contains(WidgetComponent.QUOTE)) {
            val (activeMantras, favoriteQuotes) = quoteCustomAndFavs
            val pool = WidgetHelpers.buildQuotePool(
                category = userPrefs.quoteCategory,
                activeMantras = activeMantras,
                favoriteQuotes = favoriteQuotes,
                sourceMode = quoteSourceMode
            )
            val quoteIndex = WidgetHelpers.resolveSyncedQuoteIndex(
                sp = sp,
                category = userPrefs.quoteCategory,
                totalQuotes = pool.size,
                today = today
            )
            pool.getOrElse(quoteIndex) { QuoteProvider.getQuoteForDate(today, userPrefs.quoteCategory) }
        } else QuoteProvider.quotes[0]

        val usageTotalMins = usageList.sumOf { it.totalTimeMillis } / 60_000L
        val topDistractingApp = usageList.firstOrNull { it.isDistracting }?.appName ?: ""
        val topApps = usageList.sortedByDescending { it.totalTimeMillis }.take(4)

        // Pre-render crisp Canvas bitmaps strictly for active components
        val streakGaugeBmp = if (activeComponents.contains(WidgetComponent.STREAK)) {
            val goal = streakData.dailyGoalMinutes.coerceAtLeast(1)
            val goalProgress = (streakData.todayMinutes.toFloat() / goal).coerceIn(0f, 1f)
            WidgetGraphicRenderer.renderSemiCircularGauge(
                progress = goalProgress,
                accentColor = paletteAccent,
                trackColor = paletteTrack,
                centerTopText = "${streakData.currentStreak}d",
                centerSubText = "${streakData.todayMinutes}/${goal}M",
                textPrimaryColor = paletteTextPrimary,
                textMutedColor = paletteTextMuted
            )
        } else null

        val countdownVisualBmp = if (activeComponents.contains(WidgetComponent.COUNTDOWN) && nearestCountdown != null) {
            val progress = WidgetHelpers.computeCountdownProgress(nearestCountdown, nowMillis)
            val diffDays = WidgetHelpers.calculateCalendarDaysRemaining(nearestCountdown.targetEpochMillis, today, zone)
            val remHours = ((nearestCountdown.targetEpochMillis - nowMillis).coerceAtLeast(0L) / 3_600_000L).coerceAtLeast(1L)
            val bigValue = when {
                diffDays > 0L -> diffDays.toString()
                else -> "${remHours}h"
            }
            val unitLabel = when {
                diffDays > 1L -> "DAYS"
                diffDays == 1L -> "DAY"
                else -> "HOURS"
            }
            val monthHeader = Instant.ofEpochMilli(nearestCountdown.targetEpochMillis)
                .atZone(zone)
                .format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))
                .uppercase()

            when (countdownStyle) {
                CountdownWidgetStyle.RETRO_CALENDAR -> WidgetGraphicRenderer.renderRetroCalendarCard(
                    headerText = monthHeader,
                    bigValueText = bigValue,
                    unitText = unitLabel,
                    headerColor = paletteAccent,
                    headerTextColor = if (theme.isLight) Color.White else Color.Black,
                    bodyColor = paletteSubCard,
                    borderColor = Color(theme.borderHex),
                    bodyTextColor = paletteTextPrimary,
                    mutedTextColor = paletteTextMuted
                )
                CountdownWidgetStyle.FLIPPING_CALENDAR -> WidgetGraphicRenderer.renderFlipCalendarCard(
                    bigValueText = bigValue,
                    unitText = unitLabel,
                    topHalfColor = paletteSubCard,
                    bottomHalfColor = paletteTrack,
                    hingeColor = Color(theme.colorHex),
                    accentColor = paletteAccent,
                    textColor = paletteTextPrimary,
                    mutedTextColor = paletteTextMuted
                )
                CountdownWidgetStyle.CONCENTRIC_CIRCLES -> WidgetGraphicRenderer.renderConcentricRingsGauge(
                    outerProgress = progress,
                    innerProgress = ((30L - diffDays.coerceIn(0L, 30L)) / 30f).coerceIn(0.12f, 1f),
                    centerTopText = if (diffDays > 0L) "${diffDays}d" else "${remHours}h",
                    centerSubText = "LEFT",
                    outerColor = paletteAccent,
                    innerColor = paletteSecondary,
                    trackColor = paletteTrack,
                    textPrimaryColor = paletteTextPrimary,
                    textMutedColor = paletteTextMuted
                )
                CountdownWidgetStyle.PROGRESS_BAR -> null
            }
        } else null

        val weeklyBarsBmp = if (activeComponents.contains(WidgetComponent.ANALYTICS)) {
            val maxDay = (weeklyDayMinutes.maxOrNull() ?: 60).coerceAtLeast(userPrefs.dailyStudyGoalMinutes.coerceAtLeast(30))
            val ratios = weeklyDayMinutes.map { it.toFloat() / maxDay.toFloat() }
            WidgetGraphicRenderer.renderWeeklyPillBars(
                dayRatios = ratios,
                dayLetters = listOf("M", "T", "W", "T", "F", "S", "S"),
                activeDayIndex = today.dayOfWeek.value - 1,
                accentColor = paletteAccent,
                barTrackColor = paletteTrack,
                activeDayTextColor = if (theme.isLight) Color.White else Color.Black,
                inactiveDayTextColor = paletteTextMuted
            )
        } else null

        val scheduleAxisBmp = if (activeComponents.contains(WidgetComponent.TASKS) && scheduleStyle == ScheduleWidgetStyle.TIMELINE_AXIS) {
            val timedTasks = todayTasks.filter { !it.isCompleted && (it.startMinuteOfDay != null || it.reminderHour != null) }
            val startHour = (timedTasks.firstOrNull()?.let {
                (it.startMinuteOfDay ?: (it.reminderHour!! * 60)) / 60
            } ?: zonedNow.hour).coerceIn(0, 21)
            val blocks = timedTasks.take(5).mapIndexed { idx, task ->
                val sMin = task.startMinuteOfDay ?: ((task.reminderHour ?: startHour) * 60 + (task.reminderMinute ?: 0))
                val durHours = ((task.endMinuteOfDay ?: (sMin + 30)) - sMin).coerceAtLeast(15) / 60f
                val color = when (idx) {
                    0 -> paletteAccent
                    1 -> paletteSecondary
                    else -> Color(0xFFFFD039)
                }
                WidgetGraphicRenderer.TimelineBlock(
                    startHourFloat = sMin / 60f,
                    durationHours = durHours,
                    color = color,
                    isActive = idx == 0
                )
            }
            WidgetGraphicRenderer.renderScheduleAxis(
                startHour = startHour,
                blocks = blocks,
                axisLineColor = paletteTrack,
                labelColor = paletteTextMuted
            )
        } else null

        val tasksRingsBmp = if (activeComponents.contains(WidgetComponent.TASKS) && scheduleStyle == ScheduleWidgetStyle.RINGS_LIST) {
            val done = todayTasks.count { it.isCompleted }
            val total = todayTasks.size.coerceAtLeast(1)
            val ratio = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            WidgetGraphicRenderer.renderConcentricRingsGauge(
                outerProgress = ratio,
                innerProgress = if (done > 0) (ratio * 0.85f).coerceIn(0.15f, 1f) else 0.1f,
                centerTopText = if (todayTasks.isEmpty()) "0" else "$done/$total",
                centerSubText = "DONE",
                outerColor = paletteAccent,
                innerColor = paletteSecondary,
                trackColor = paletteTrack,
                textPrimaryColor = paletteTextPrimary,
                textMutedColor = paletteTextMuted,
                sizePx = 148
            )
        } else null

        val quoteEmblemBmp = if (activeComponents.contains(WidgetComponent.QUOTE) && quoteStyle == QuoteWidgetStyle.RETRO_PAPER) {
            WidgetGraphicRenderer.renderQuoteMarkBitmap(accentColor = paletteAccent, sizePx = 56)
        } else null

        val appClusterBmp = if (activeComponents.contains(WidgetComponent.USAGE) && hasUsagePermission && topApps.isNotEmpty()) {
            WidgetGraphicRenderer.renderAppClusterBitmap(
                context = context,
                apps = topApps.map {
                    WidgetGraphicRenderer.AppClusterEntry(
                        packageName = it.packageName,
                        appName = it.appName,
                        isDistracting = it.isDistracting
                    )
                },
                fallbackBgColor = paletteTrack,
                borderColor = paletteSubCard
            )
        } else null

        val usageSegmentsBmp = if (activeComponents.contains(WidgetComponent.USAGE) && hasUsagePermission && topApps.isNotEmpty()) {
            val prod = usageList.filter { it.isProductive }.sumOf { it.totalTimeMillis }.toFloat()
            val dist = usageList.filter { it.isDistracting }.sumOf { it.totalTimeMillis }.toFloat()
            val neut = (usageList.sumOf { it.totalTimeMillis }.toFloat() - prod - dist).coerceAtLeast(0f)
            WidgetGraphicRenderer.renderStackedSegmentBar(
                segments = listOf(
                    WidgetGraphicRenderer.StackedSegment(prod, paletteAccent),
                    WidgetGraphicRenderer.StackedSegment(neut, paletteSecondary),
                    WidgetGraphicRenderer.StackedSegment(dist, Color(0xFFFF4567))
                ),
                trackColor = paletteTrack
            )
        } else null

        val tasksProgressBmp = if (activeComponents.contains(WidgetComponent.TASKS) && todayTasks.isNotEmpty()) {
            val done = todayTasks.count { it.isCompleted }.toFloat()
            val rem = (todayTasks.size - done).coerceAtLeast(0f)
            WidgetGraphicRenderer.renderStackedSegmentBar(
                segments = listOf(
                    WidgetGraphicRenderer.StackedSegment(done, paletteAccent),
                    WidgetGraphicRenderer.StackedSegment(rem, Color.Transparent)
                ),
                trackColor = paletteTrack,
                heightPx = 22
            )
        } else null

        val countdownProgressBmp = if (activeComponents.contains(WidgetComponent.COUNTDOWN) && nearestCountdown != null) {
            val pct = WidgetHelpers.computeCountdownProgress(nearestCountdown, nowMillis).coerceIn(0f, 1f)
            WidgetGraphicRenderer.renderStackedSegmentBar(
                segments = listOf(
                    WidgetGraphicRenderer.StackedSegment(pct, paletteAccent),
                    WidgetGraphicRenderer.StackedSegment((1f - pct).coerceAtLeast(0f), Color.Transparent)
                ),
                trackColor = paletteTrack,
                heightPx = 18
            )
        } else null

        LoadedWidgetState(
            layoutMode = layoutMode,
            comp1 = comp1,
            comp2 = comp2,
            theme = theme,
            transparency = transparency,
            dataBundle = WidgetDataBundle(
                glanceKey = glanceKey,
                appWidgetId = appWidgetId,
                today = today,
                nowMillis = nowMillis,
                zonedNow = zonedNow,
                zoneId = zone,
                nearestCountdown = nearestCountdown,
                upcomingCountdownsCount = upcomingCountdowns.size,
                nearestCountdownPhaseSummary = nearestPhaseSummary,
                nearestCountdownStars = nearestStarsCount,
                streakData = streakData,
                todayTasks = todayTasks,
                remindersList = remindersList,
                quote = quote,
                weekTotalMinutes = weekTotalMinutes,
                weekCompletedCount = weekCompletedCount,
                weeklyDayMinutes = weeklyDayMinutes,
                hasUsagePermission = hasUsagePermission,
                usageTotalMins = usageTotalMins,
                topDistractingApp = topDistractingApp,
                topApps = topApps,
                syncStatusLabel = WidgetHelpers.formatSyncStatusLabel(sp, zone),
                accentColor = paletteAccent,
                secondaryAccent = paletteSecondary,
                textLight = paletteTextPrimary,
                textMuted = paletteTextMuted,
                subCardColor = paletteSubCard,
                trackColor = paletteTrack,
                isLightTheme = theme.isLight,
                countdownStyle = countdownStyle,
                scheduleStyle = scheduleStyle,
                quoteStyle = quoteStyle,
                streakGaugeBmp = streakGaugeBmp,
                countdownVisualBmp = countdownVisualBmp,
                weeklyBarsBmp = weeklyBarsBmp,
                scheduleAxisBmp = scheduleAxisBmp,
                tasksRingsBmp = tasksRingsBmp,
                quoteEmblemBmp = quoteEmblemBmp,
                appClusterBmp = appClusterBmp,
                usageSegmentsBmp = usageSegmentsBmp,
                tasksProgressBmp = tasksProgressBmp,
                countdownProgressBmp = countdownProgressBmp
            )
        )
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = loadWidgetState(context, id)

        provideContent {
            val prefs = currentState<Preferences>()
            val syncTick = prefs[WidgetUpdateHelper.SYNC_TICK_KEY] ?: 0L
            var currentWidgetState by remember { mutableStateOf(initialState) }
            var lastLoadedTick by remember { mutableLongStateOf(syncTick) }

            // Reload only when an external mutation/action bumps SYNC_TICK_KEY
            LaunchedEffect(syncTick) {
                if (syncTick != lastLoadedTick) {
                    currentWidgetState = loadWidgetState(context, id)
                    lastLoadedTick = syncTick
                }
            }

            val size = LocalSize.current
            val isWide = size.width >= 220.dp
            val isTall = size.height >= 175.dp
            val isShortBanner = size.height < 95.dp

            val theme = currentWidgetState.theme
            val bgColor = Color(theme.colorHex).copy(alpha = currentWidgetState.transparency)
            val borderColor = Color(theme.borderHex).copy(alpha = (currentWidgetState.transparency + 0.1f).coerceAtMost(1f))
            val dataBundle = currentWidgetState.dataBundle
            val layoutMode = currentWidgetState.layoutMode
            val comp1 = currentWidgetState.comp1
            val comp2 = currentWidgetState.comp2

            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .background(borderColor)
                    .padding(1.dp)
            ) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(23.dp)
                        .background(bgColor)
                        .padding(if (isShortBanner) 10.dp else 12.dp)
                ) {
                    when (layoutMode) {
                        WidgetLayoutMode.SINGLE -> {
                            RenderComponent(
                                component = comp1,
                                data = dataBundle,
                                isCompact = false,
                                isWide = isWide,
                                isTall = isTall,
                                isShortBanner = isShortBanner
                            )
                        }
                        WidgetLayoutMode.COMBO_HORIZONTAL -> {
                            Row(
                                modifier = GlanceModifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .fillMaxHeight()
                                        .cornerRadius(16.dp)
                                        .background(dataBundle.subCardColor.copy(alpha = currentWidgetState.transparency))
                                        .padding(10.dp)
                                ) {
                                    RenderComponent(
                                        component = comp1,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = false,
                                        isTall = isTall,
                                        isShortBanner = isShortBanner
                                    )
                                }
                                Spacer(modifier = GlanceModifier.width(8.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .fillMaxHeight()
                                        .cornerRadius(16.dp)
                                        .background(dataBundle.subCardColor.copy(alpha = currentWidgetState.transparency))
                                        .padding(10.dp)
                                ) {
                                    RenderComponent(
                                        component = comp2,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = false,
                                        isTall = isTall,
                                        isShortBanner = isShortBanner
                                    )
                                }
                            }
                        }
                        WidgetLayoutMode.COMBO_VERTICAL -> {
                            Column(
                                modifier = GlanceModifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .fillMaxWidth()
                                        .cornerRadius(16.dp)
                                        .background(dataBundle.subCardColor.copy(alpha = currentWidgetState.transparency))
                                        .padding(10.dp)
                                ) {
                                    RenderComponent(
                                        component = comp1,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = isWide,
                                        isTall = false,
                                        isShortBanner = isShortBanner
                                    )
                                }
                                Spacer(modifier = GlanceModifier.height(8.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .fillMaxWidth()
                                        .cornerRadius(16.dp)
                                        .background(dataBundle.subCardColor.copy(alpha = currentWidgetState.transparency))
                                        .padding(10.dp)
                                ) {
                                    RenderComponent(
                                        component = comp2,
                                        data = dataBundle,
                                        isCompact = true,
                                        isWide = isWide,
                                        isTall = false,
                                        isShortBanner = isShortBanner
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private data class Octuple<A, B, C, D, E, F, G, H>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
        val sixth: F,
        val seventh: G,
        val eighth: H
    )

    private data class WidgetDataBundle(
        val glanceKey: String,
        val appWidgetId: Int,
        val today: LocalDate,
        val nowMillis: Long,
        val zonedNow: ZonedDateTime,
        val zoneId: ZoneId,
        val nearestCountdown: ExamCountdownEntity?,
        val upcomingCountdownsCount: Int,
        val nearestCountdownPhaseSummary: String = "",
        val nearestCountdownStars: Int = 0,
        val streakData: StreakData,
        val todayTasks: List<DailyPlanEntity>,
        val remindersList: List<StudyReminderEntity>,
        val quote: Quote,
        val weekTotalMinutes: Int,
        val weekCompletedCount: Int,
        val weeklyDayMinutes: List<Int>,
        val hasUsagePermission: Boolean,
        val usageTotalMins: Long,
        val topDistractingApp: String,
        val topApps: List<AppUsageInfo>,
        val syncStatusLabel: String = "SYNCED",
        val accentColor: Color,
        val secondaryAccent: Color,
        val textLight: Color,
        val textMuted: Color,
        val subCardColor: Color,
        val trackColor: Color,
        val isLightTheme: Boolean,
        val countdownStyle: CountdownWidgetStyle = CountdownWidgetStyle.RETRO_CALENDAR,
        val scheduleStyle: ScheduleWidgetStyle = ScheduleWidgetStyle.TIMELINE_AXIS,
        val quoteStyle: QuoteWidgetStyle = QuoteWidgetStyle.EDITORIAL_CARD,
        val streakGaugeBmp: Bitmap?,
        val countdownVisualBmp: Bitmap?,
        val weeklyBarsBmp: Bitmap?,
        val scheduleAxisBmp: Bitmap?,
        val tasksRingsBmp: Bitmap?,
        val quoteEmblemBmp: Bitmap?,
        val appClusterBmp: Bitmap?,
        val usageSegmentsBmp: Bitmap?,
        val tasksProgressBmp: Bitmap?,
        val countdownProgressBmp: Bitmap?
    )

    @Composable
    private fun WidgetRefreshButton(
        tintColor: Color,
        subBgColor: Color,
        compact: Boolean = false
    ) {
        val touchSize = if (compact) 34.dp else 40.dp
        val visualSize = if (compact) 24.dp else 28.dp
        val iconSize = if (compact) 12.dp else 14.dp
        Box(
            modifier = GlanceModifier
                .size(touchSize)
                .clickable(actionRunCallback<RefreshAllWidgetsActionCallback>()),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = GlanceModifier
                    .size(visualSize)
                    .cornerRadius(99.dp)
                    .background(subBgColor),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Refresh Widget",
                    modifier = GlanceModifier.size(iconSize),
                    colorFilter = ColorFilter.tint(ColorProvider(tintColor.copy(alpha = 0.85f)))
                )
            }
        }
    }

    @Composable
    private fun BentoHeaderRow(
        kicker: String,
        badgeText: String? = null,
        badgeColor: Color,
        data: WidgetDataBundle,
        isCompact: Boolean,
        actionLabel: String? = null,
        action: androidx.glance.action.Action? = null
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = kicker,
                style = TextStyle(
                    color = ColorProvider(data.textMuted),
                    fontSize = if (isCompact) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            if (badgeText != null) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(data.subCardColor)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = TextStyle(
                            color = ColorProvider(badgeColor),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
            if (actionLabel != null && action != null) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(99.dp)
                        .background(data.subCardColor)
                        .clickable(action)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = TextStyle(
                            color = ColorProvider(data.accentColor),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(2.dp))
            }
            WidgetRefreshButton(
                tintColor = data.textLight,
                subBgColor = data.subCardColor,
                compact = isCompact
            )
        }
    }

    @Composable
    private fun RenderComponent(
        component: WidgetComponent,
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isTall: Boolean,
        isShortBanner: Boolean
    ) {
        when (component) {
            WidgetComponent.TASKS -> TasksWidgetContent(data, isCompact, isWide, isTall, isShortBanner)
            WidgetComponent.REMINDERS -> RemindersWidgetContent(data, isCompact, isWide, isTall, isShortBanner)
            WidgetComponent.COUNTDOWN -> CountdownWidgetContent(data, isCompact, isWide, isShortBanner)
            WidgetComponent.STREAK -> StreakWidgetContent(data, isCompact, isWide, isShortBanner)
            WidgetComponent.QUOTE -> QuoteWidgetContent(data, isCompact, isShortBanner)
            WidgetComponent.USAGE -> UsageWidgetContent(data, isCompact, isWide, isShortBanner)
            WidgetComponent.ANALYTICS -> AnalyticsWidgetContent(data, isCompact, isWide, isShortBanner)
        }
    }

    @Composable
    private fun TasksWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isTall: Boolean,
        isShortBanner: Boolean
    ) {
        val tasks = data.todayTasks
        val completedCount = tasks.count { it.isCompleted }
        val totalCount = tasks.size
        val pendingCount = (totalCount - completedCount).coerceAtLeast(0)
        val progress = if (totalCount > 0) (completedCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f

        if (isShortBanner) {
            val nextPending = tasks.firstOrNull { !it.isCompleted } ?: tasks.firstOrNull()
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://tasks")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "TODAY'S TASKS",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = nextPending?.task ?: "All clear today",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(data.accentColor)
                        .clickable(openAppAction("youcan://tasks/add"))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (totalCount == 0) "+ Add" else "$pendingCount Left",
                        style = TextStyle(
                            color = ColorProvider(if (data.isLightTheme) Color.White else Color.Black),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            return
        }

        val maxItemsToShow = when {
            isCompact -> 2
            isWide && isTall -> 4
            isTall -> 4
            else -> 3
        }
        val visibleTasks = tasks.take(maxItemsToShow)

        if (data.scheduleStyle == ScheduleWidgetStyle.AGENDA_SPOTLIGHT && isWide && !isCompact) {
            val dayLabel = data.today.dayOfWeek.name.take(3)
            val dateNum = data.today.dayOfMonth.toString()
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://tasks")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .cornerRadius(16.dp)
                        .background(data.subCardColor)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dayLabel,
                        style = TextStyle(color = ColorProvider(data.secondaryAccent), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = dateNum,
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (totalCount == 0) "Clear" else "$pendingCount left",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Medium)
                    )
                }
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    BentoHeaderRow(
                        kicker = "SCHEDULE",
                        badgeText = if (totalCount > 0) "$completedCount/$totalCount" else null,
                        badgeColor = data.accentColor,
                        data = data,
                        isCompact = false,
                        actionLabel = "+ Add",
                        action = openAppAction("youcan://tasks/add")
                    )
                    if (tasks.isEmpty()) {
                        Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Text(text = "Open day — add a study plan", style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 11.sp))
                        }
                    } else {
                        Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                            for (task in visibleTasks) {
                                TaskRowItem(task, isCompact = false, data = data)
                            }
                        }
                        BentoProgressBar(
                            preRenderedBmp = data.tasksProgressBmp,
                            fillColor = data.accentColor,
                            trackColor = data.trackColor,
                            heightDp = 6,
                            isFull = pendingCount == 0 && totalCount > 0
                        )
                    }
                }
            }
            return
        }

        if (data.scheduleStyle == ScheduleWidgetStyle.RINGS_LIST && isWide && !isCompact && data.tasksRingsBmp != null) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://tasks")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(data.tasksRingsBmp),
                    contentDescription = "Schedule completion rings",
                    modifier = GlanceModifier.width(92.dp).fillMaxHeight(),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    BentoHeaderRow(
                        kicker = "TODAY'S SCHEDULE",
                        badgeColor = data.accentColor,
                        data = data,
                        isCompact = false,
                        actionLabel = "+ Add",
                        action = openAppAction("youcan://tasks/add")
                    )
                    if (tasks.isEmpty()) {
                        Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Text(text = "No items scheduled", style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 11.sp))
                        }
                    } else {
                        Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                            for (task in visibleTasks) {
                                TaskRowItem(task, isCompact = false, data = data)
                            }
                        }
                    }
                }
            }
            return
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://tasks")),
            horizontalAlignment = Alignment.Start
        ) {
            BentoHeaderRow(
                kicker = "TODAY'S SCHEDULE",
                badgeText = if (totalCount > 0) "$completedCount/$totalCount" else null,
                badgeColor = if (totalCount > 0 && pendingCount == 0) data.accentColor else data.textLight,
                data = data,
                isCompact = isCompact,
                actionLabel = if (isWide && !isCompact) "+ Add" else null,
                action = if (isWide && !isCompact) openAppAction("youcan://tasks/add") else null
            )

            if (data.scheduleStyle == ScheduleWidgetStyle.TIMELINE_AXIS && isWide && !isCompact && data.scheduleAxisBmp != null) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$pendingCount Left",
                        style = TextStyle(
                            color = ColorProvider(data.textLight),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Image(
                        provider = ImageProvider(data.scheduleAxisBmp),
                        contentDescription = "Schedule timeline",
                        modifier = GlanceModifier.defaultWeight().height(34.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            } else if (data.scheduleStyle == ScheduleWidgetStyle.RINGS_LIST && data.tasksRingsBmp != null && isCompact) {
                Image(
                    provider = ImageProvider(data.tasksRingsBmp),
                    contentDescription = "Completion rings",
                    modifier = GlanceModifier.fillMaxWidth().height(52.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(
                    text = if (totalCount == 0) "0" else "$pendingCount Left",
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 18.sp else 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            if (tasks.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(data.subCardColor)
                            .clickable(openAppAction("youcan://tasks/add"))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "+ Add Study Plan",
                            style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            } else {
                Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                    for (task in visibleTasks) {
                        TaskRowItem(task, isCompact = isCompact, data = data)
                    }
                }

                // Thick rounded Bento progress capsule pinned cleanly at bottom
                BentoProgressBar(
                    preRenderedBmp = data.tasksProgressBmp,
                    fillColor = data.accentColor,
                    trackColor = data.trackColor,
                    heightDp = 7,
                    isFull = pendingCount == 0 && totalCount > 0
                )
            }
        }
    }

    @Composable
    private fun TaskRowItem(
        task: DailyPlanEntity,
        isCompact: Boolean,
        data: WidgetDataBundle
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .clickable(
                    actionRunCallback<ToggleTaskActionCallback>(
                        actionParametersOf(TaskIdActionKey to task.id)
                    )
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(14.dp)
                    .cornerRadius(2.dp)
                    .background(if (task.isCompleted) data.trackColor else data.accentColor)
            ) {}
            Spacer(modifier = GlanceModifier.width(7.dp))
            Text(
                text = task.task,
                style = TextStyle(
                    color = ColorProvider(if (task.isCompleted) data.textMuted else data.textLight),
                    fontSize = if (isCompact) 11.sp else 12.sp,
                    fontWeight = if (task.isCompleted) FontWeight.Normal else FontWeight.Medium
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            val timeTag = task.startMinuteOfDay?.let {
                WidgetHelpers.formatTaskReminderTime(it / 60, it % 60)
            } ?: if (task.hasReminder && task.reminderHour != null && task.reminderMinute != null) {
                WidgetHelpers.formatTaskReminderTime(task.reminderHour, task.reminderMinute)
            } else null
            if (timeTag != null && !isCompact) {
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = timeTag,
                    style = TextStyle(color = ColorProvider(data.secondaryAccent), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                )
            }
        }
    }

    @Composable
    private fun RemindersWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isTall: Boolean,
        isShortBanner: Boolean
    ) {
        val reminders = data.remindersList
        val enabledCount = reminders.count { it.isEnabled }
        val nextActive = reminders.firstOrNull { it.isEnabled } ?: reminders.firstOrNull()

        if (isShortBanner) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://reminders")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "UP NEXT REMINDER",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = nextActive?.let {
                            "${WidgetHelpers.formatTaskReminderTime(it.hour, it.minute)} · ${it.title}"
                        } ?: "No reminders set",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                if (nextActive != null) {
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(if (nextActive.isEnabled) data.accentColor else data.subCardColor)
                            .clickable(
                                actionRunCallback<ToggleReminderActionCallback>(
                                    actionParametersOf(ReminderIdActionKey to nextActive.id)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (nextActive.isEnabled) "ON" else "OFF",
                            style = TextStyle(
                                color = ColorProvider(if (nextActive.isEnabled && !data.isLightTheme) Color.Black else data.textLight),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
            return
        }

        val maxItemsToShow = when {
            isCompact -> 2
            isWide && isTall -> 4
            isTall -> 3
            else -> 2
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://reminders")),
            horizontalAlignment = Alignment.Start
        ) {
            BentoHeaderRow(
                kicker = "REMINDERS",
                badgeText = "$enabledCount ON",
                badgeColor = if (enabledCount > 0) data.secondaryAccent else data.textMuted,
                data = data,
                isCompact = isCompact,
                actionLabel = if (isWide && !isCompact) "+ Add" else null,
                action = if (isWide && !isCompact) openAppAction("youcan://reminders/add") else null
            )

            if (reminders.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(data.subCardColor)
                            .clickable(openAppAction("youcan://reminders/add"))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "+ Add Study Reminder",
                            style = TextStyle(color = ColorProvider(data.secondaryAccent), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            } else {
                // Calendar/Event Bento anchor headline
                val heroTime = nextActive?.let { WidgetHelpers.formatTaskReminderTime(it.hour, it.minute) } ?: "--:--"
                Text(
                    text = heroTime,
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 18.sp else 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(4.dp))

                Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                    for (reminder in reminders.take(maxItemsToShow)) {
                        val timeStr = WidgetHelpers.formatTaskReminderTime(reminder.hour, reminder.minute)
                        val daysSummary = WidgetHelpers.formatReminderDaysSummary(reminder.daysOfWeek)

                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .width(4.dp)
                                    .height(20.dp)
                                    .cornerRadius(2.dp)
                                    .background(if (reminder.isEnabled) data.secondaryAccent else data.trackColor)
                            ) {}
                            Spacer(modifier = GlanceModifier.width(7.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = reminder.title,
                                    style = TextStyle(
                                        color = ColorProvider(if (reminder.isEnabled) data.textLight else data.textMuted),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = "$timeStr · $daysSummary",
                                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp),
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Box(
                                modifier = GlanceModifier
                                    .cornerRadius(10.dp)
                                    .background(if (reminder.isEnabled) data.accentColor else data.subCardColor)
                                    .clickable(
                                        actionRunCallback<ToggleReminderActionCallback>(
                                            actionParametersOf(ReminderIdActionKey to reminder.id)
                                        )
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (reminder.isEnabled) "ON" else "OFF",
                                    style = TextStyle(
                                        color = ColorProvider(if (reminder.isEnabled && !data.isLightTheme) Color.Black else data.textLight),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun CountdownWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isShortBanner: Boolean
    ) {
        val countdown = data.nearestCountdown
        if (countdown == null) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                horizontalAlignment = Alignment.Start
            ) {
                BentoHeaderRow(
                    kicker = "COUNTDOWN",
                    data = data,
                    isCompact = isCompact,
                    actionLabel = "+ Add",
                    action = openAppAction("youcan://countdowns/add"),
                    badgeColor = data.textMuted
                )
                Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = "Pick a goal to count down to",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 12.sp)
                    )
                }
            }
            return
        }

        val diffDays = WidgetHelpers.calculateCalendarDaysRemaining(
            countdown.targetEpochMillis,
            data.today,
            data.zoneId
        )
        val badgeText = WidgetHelpers.formatCountdownBadge(
            targetEpochMillis = countdown.targetEpochMillis,
            today = data.today,
            zoneId = data.zoneId,
            nowMillis = data.nowMillis
        )
        val baseSubtitle = WidgetHelpers.formatCountdownSubtitle(
            countdown = countdown,
            nowMillis = data.nowMillis,
            today = data.today,
            zoneId = data.zoneId
        )
        val kickerText = when (diffDays) {
            0L -> "IT'S TODAY"
            1L -> "TOMORROW"
            else -> "COUNTDOWN"
        }
        val subtitleText = if (data.nearestCountdownPhaseSummary.isNotBlank()) {
            "${data.nearestCountdownPhaseSummary} · $baseSubtitle"
        } else if (diffDays == 0L) {
            "Stay steady · Today"
        } else {
            "Day by day · $baseSubtitle"
        }
        val progress = WidgetHelpers.computeCountdownProgress(countdown, data.nowMillis)
        val accentTone = data.accentColor
        val cycleParams = actionParametersOf(
            GlanceKeyActionKey to data.glanceKey,
            AppWidgetIdActionKey to data.appWidgetId
        )

        if (isShortBanner) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(data.subCardColor)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = TextStyle(color = ColorProvider(accentTone), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = countdown.title,
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = subtitleText,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 10.sp),
                        maxLines = 1
                    )
                }
            }
            return
        }

        if (isWide && !isCompact && data.countdownVisualBmp != null && data.countdownStyle != CountdownWidgetStyle.PROGRESS_BAR) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(data.countdownVisualBmp),
                    contentDescription = countdown.title,
                    modifier = GlanceModifier.width(96.dp).fillMaxHeight(),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = GlanceModifier.width(12.dp))
                Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    BentoHeaderRow(
                        kicker = kickerText,
                        badgeColor = accentTone,
                        data = data,
                        isCompact = false,
                        actionLabel = if (data.upcomingCountdownsCount > 1) "Next ›" else "+ Add",
                        action = if (data.upcomingCountdownsCount > 1) {
                            actionRunCallback<CycleCountdownActionCallback>(cycleParams)
                        } else {
                            openAppAction("youcan://countdowns/add")
                        }
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = countdown.title,
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 10.sp),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Text(
                        text = badgeText,
                        style = TextStyle(
                            color = ColorProvider(accentTone),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        } else if (data.countdownVisualBmp != null && data.countdownStyle != CountdownWidgetStyle.PROGRESS_BAR) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BentoHeaderRow(
                    kicker = kickerText,
                    badgeColor = accentTone,
                    data = data,
                    isCompact = isCompact,
                    actionLabel = if (data.upcomingCountdownsCount > 1) "›" else null,
                    action = if (data.upcomingCountdownsCount > 1) {
                        actionRunCallback<CycleCountdownActionCallback>(cycleParams)
                    } else null
                )
                Image(
                    provider = ImageProvider(data.countdownVisualBmp),
                    contentDescription = countdown.title,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    contentScale = ContentScale.Fit
                )
                Text(
                    text = countdown.title,
                    style = TextStyle(color = ColorProvider(data.textLight), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        } else {
            // Clean Progress Bar countdown theme
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://countdowns")),
                horizontalAlignment = Alignment.Start
            ) {
                BentoHeaderRow(
                    kicker = kickerText,
                    badgeColor = accentTone,
                    data = data,
                    isCompact = isCompact,
                    actionLabel = if (data.upcomingCountdownsCount > 1) "›" else null,
                    action = if (data.upcomingCountdownsCount > 1) {
                        actionRunCallback<CycleCountdownActionCallback>(cycleParams)
                    } else null
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = badgeText,
                    style = TextStyle(
                        color = ColorProvider(accentTone),
                        fontSize = if (isCompact) 20.sp else 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = countdown.title,
                    style = TextStyle(color = ColorProvider(data.textLight), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Text(
                    text = subtitleText,
                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 10.sp),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                BentoProgressBar(
                    preRenderedBmp = data.countdownProgressBmp,
                    fillColor = accentTone,
                    trackColor = data.trackColor,
                    heightDp = 7,
                    isFull = progress >= 0.99f
                )
            }
        }
    }

    @Composable
    private fun StreakWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isShortBanner: Boolean
    ) {
        val streakData = data.streakData
        val goal = streakData.dailyGoalMinutes.coerceAtLeast(1)
        val goalProgress = (streakData.todayMinutes.toFloat() / goal).coerceIn(0f, 1f)
        val progressPercent = (goalProgress * 100).toInt()
        val footerText = when {
            streakData.isGoalMetToday -> "DAILY GOAL MET"
            streakData.totalFrozenDays > 0 -> "${streakData.totalFrozenDays} FREEZES LEFT"
            else -> "BEST: ${streakData.longestStreak} DAYS"
        }

        if (isShortBanner) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://streaks")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "${streakData.currentStreak}d Streak · ${streakData.todayMinutes}/${goal}m",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = footerText,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(data.accentColor)
                        .clickable(
                            actionRunCallback<QuickLogStreakActionCallback>(
                                actionParametersOf(MinutesActionKey to 30)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "+30m",
                        style = TextStyle(
                            color = ColorProvider(if (data.isLightTheme) Color.White else Color.Black),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            return
        }

        if (isWide && !isCompact && data.streakGaugeBmp != null) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://streaks")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(data.streakGaugeBmp),
                    contentDescription = "Daily goal progress arc",
                    modifier = GlanceModifier.width(126.dp).fillMaxHeight(),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    BentoHeaderRow(
                        kicker = "FOCUS STREAK",
                        badgeText = "$progressPercent%",
                        badgeColor = data.accentColor,
                        data = data,
                        isCompact = false
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "${streakData.todayMinutes} / ${goal}m",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = footerText,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuickLogChip("+15m", 15, filled = false, data = data)
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        QuickLogChip("+30m", 30, filled = true, data = data)
                    }
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://streaks")),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BentoHeaderRow(
                    kicker = "STREAK",
                    badgeColor = data.accentColor,
                    data = data,
                    isCompact = isCompact
                )
                if (data.streakGaugeBmp != null) {
                    Image(
                        provider = ImageProvider(data.streakGaugeBmp),
                        contentDescription = "Streak arc gauge",
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        text = "${streakData.currentStreak}d",
                        style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = footerText,
                    style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun QuickLogChip(
        label: String,
        minutes: Int,
        filled: Boolean,
        data: WidgetDataBundle
    ) {
        Box(
            modifier = GlanceModifier
                .cornerRadius(10.dp)
                .background(if (filled) data.accentColor else data.subCardColor)
                .clickable(
                    actionRunCallback<QuickLogStreakActionCallback>(
                        actionParametersOf(MinutesActionKey to minutes)
                    )
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = ColorProvider(
                        when {
                            filled && !data.isLightTheme -> Color.Black
                            filled -> Color.White
                            else -> data.accentColor
                        }
                    ),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }

    @Composable
    private fun QuoteWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isShortBanner: Boolean
    ) {
        val cycleParams = actionParametersOf(
            GlanceKeyActionKey to data.glanceKey,
            AppWidgetIdActionKey to data.appWidgetId
        )

        if (isShortBanner) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://home")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "“${data.quote.text}”",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 12.sp),
                        maxLines = 2
                    )
                    Text(
                        text = data.quote.author,
                        style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(data.subCardColor)
                        .clickable(actionRunCallback<CycleQuoteActionCallback>(cycleParams))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "›",
                        style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
            return
        }

        // Pure quote + author only (never renders "Quotes" or "Daily Wisdom")
        when (data.quoteStyle) {
            QuoteWidgetStyle.RETRO_PAPER -> {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(16.dp)
                        .background(data.subCardColor)
                        .clickable(openAppAction("youcan://home"))
                        .padding(if (isCompact) 10.dp else 12.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (data.quoteEmblemBmp != null) {
                            Image(
                                provider = ImageProvider(data.quoteEmblemBmp),
                                contentDescription = null,
                                modifier = GlanceModifier.size(if (isCompact) 18.dp else 22.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(99.dp)
                                .background(data.trackColor)
                                .clickable(actionRunCallback<CycleQuoteActionCallback>(cycleParams))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(text = "›", style = TextStyle(color = ColorProvider(data.textLight), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = data.quote.text,
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = if (isCompact) 11.sp else 13.sp),
                        maxLines = if (isCompact) 4 else 5
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Box(modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(data.trackColor)) {}
                    Spacer(modifier = GlanceModifier.height(5.dp))
                    Text(
                        text = data.quote.author,
                        style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }

            QuoteWidgetStyle.CENTERED_PILL -> {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(openAppAction("youcan://home"))
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = GlanceModifier
                            .width(28.dp)
                            .height(3.dp)
                            .cornerRadius(2.dp)
                            .background(data.accentColor)
                    ) {}
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "“${data.quote.text}”",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = if (isCompact) 11.sp else 13.sp),
                        maxLines = if (isCompact) 4 else 5
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(99.dp)
                            .background(data.subCardColor)
                            .clickable(actionRunCallback<CycleQuoteActionCallback>(cycleParams))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = data.quote.author,
                            style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            }

            QuoteWidgetStyle.SPLIT_INK -> {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(16.dp)
                        .background(data.accentColor.copy(alpha = 0.14f))
                        .clickable(openAppAction("youcan://home"))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Text(
                        text = "“${data.quote.text}”",
                        style = TextStyle(
                            color = ColorProvider(data.textLight),
                            fontSize = if (isCompact) 11.sp else 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = if (isCompact) 4 else 5
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .cornerRadius(10.dp)
                            .background(data.subCardColor)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = data.quote.author,
                            style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Text(
                            text = "›",
                            style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.clickable(actionRunCallback<CycleQuoteActionCallback>(cycleParams))
                        )
                    }
                }
            }

            QuoteWidgetStyle.EDITORIAL_CARD -> {
                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(16.dp)
                        .background(data.subCardColor)
                        .clickable(openAppAction("youcan://home"))
                        .padding(if (isCompact) 9.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .cornerRadius(2.dp)
                            .background(data.accentColor)
                    ) {}
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Text(
                            text = "“${data.quote.text}”",
                            style = TextStyle(color = ColorProvider(data.textLight), fontSize = if (isCompact) 11.sp else 13.sp),
                            maxLines = if (isCompact) 4 else 5
                        )
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = data.quote.author,
                                style = TextStyle(color = ColorProvider(data.accentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Text(
                                text = "›",
                                style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                modifier = GlanceModifier
                                    .clickable(actionRunCallback<CycleQuoteActionCallback>(cycleParams))
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun UsageWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isShortBanner: Boolean
    ) {
        val hours = data.usageTotalMins / 60
        val mins = data.usageTotalMins % 60
        val screenTimeStr = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"

        if (isShortBanner) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://usage")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "TOTAL SCREEN TIME",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (data.hasUsagePermission) screenTimeStr else "Access needed",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    )
                }
                if (data.appClusterBmp != null) {
                    Image(
                        provider = ImageProvider(data.appClusterBmp),
                        contentDescription = "Top used apps",
                        modifier = GlanceModifier.width(120.dp).height(46.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            return
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://usage")),
            horizontalAlignment = Alignment.Start
        ) {
            BentoHeaderRow(
                kicker = "TOTAL TIME",
                badgeText = if (data.topDistractingApp.isNotBlank()) "ALERT" else null,
                badgeColor = Color(0xFFFFD039),
                data = data,
                isCompact = isCompact
            )

            if (!data.hasUsagePermission) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Text(
                            text = "Access Off",
                            style = TextStyle(color = ColorProvider(Color(0xFFFFD039)), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = "Tap to enable screen time insights",
                            style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 10.sp)
                        )
                    }
                }
            } else {
                Text(
                    text = screenTimeStr,
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 20.sp else 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                if (data.appClusterBmp != null) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Image(
                        provider = ImageProvider(data.appClusterBmp),
                        contentDescription = "Most used apps today",
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                }

                if (data.usageSegmentsBmp != null && isWide) {
                    Image(
                        provider = ImageProvider(data.usageSegmentsBmp),
                        contentDescription = "App balance breakdown",
                        modifier = GlanceModifier.fillMaxWidth().height(10.dp),
                        contentScale = ContentScale.FillBounds
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                }

                Text(
                    text = if (data.topDistractingApp.isNotBlank()) {
                        "Top distracting: ${data.topDistractingApp}"
                    } else {
                        "Balanced phone usage"
                    },
                    style = TextStyle(
                        color = ColorProvider(if (data.topDistractingApp.isNotBlank()) Color(0xFFFFD039) else data.accentColor),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun AnalyticsWidgetContent(
        data: WidgetDataBundle,
        isCompact: Boolean,
        isWide: Boolean,
        isShortBanner: Boolean
    ) {
        val hours = data.weekTotalMinutes / 60
        val mins = data.weekTotalMinutes % 60
        val totalText = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"

        if (isShortBanner) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(openAppAction("youcan://analytics")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "THIS WEEK FOCUS",
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "$totalText · ${data.weekCompletedCount} sessions",
                        style = TextStyle(color = ColorProvider(data.textLight), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    )
                }
                if (data.weeklyBarsBmp != null) {
                    Image(
                        provider = ImageProvider(data.weeklyBarsBmp),
                        contentDescription = "Weekly focus bars",
                        modifier = GlanceModifier.width(110.dp).height(46.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            return
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(openAppAction("youcan://analytics")),
            horizontalAlignment = Alignment.Start
        ) {
            BentoHeaderRow(
                kicker = "THIS WEEK FOCUS",
                badgeText = "${data.weekCompletedCount} sessions",
                badgeColor = data.accentColor,
                data = data,
                isCompact = isCompact
            )

            if (data.weeklyBarsBmp != null) {
                Image(
                    provider = ImageProvider(data.weeklyBarsBmp),
                    contentDescription = "Monday to Sunday focus chart",
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Spacer(modifier = GlanceModifier.defaultWeight())
            }

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = totalText,
                    style = TextStyle(
                        color = ColorProvider(data.textLight),
                        fontSize = if (isCompact) 16.sp else 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (!isCompact && isWide) {
                    Text(
                        text = data.syncStatusLabel,
                        style = TextStyle(color = ColorProvider(data.textMuted), fontSize = 9.sp)
                    )
                }
            }
        }
    }

    @Composable
    private fun BentoProgressBar(
        preRenderedBmp: Bitmap?,
        fillColor: Color,
        trackColor: Color,
        heightDp: Int = 7,
        isFull: Boolean = false
    ) {
        val radius = (heightDp / 2 + 1).dp
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .cornerRadius(radius)
                .background(if (isFull) fillColor else trackColor)
        ) {
            if (!isFull && preRenderedBmp != null) {
                Image(
                    provider = ImageProvider(preRenderedBmp),
                    contentDescription = "Progress",
                    modifier = GlanceModifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
            }
        }
    }

    private fun openAppAction(uriString: String): androidx.glance.action.Action {
        return actionRunCallback<OpenDeepLinkActionCallback>(
            actionParametersOf(UriActionKey to uriString)
        )
    }
}

class TasksGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.TASKS,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class RemindersGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.REMINDERS,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class CountdownGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.COUNTDOWN,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class StreakGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.STREAK,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class DashboardGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.TASKS,
    defaultComp2 = WidgetComponent.STREAK,
    defaultLayoutMode = WidgetLayoutMode.COMBO_HORIZONTAL,
    isPresetWidget = false
)

class AnalyticsGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.ANALYTICS,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class QuoteGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.QUOTE,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class UsageGlanceWidget : YoucanGlanceWidget(
    defaultComp1 = WidgetComponent.USAGE,
    defaultLayoutMode = WidgetLayoutMode.SINGLE,
    isPresetWidget = true
)

class TasksWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TasksGlanceWidget()
}

class RemindersWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RemindersGlanceWidget()
}

class CountdownWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()
}

class StreakWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakGlanceWidget()
}

class DashboardWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DashboardGlanceWidget()
}

class AnalyticsWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AnalyticsGlanceWidget()
}

class QuoteWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuoteGlanceWidget()
}

class UsageWidgetReceiver : BaseYoucanWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UsageGlanceWidget()
}
