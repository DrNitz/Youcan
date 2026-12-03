package com.drnitz.youcan.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.core.backgrounds.LiveWallpaperDownloadState
import com.drnitz.youcan.core.backgrounds.LiveWallpaperManager
import com.drnitz.youcan.core.designsystem.CompactCardShape
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.core.designsystem.PillShape
import com.drnitz.youcan.core.designsystem.StandardCardShape
import com.drnitz.youcan.core.designsystem.YoucanShapes
import com.drnitz.youcan.core.designsystem.components.TactileButton
import com.drnitz.youcan.core.designsystem.components.ThemeSwitch
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.previewColors
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.ShortcutHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.BackgroundType
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.data.repository.BackupStats
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.service.overlay.FloatingOverlayService
import com.drnitz.youcan.widget.WidgetConfigActivity
import kotlin.math.roundToInt

internal enum class SettingsCategory(
    val shortLabel: String,
    val title: String,
    val icon: ImageVector,
    val searchKeywords: String
) {
    TIMER(
        shortLabel = "Timer",
        title = "Timer & Alerts",
        icon = Icons.Rounded.Timer,
        searchKeywords = "timer focus break cycles goal screensaver sound vibration haptic duration interval"
    ),
    APPEARANCE(
        shortLabel = "Look",
        title = "Appearance & Canvas",
        icon = Icons.Rounded.Palette,
        searchKeywords = "dark light amoled theme color palette style clock quote wallpaper background video scrim dim"
    ),
    TOOLS(
        shortLabel = "Tools",
        title = "Tools & Shield",
        icon = Icons.Rounded.Tune,
        searchKeywords = "floating dock pill island notch focus shield blocker mascot widget shortcut pin usage permission"
    ),
    DATA(
        shortLabel = "Data",
        title = "Data & Privacy",
        icon = Icons.Rounded.Storage,
        searchKeywords = "backup export restore json motion animation battery privacy on-device data usage"
    )
}

internal fun SettingsCategory.summary(
    prefs: UserPreferences,
    backupStats: BackupStats?
): String = when (this) {
    SettingsCategory.TIMER -> {
        val alerts = listOfNotNull(
            if (prefs.soundAlertEnabled) "Sound" else null,
            if (prefs.vibrationAlertEnabled) "Haptic" else null
        ).joinToString(" + ").ifEmpty { "Silent" }
        "${prefs.focusDurationMinutes}m/${prefs.shortBreakMinutes}m · ${prefs.dailyStudyGoalMinutes}m goal · $alerts"
    }
    SettingsCategory.APPEARANCE -> {
        val mode = when (prefs.isDarkMode) {
            true -> "Dark"
            false -> "Light"
            null -> "System"
        }
        "$mode · ${prefs.pomodoroTheme.displayName} · ${prefs.clockStyle.displayName}"
    }
    SettingsCategory.TOOLS -> {
        val dockState = if (prefs.floatingDockEnabled) "Pill on" else "Pill off"
        "$dockState · Shield, Mascots & Widgets"
    }
    SettingsCategory.DATA -> {
        if (backupStats != null) {
            "${backupStats.sessionCount} sessions · ${backupStats.planCount} tasks · Local JSON"
        } else {
            "Offline JSON backup & privacy"
        }
    }
}

@Composable
internal fun SettingsCategoryHeaderCard(
    category: SettingsCategory,
    summary: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
        },
        label = "SettingsRailItemColor"
    )
    Surface(
        onClick = {
            haptic.lightClick()
            onClick()
        },
        shape = StandardCardShape,
        color = containerColor,
        border = if (isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CompactCardShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun SettingsAccordionCard(
    category: SettingsCategory,
    summary: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptic = rememberHapticFeedback()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "SettingsAccordionChevron"
    )
    YoucanCard(
        modifier = modifier.fillMaxWidth(),
        shape = StandardCardShape
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clickable {
                        haptic.lightClick()
                        onToggleExpand()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CompactCardShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!expanded) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse ${category.title}" else "Expand ${category.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                    content()
                }
            }
        }
    }
}

@Composable
internal fun TimerSettingsContent(
    userPreferences: UserPreferences,
    focusMinutesText: String,
    onFocusMinutesChange: (String) -> Unit,
    shortBreakText: String,
    onShortBreakChange: (String) -> Unit,
    longBreakText: String,
    onLongBreakChange: (String) -> Unit,
    cyclesText: String,
    onCyclesChange: (String) -> Unit,
    dailyGoalText: String,
    onDailyGoalChange: (String) -> Unit,
    twoColumnLayout: Boolean,
    onSaveDurationsAndGoal: () -> Unit,
    onSetFocusScreensaver: (Boolean) -> Unit,
    onUpdateAlerts: (Boolean, Boolean) -> Unit
) {
    val intervalsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Focus & Break Intervals",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ResponsiveSettingFieldPair(
                first = { mod ->
                    OutlinedTextField(
                        value = focusMinutesText,
                        onValueChange = { onFocusMinutesChange(it.filter(Char::isDigit).take(3)) },
                        label = { Text("Focus (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = mod
                    )
                },
                second = { mod ->
                    OutlinedTextField(
                        value = shortBreakText,
                        onValueChange = { onShortBreakChange(it.filter(Char::isDigit).take(3)) },
                        label = { Text("Short break") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = mod
                    )
                }
            )
            ResponsiveSettingFieldPair(
                first = { mod ->
                    OutlinedTextField(
                        value = longBreakText,
                        onValueChange = { onLongBreakChange(it.filter(Char::isDigit).take(3)) },
                        label = { Text("Long break") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = mod
                    )
                },
                second = { mod ->
                    OutlinedTextField(
                        value = cyclesText,
                        onValueChange = { onCyclesChange(it.filter(Char::isDigit).take(2)) },
                        label = { Text("Long every N") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = mod
                    )
                }
            )
            OutlinedTextField(
                value = dailyGoalText,
                onValueChange = { onDailyGoalChange(it.filter(Char::isDigit).take(4)) },
                label = { Text("Daily focus goal (minutes)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            TactileButton(
                onClick = onSaveDurationsAndGoal,
                shape = CompactCardShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Timer Settings")
            }
        }
    }

    val behaviorBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Session Alerts & Display",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingToggleRow(
                title = "Focus Screensaver",
                subtitle = "Dim idle clock into minimal ambient mode after 30s",
                checked = userPreferences.focusScreensaverEnabled,
                onCheckedChange = onSetFocusScreensaver
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
            SettingToggleRow(
                title = "Phase Completion Sound",
                subtitle = "Soft audio chime when a session finishes",
                checked = userPreferences.soundAlertEnabled,
                onCheckedChange = { onUpdateAlerts(it, userPreferences.vibrationAlertEnabled) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
            SettingToggleRow(
                title = "Haptic Vibration Alert",
                subtitle = "Double pulse vibration on phase transition",
                checked = userPreferences.vibrationAlertEnabled,
                onCheckedChange = { onUpdateAlerts(userPreferences.soundAlertEnabled, it) }
            )
        }
    }

    if (twoColumnLayout) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1.1f)) { intervalsBlock() }
            Box(modifier = Modifier.weight(0.9f)) { behaviorBlock() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            intervalsBlock()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
            behaviorBlock()
        }
    }
}

@Composable
internal fun AppearanceSettingsContent(
    context: Context,
    userPreferences: UserPreferences,
    selectedBackground: BackgroundType,
    customUri: String,
    customVideoPath: String,
    isImportingVideo: Boolean,
    wallpaperDim: Float,
    presetStates: Map<String, LiveWallpaperDownloadState>,
    liveWallpaperManager: LiveWallpaperManager,
    onSetDarkMode: (Boolean) -> Unit,
    onSetAmoledMode: (Boolean) -> Unit,
    onSetThemeStyle: (ThemeStyle) -> Unit,
    onSetPomodoroTheme: (PomodoroTheme) -> Unit,
    onSetClockStyle: (ClockStyle) -> Unit,
    onSetQuoteCategory: (QuoteCategory) -> Unit,
    onSelectBackground: (BackgroundType) -> Unit,
    onSelectLiveWallpaper: (String) -> Unit,
    onUpdateDim: (Float) -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onSetSystemLiveWallpaper: () -> Unit
) {
    val haptic = rememberHapticFeedback()
    val systemDark = isSystemInDarkTheme()
    val isCurrentlyDark = userPreferences.isDarkMode ?: systemDark

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = CompactCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Theme Mode",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (isCurrentlyDark) "Dark slate mode" else "Warm parchment light mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ThemeSwitch(
                        isDark = isCurrentlyDark,
                        onThemeChange = { newDark -> onSetDarkMode(newDark) }
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                SettingToggleRow(
                    title = "True Black AMOLED",
                    subtitle = "Pitch-black surfaces for OLED power saving",
                    checked = userPreferences.amoledModeEnabled,
                    onCheckedChange = onSetAmoledMode
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Surface Physics",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeStyle.entries.forEach { style ->
                    ThemeStylePill(
                        style = style,
                        isSelected = userPreferences.themeStyle == style,
                        onClick = { onSetThemeStyle(style) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.ColorLens,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Color Palette (${userPreferences.pomodoroTheme.displayName})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val paletteListState = rememberLazyListState()
            LazyRow(
                state = paletteListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(PomodoroTheme.entries, key = { it.id }) { theme ->
                    val isSelected = userPreferences.pomodoroTheme == theme
                    val (c1, c2, c3) = theme.previewColors()
                    Surface(
                        onClick = {
                            haptic.lightClick()
                            onSetPomodoroTheme(theme)
                        },
                        shape = CompactCardShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                        },
                        modifier = Modifier
                            .width(106.dp)
                            .heightIn(min = 58.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(c1, c2, c3).forEach { dot ->
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(dot)
                                    )
                                }
                            }
                            Text(
                                text = theme.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Clock Style",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val clockListState = rememberLazyListState()
            LazyRow(
                state = clockListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ClockStyle.entries, key = { it.id }) { style ->
                    val isSelected = userPreferences.clockStyle == style
                    CompactSelectionChip(
                        label = style.displayName,
                        isSelected = isSelected,
                        onClick = { onSetClockStyle(style) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Daily Quote Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val quoteListState = rememberLazyListState()
            LazyRow(
                state = quoteListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(QuoteCategory.entries, key = { it.id }) { category ->
                    val isSelected = userPreferences.quoteCategory == category
                    CompactSelectionChip(
                        label = category.displayName,
                        isSelected = isSelected,
                        onClick = { onSetQuoteCategory(category) }
                    )
                }
            }
            Text(
                text = userPreferences.quoteCategory.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Ambient Canvas Background",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val orderedBackgrounds = remember {
                listOf(
                    BackgroundType.LIVE_VIDEO,
                    BackgroundType.CUSTOM_VIDEO
                ) + BackgroundType.entries.filterNot {
                    it == BackgroundType.LIVE_VIDEO || it == BackgroundType.CUSTOM_VIDEO
                }
            }
            val bgListState = rememberLazyListState()
            LazyRow(
                state = bgListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(orderedBackgrounds, key = { it.id }) { bg ->
                    val isSelected = selectedBackground == bg
                    CompactSelectionChip(
                        label = bg.displayName,
                        isSelected = isSelected,
                        onClick = { onSelectBackground(bg) }
                    )
                }
            }

            if (selectedBackground == BackgroundType.LIVE_VIDEO) {
                Surface(
                    shape = CompactCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Curated Focus Loops (CC0 / Public Domain)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LiveWallpaperManager.PRESETS.forEach { preset ->
                            val st = presetStates[preset.id] ?: LiveWallpaperDownloadState.NotDownloaded
                            val isActivePreset = userPreferences.liveWallpaperId == preset.id
                            LiveWallpaperPresetRow(
                                presetTitle = preset.title,
                                presetSubtitle = preset.subtitle,
                                licenseLabel = preset.licenseLabel,
                                sizeMb = (preset.expectedBytes / (1024f * 1024f)).let { (it * 10).roundToInt() / 10f },
                                state = st,
                                isActive = isActivePreset,
                                onPrimaryClick = {
                                    haptic.lightClick()
                                    when (st) {
                                        is LiveWallpaperDownloadState.Ready -> onSelectLiveWallpaper(preset.id)
                                        is LiveWallpaperDownloadState.NotDownloaded,
                                        is LiveWallpaperDownloadState.Error ->
                                            liveWallpaperManager.downloadPreset(preset.id, activateOnReady = true)
                                        is LiveWallpaperDownloadState.Downloading -> Unit
                                    }
                                },
                                onCancelDownload = { liveWallpaperManager.cancelDownload(preset.id) },
                                onDeletePreset = { liveWallpaperManager.deletePreset(preset.id) }
                            )
                        }
                    }
                }
            }

            if (selectedBackground == BackgroundType.CUSTOM_VIDEO) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.lightClick()
                            onPickVideo()
                        },
                        enabled = !isImportingVideo,
                        shape = CompactCardShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isImportingVideo -> "Copying video..."
                                customVideoPath.isNotBlank() -> "Change Focus Video"
                                else -> "Pick Video Loop"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (customVideoPath.isNotBlank() && !isImportingVideo) {
                        Text(
                            text = "Ready",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (selectedBackground == BackgroundType.CUSTOM) {
                OutlinedButton(
                    onClick = {
                        haptic.lightClick()
                        onPickPhoto()
                    },
                    shape = CompactCardShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (customUri.isBlank()) "Pick Background Photo" else "Change Background Photo")
                }
            }

            if (selectedBackground != BackgroundType.AMOLED) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Readability Scrim",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(wallpaperDim * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Slider(
                        value = wallpaperDim,
                        onValueChange = onUpdateDim,
                        valueRange = 0f..0.7f
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    haptic.lightClick()
                    onSetSystemLiveWallpaper()
                },
                shape = CompactCardShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Set as System Live Wallpaper")
            }
        }
    }
}

@Composable
internal fun ToolsSettingsContent(
    context: Context,
    userPreferences: UserPreferences,
    twoColumnLayout: Boolean,
    startScreenTitle: String = "Home Overview",
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onSetFloatingDock: (Boolean) -> Unit,
    onSetIslandPill: (Boolean) -> Unit,
    onNavigateToCustomizeWorkspace: (() -> Unit)? = null,
    onNavigateToBlocker: (() -> Unit)?,
    onNavigateToMascots: (() -> Unit)?,
    onNavigateToWidgetStudio: (() -> Unit)?
) {
    val haptic = rememberHapticFeedback()
    val hasOverlayPermission = PermissionHelper.hasOverlayPermission(context)

    val overlayBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Floating Timer Overlay",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingToggleRow(
                title = "Floating Timer Pill",
                subtitle = if (hasOverlayPermission) {
                    "Show timer pill over other apps"
                } else {
                    "Overlay permission needed"
                },
                checked = userPreferences.floatingDockEnabled && hasOverlayPermission,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        if (PermissionHelper.hasOverlayPermission(context)) {
                            onSetFloatingDock(true)
                            FloatingOverlayService.start(context)
                        } else {
                            onRequestOverlayPermission()
                        }
                    } else {
                        onSetFloatingDock(false)
                        FloatingOverlayService.stop(context)
                    }
                }
            )
            AnimatedVisibility(visible = userPreferences.floatingDockEnabled && hasOverlayPermission) {
                Column {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    SettingToggleRow(
                        title = "Camera Notch Island Mode",
                        subtitle = "Anchor slim timer strip along status bar",
                        checked = userPreferences.islandPillEnabled,
                        onCheckedChange = { isIsland ->
                            onSetIslandPill(isIsland)
                            if (userPreferences.floatingDockEnabled) {
                                FloatingOverlayService.stop(context)
                                FloatingOverlayService.start(context)
                            }
                        }
                    )
                }
            }
        }
    }

    val toolsActionsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Quick Extensions & Shortcuts",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onNavigateToCustomizeWorkspace != null) {
                SettingsNavRow(
                    title = "Start Screen & App Layout",
                    subtitle = "Launch on $startScreenTitle · Reorder or hide features",
                    icon = Icons.Rounded.Tune,
                    onClick = onNavigateToCustomizeWorkspace
                )
            }
            if (onNavigateToBlocker != null) {
                SettingsNavRow(
                    title = "Focus Shield & Distraction Blocker",
                    subtitle = "App blocks, cooldowns, and break passes",
                    icon = Icons.Rounded.Security,
                    onClick = onNavigateToBlocker
                )
            }
            if (onNavigateToMascots != null) {
                SettingsNavRow(
                    title = "Focus Companions & Mascots",
                    subtitle = "Choose and unlock animated study partners",
                    icon = Icons.Rounded.Face,
                    onClick = onNavigateToMascots
                )
            }
            if (onNavigateToWidgetStudio != null) {
                SettingsNavRow(
                    title = "Widget Studio",
                    subtitle = "Customize Home Screen clock and task widgets",
                    icon = Icons.Rounded.Widgets,
                    onClick = onNavigateToWidgetStudio
                )
            } else {
                SettingsNavRow(
                    title = "Home Screen Widgets",
                    subtitle = "Configure widget theme and transparency",
                    icon = Icons.Rounded.Widgets,
                    onClick = { context.startActivity(Intent(context, WidgetConfigActivity::class.java)) }
                )
            }
            SettingsNavRow(
                title = "App Usage Access",
                subtitle = if (PermissionHelper.hasUsageStatsPermission(context)) {
                    "Granted for Digital Balance & Focus Shield"
                } else {
                    "Grant access for screen-time analytics and blocking"
                },
                icon = Icons.Rounded.PrivacyTip,
                onClick = {
                    if (PermissionHelper.hasUsageStatsPermission(context)) {
                        PermissionHelper.openUsageAccessSettings(context)
                    } else {
                        onRequestUsagePermission()
                    }
                }
            )

            if (ShortcutHelper.isPinningSupported(context)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.lightClick()
                            ShortcutHelper.requestPinShortcut(context, ShortcutHelper.ShortcutTarget.START_TIMER)
                        },
                        shape = CompactCardShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pin Timer", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            haptic.lightClick()
                            ShortcutHelper.requestPinShortcut(context, ShortcutHelper.ShortcutTarget.ADD_TASK)
                        },
                        shape = CompactCardShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pin Task", maxLines = 1)
                    }
                }
            }
        }
    }

    if (twoColumnLayout) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(0.95f)) { overlayBlock() }
            Box(modifier = Modifier.weight(1.05f)) { toolsActionsBlock() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            overlayBlock()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
            toolsActionsBlock()
        }
    }
}

@Composable
internal fun DataSettingsContent(
    userPreferences: UserPreferences,
    backupStats: BackupStats?,
    backupMessage: String?,
    twoColumnLayout: Boolean,
    onSetReducedMotion: (Boolean) -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onOpenPrivacyNotice: () -> Unit,
    onRateApp: () -> Unit = {}
) {
    val haptic = rememberHapticFeedback()

    val performanceBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Performance & Privacy",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingToggleRow(
                title = "Reduce Canvas Motion",
                subtitle = "Disable ambient particle motion to save battery",
                checked = userPreferences.reducedMotionOverride,
                onCheckedChange = onSetReducedMotion
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
            SettingsNavRow(
                title = "Privacy & On-Device Data",
                subtitle = "Review what stays local on your phone",
                icon = Icons.Rounded.PrivacyTip,
                onClick = onOpenPrivacyNotice
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
            SettingsNavRow(
                title = "Rate Youcan on Play Store",
                subtitle = "Share your feedback on Google Play",
                icon = Icons.Rounded.Star,
                onClick = onRateApp
            )
        }
    }

    val backupBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Offline Local Backup",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (backupStats != null) {
                    "${backupStats.sessionCount} sessions · ${backupStats.planCount} tasks · ${backupStats.countdownCount} countdowns"
                } else {
                    "Export or restore all local records via JSON"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!backupMessage.isNullOrBlank()) {
                Text(
                    text = backupMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptic.lightClick()
                        onExportClick()
                    },
                    shape = CompactCardShape,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Export JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        haptic.lightClick()
                        onImportClick()
                    },
                    shape = CompactCardShape,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Restore JSON", maxLines = 1)
                }
            }
        }
    }

    if (twoColumnLayout) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) { performanceBlock() }
            Box(modifier = Modifier.weight(1f)) { backupBlock() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            performanceBlock()
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
            backupBlock()
        }
    }
}

@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    Surface(
        onClick = {
            haptic.lightClick()
            onClick()
        },
        shape = CompactCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CompactSelectionChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val haptic = rememberHapticFeedback()
    Surface(
        onClick = {
            haptic.lightClick()
            onClick()
        },
        shape = PillShape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
        },
        modifier = Modifier.heightIn(min = 44.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LiveWallpaperPresetRow(
    presetTitle: String,
    presetSubtitle: String,
    licenseLabel: String,
    sizeMb: Float,
    state: LiveWallpaperDownloadState,
    isActive: Boolean,
    onPrimaryClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeletePreset: () -> Unit
) {
    Surface(
        onClick = onPrimaryClick,
        shape = YoucanShapes.medium,
        color = if (isActive && state is LiveWallpaperDownloadState.Ready) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
        border = if (isActive && state is LiveWallpaperDownloadState.Ready) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = presetTitle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$presetSubtitle · $licenseLabel · ${sizeMb} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (state) {
                    is LiveWallpaperDownloadState.Ready -> {
                        if (isActive) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Active",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Text(
                                text = "Use",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        MinTouchTargetBox(
                            onClick = onDeletePreset
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete downloaded wallpaper $presetTitle",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is LiveWallpaperDownloadState.Downloading -> {
                        Text(
                            text = "${(state.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        MinTouchTargetBox(
                            onClick = onCancelDownload
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Cancel wallpaper download",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    is LiveWallpaperDownloadState.NotDownloaded,
                    is LiveWallpaperDownloadState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (state is LiveWallpaperDownloadState.Error) "Retry" else "Get",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (state is LiveWallpaperDownloadState.Downloading) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                )
            } else if (state is LiveWallpaperDownloadState.Error) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
internal fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ThemeStylePill(
    style: ThemeStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    Surface(
        onClick = {
            haptic.lightClick()
            onClick()
        },
        shape = CompactCardShape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = style.title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ResponsiveSettingFieldPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 300.dp || fontScale > 1.15f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}
