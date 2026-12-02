package com.drnitz.youcan.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.AppDestination
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.core.designsystem.PillShape
import com.drnitz.youcan.core.designsystem.components.ThemeSwitch
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.domain.model.AppFeatureModule
import com.drnitz.youcan.domain.model.ResolvedWorkspace
import com.drnitz.youcan.domain.model.WorkspacePreset
import com.drnitz.youcan.domain.model.resolveWorkspaceState

data class HubNavigationItem(
    val destination: AppDestination,
    val title: String,
    val icon: ImageVector,
    val badge: String? = null,
    val isRunning: Boolean = false,
    val tasksTab: Int? = null
)

/**
 * Navigation hub modal sheet for switching destinations and viewing active timer telemetry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionHubSheet(
    onDismiss: () -> Unit,
    currentDestination: AppDestination,
    onNavigate: (AppDestination) -> Unit,
    onNavigateWithTasksTab: ((AppDestination, Int?) -> Unit)? = null,
    onOpenCustomize: (() -> Unit)? = null,
    workspace: ResolvedWorkspace = remember { resolveWorkspaceState(WorkspacePreset.FULL.id, null, emptyList()) },
    onNewTask: () -> Unit = {},
    onNewCountdown: () -> Unit = {},
    onNewReminder: () -> Unit = {},
    onInstantFocus: () -> Unit = {},
    isFocusTimerRunning: Boolean = false,
    focusSecondsRemaining: Int = 0,
    pendingTasksCount: Int = 0,
    currentStreak: Int = 0,
    isDarkMode: Boolean = false,
    onSetDarkMode: ((Boolean) -> Unit)? = null,
    onOpenVoice: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = rememberHapticFeedback()

    val orderedItems = remember(workspace, isFocusTimerRunning, focusSecondsRemaining, pendingTasksCount, currentStreak) {
        val list = workspace.enabledModules.mapIndexed { index, module ->
            val title = when (module) {
                AppFeatureModule.TIMER -> if (isFocusTimerRunning) "${focusSecondsRemaining / 60}m Left" else "Focus"
                AppFeatureModule.HOME -> "Home"
                AppFeatureModule.MASCOTS -> "Mascots"
                AppFeatureModule.WIDGET_STUDIO -> "Widgets"
                AppFeatureModule.BLOCKER -> "Shield"
                AppFeatureModule.USAGE -> "Usage"
                else -> module.title
            }
            val telemetryBadge = when (module) {
                AppFeatureModule.TASKS -> if (pendingTasksCount > 0) "$pendingTasksCount" else null
                AppFeatureModule.STREAKS -> if (currentStreak > 0) "${currentStreak}d" else null
                else -> null
            }
            HubNavigationItem(
                destination = module.toDestination(),
                title = title,
                icon = module.navIcon(),
                badge = telemetryBadge ?: if (index == 0) "Start" else null,
                isRunning = module == AppFeatureModule.TIMER && isFocusTimerRunning,
                tasksTab = module.targetTasksTabOrNull()
            )
        }
        list + HubNavigationItem(
            destination = AppDestination.SETTINGS,
            title = "Settings",
            icon = AppIcons.Settings
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (isFocusTimerRunning) "Timer running · ${focusSecondsRemaining / 60}m left" else "Quick Switch",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isFocusTimerRunning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (onOpenCustomize != null) "Tap a screen or customize order" else "Jump to any screen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onOpenCustomize != null) {
                        MinTouchTargetBox(
                            onClick = {
                                haptic.lightClick()
                                onDismiss()
                                onOpenCustomize()
                            },
                            clipShape = PillShape
                        ) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Customize Start Screen & Features",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (onOpenVoice != null) {
                        MinTouchTargetBox(
                            onClick = {
                                haptic.lightClick()
                                onDismiss()
                                onOpenVoice()
                            },
                            clipShape = CircleShape
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Voice Assistant",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (onSetDarkMode != null) {
                        ThemeSwitch(
                            theme = if (isDarkMode) "dark" else "light",
                            onThemeChange = { mode: String -> onSetDarkMode(mode == "dark") },
                            defaultEffect = "rain",
                            width = 72.dp,
                            height = 44.dp
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.lightClick()
                            onDismiss()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Hub",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = remember(orderedItems) { orderedItems.chunked(3) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            HubDestinationTile(
                                item = item,
                                isSelected = currentDestination == item.destination,
                                onClick = {
                                    haptic.lightClick()
                                    onDismiss()
                                    if (onNavigateWithTasksTab != null) {
                                        onNavigateWithTasksTab(item.destination, item.tasksTab)
                                    } else {
                                        onNavigate(item.destination)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Spacious destination tile with tactile borders and active badges.
 */
@Composable
private fun HubDestinationTile(
    item: HubNavigationItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(60.dp),
        shape = RoundedCornerShape(16.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            item.isRunning -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                item.isRunning -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            }
        ),
        tonalElevation = if (isSelected) 3.dp else 1.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        item.isRunning -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                        item.isRunning -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.badge != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                ) {
                    Text(
                        text = item.badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            } else if (item.isRunning) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary)
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                )
            }
        }
    }
}
