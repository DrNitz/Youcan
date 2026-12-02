package com.drnitz.youcan.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Security
import androidx.compose.ui.graphics.vector.ImageVector
import com.drnitz.youcan.AppDestination
import com.drnitz.youcan.domain.model.AppFeatureModule
import com.drnitz.youcan.domain.model.ResolvedWorkspace

fun AppFeatureModule.toDestination(): AppDestination = when (this) {
    AppFeatureModule.HOME -> AppDestination.HOME
    AppFeatureModule.TIMER -> AppDestination.TIMER
    AppFeatureModule.TASKS -> AppDestination.TASKS
    AppFeatureModule.REMINDERS -> AppDestination.TASKS
    AppFeatureModule.COUNTDOWNS -> AppDestination.COUNTDOWNS
    AppFeatureModule.BLOCKER -> AppDestination.BLOCKER
    AppFeatureModule.USAGE -> AppDestination.USAGE
    AppFeatureModule.ANALYTICS -> AppDestination.ANALYTICS
    AppFeatureModule.STREAKS -> AppDestination.STREAKS
    AppFeatureModule.MASCOTS -> AppDestination.MASCOTS
    AppFeatureModule.WIDGET_STUDIO -> AppDestination.WIDGET_STUDIO
}

fun AppFeatureModule.navIcon(): ImageVector = when (this) {
    AppFeatureModule.HOME -> AppIcons.House
    AppFeatureModule.TIMER -> AppIcons.Timer
    AppFeatureModule.TASKS -> AppIcons.CircleCheckBig
    AppFeatureModule.REMINDERS -> AppIcons.Bell
    AppFeatureModule.COUNTDOWNS -> AppIcons.CalendarDays
    AppFeatureModule.BLOCKER -> Icons.Rounded.Security
    AppFeatureModule.USAGE -> AppIcons.Smartphone
    AppFeatureModule.ANALYTICS -> AppIcons.ChartColumn
    AppFeatureModule.STREAKS -> AppIcons.Flame
    AppFeatureModule.MASCOTS -> Icons.Rounded.Face
    AppFeatureModule.WIDGET_STUDIO -> AppIcons.LayoutGrid
}

fun AppFeatureModule.targetTasksTabOrNull(): Int? = when (this) {
    AppFeatureModule.TASKS -> 0
    AppFeatureModule.REMINDERS -> 1
    else -> null
}

fun ResolvedWorkspace.effectiveStartDestination(): AppDestination =
    startModule?.toDestination() ?: AppDestination.SETTINGS

fun ResolvedWorkspace.sideBarDestinations(): List<AppDestination> {
    val result = LinkedHashSet<AppDestination>()
    enabledModules.forEach { result.add(it.toDestination()) }
    result.add(AppDestination.SETTINGS)
    return result.toList()
}

fun ResolvedWorkspace.isDestinationAllowed(destination: AppDestination): Boolean {
    if (destination == AppDestination.SETTINGS ||
        destination == AppDestination.CUSTOMIZE_WORKSPACE ||
        destination == AppDestination.MORE
    ) {
        return true
    }
    return enabledModules.any { it.toDestination() == destination }
}
