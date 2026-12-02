package com.drnitz.youcan.domain.model

/**
 * Toggleable & reorderable top-level user feature modules.
 * Note: Settings is intentionally omitted because it must always stay accessible.
 */
enum class AppFeatureModule(
    val id: String,
    val title: String,
    val subtitle: String,
    val supportsQuickBadge: Boolean = false
) {
    HOME("home", "Home Overview", "Daily hub, quotes, calendar & quick deck"),
    TIMER("timer", "Focus Timer", "Pomodoro countdown, ambient canvas & alerts"),
    TASKS("tasks", "Schedule", "Time-blocked daily tasks & subtasks", supportsQuickBadge = true),
    REMINDERS("reminders", "Reminders", "Recurring alarms and one-off study reminders"),
    COUNTDOWNS("countdowns", "Countdowns", "Exams, deadlines & milestone timers"),
    BLOCKER("blocker", "Focus Shield", "App blocker, social break passes & shield"),
    USAGE("usage", "App Usage", "Screen time breakdown & distraction tags"),
    ANALYTICS("analytics", "Analytics", "Focus trends, peak hours & break history"),
    STREAKS("streaks", "Streaks", "Study consistency streaks & manual logs"),
    MASCOTS("mascots", "Mascots", "Animated study companions & custom mascots"),
    WIDGET_STUDIO("widget_studio", "Widget Studio", "Home screen clock, task & quote widgets");

    companion object {
        val defaultOrder: List<AppFeatureModule> = entries.toList()

        fun fromId(id: String): AppFeatureModule? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }

        fun normalizeOrder(rawIds: List<String>): List<AppFeatureModule> {
            val seen = LinkedHashSet<AppFeatureModule>()
            rawIds.forEach { id ->
                fromId(id)?.let { seen.add(it) }
            }
            entries.forEach { seen.add(it) }
            return seen.toList()
        }

        fun normalizeEnabled(rawIds: Set<String>?): Set<AppFeatureModule> {
            if (rawIds == null) return entries.toSet()
            return rawIds.mapNotNull(::fromId).toSet()
        }
    }
}

/**
 * One-tap workspace modes for fast decluttering.
 */
enum class WorkspacePreset(
    val id: String,
    val title: String,
    val subtitle: String
) {
    FULL("full", "All Features", "Full productivity workspace starting at Home"),
    PURE_FOCUS("pure_focus", "Focus Only", "Deep work timer and optional Focus Shield"),
    TASKS_REMINDERS("tasks_reminders", "Schedule & Reminders", "Daily planning timeline with reminders"),
    REMINDERS_ONLY("reminders_only", "Reminders Only", "Direct launch into alarms and study reminders"),
    SHIELD_ONLY("shield_only", "Shield Only", "Distraction app blocker and usage insights"),
    COUNTDOWNS_ONLY("countdowns_only", "Countdowns Only", "Exam countdowns and milestone tracking"),
    CUSTOM("custom", "Custom", "Your dragged priority order and feature toggles");

    fun enabledModules(): Set<AppFeatureModule> = when (this) {
        FULL -> AppFeatureModule.entries.toSet()
        PURE_FOCUS -> setOf(AppFeatureModule.TIMER, AppFeatureModule.BLOCKER)
        TASKS_REMINDERS -> setOf(AppFeatureModule.TASKS, AppFeatureModule.REMINDERS)
        REMINDERS_ONLY -> setOf(AppFeatureModule.REMINDERS)
        SHIELD_ONLY -> setOf(AppFeatureModule.BLOCKER, AppFeatureModule.USAGE)
        COUNTDOWNS_ONLY -> setOf(AppFeatureModule.COUNTDOWNS)
        CUSTOM -> AppFeatureModule.entries.toSet()
    }

    fun preferredOrder(): List<AppFeatureModule> {
        val priority = when (this) {
            FULL -> listOf(
                AppFeatureModule.HOME,
                AppFeatureModule.TIMER,
                AppFeatureModule.TASKS,
                AppFeatureModule.REMINDERS,
                AppFeatureModule.COUNTDOWNS,
                AppFeatureModule.BLOCKER,
                AppFeatureModule.USAGE,
                AppFeatureModule.ANALYTICS,
                AppFeatureModule.STREAKS,
                AppFeatureModule.MASCOTS,
                AppFeatureModule.WIDGET_STUDIO
            )
            PURE_FOCUS -> listOf(AppFeatureModule.TIMER, AppFeatureModule.BLOCKER)
            TASKS_REMINDERS -> listOf(AppFeatureModule.TASKS, AppFeatureModule.REMINDERS)
            REMINDERS_ONLY -> listOf(AppFeatureModule.REMINDERS)
            SHIELD_ONLY -> listOf(AppFeatureModule.BLOCKER, AppFeatureModule.USAGE)
            COUNTDOWNS_ONLY -> listOf(AppFeatureModule.COUNTDOWNS)
            CUSTOM -> AppFeatureModule.defaultOrder
        }
        return AppFeatureModule.normalizeOrder(priority.map { it.id })
    }

    companion object {
        val selectablePresets: List<WorkspacePreset> = listOf(
            FULL,
            PURE_FOCUS,
            TASKS_REMINDERS,
            REMINDERS_ONLY,
            SHIELD_ONLY,
            COUNTDOWNS_ONLY
        )

        fun fromId(id: String?): WorkspacePreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FULL
    }
}

/**
 * Resolved workspace topology derived from preferences.
 * Because user choice #1 binds the #1 dragged enabled feature as Entry Screen,
 * `startModule` is always `enabledModules.firstOrNull()`.
 */
data class ResolvedWorkspace(
    val preset: WorkspacePreset,
    val orderedAllModules: List<AppFeatureModule>,
    val enabledSet: Set<AppFeatureModule>,
    val enabledModules: List<AppFeatureModule>
) {
    val startModule: AppFeatureModule?
        get() = enabledModules.firstOrNull()

    val isTasksEnabled: Boolean
        get() = AppFeatureModule.TASKS in enabledSet

    val isRemindersEnabled: Boolean
        get() = AppFeatureModule.REMINDERS in enabledSet

    val startTasksTab: Int
        get() = if (startModule == AppFeatureModule.REMINDERS || (!isTasksEnabled && isRemindersEnabled)) 1 else 0

    fun isEnabled(module: AppFeatureModule): Boolean = module in enabledSet
}

fun resolveWorkspaceState(
    presetId: String,
    enabledIds: Set<String>?,
    orderIds: List<String>
): ResolvedWorkspace {
    val preset = WorkspacePreset.fromId(presetId)
    val orderedAll = AppFeatureModule.normalizeOrder(orderIds)
    val enabledSet = AppFeatureModule.normalizeEnabled(enabledIds)
    val enabledInOrder = orderedAll.filter { it in enabledSet }
    return ResolvedWorkspace(
        preset = preset,
        orderedAllModules = orderedAll,
        enabledSet = enabledSet,
        enabledModules = enabledInOrder
    )
}
