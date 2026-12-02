package com.drnitz.youcan.ui.settings

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.backgrounds.LiveWallpaperDownloadState
import com.drnitz.youcan.core.backgrounds.LiveWallpaperManager
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.components.TactileButton
import com.drnitz.youcan.core.designsystem.components.ThemeSwitch
import com.drnitz.youcan.core.designsystem.previewColors
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.tactileSurface
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.ShortcutHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.BackgroundType
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.service.overlay.FloatingOverlayService
import com.drnitz.youcan.service.wallpaper.YoucanFocusWallpaperService
import com.drnitz.youcan.widget.WidgetConfigActivity
import kotlinx.coroutines.launch

/**
 * Compact, De-cluttered Settings Experience.
 *
 * Replaces endless vertical radio button lists with horizontal visual carousels,
 * compact interval grids, and grouped tactile cards.
 */
@Composable
fun SettingsScreen(
    userPreferences: UserPreferences,
    onUpdateDurations: (focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onUpdateBackground: (type: BackgroundType, customUri: String, blur: Float, dim: Float) -> Unit,
    onSelectLiveWallpaper: (String) -> Unit = {},
    onUpdateAlerts: (sound: Boolean, vibration: Boolean) -> Unit,
    onSetFloatingDock: (Boolean) -> Unit,
    onSetIslandPill: (Boolean) -> Unit = {},
    onSetAmoledMode: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetFocusScreensaver: (Boolean) -> Unit = {},
    onSetClockStyle: (ClockStyle) -> Unit = {},
    onSetThemeStyle: (ThemeStyle) -> Unit = {},
    onSetPomodoroTheme: (PomodoroTheme) -> Unit = {},
    onSetQuoteCategory: (QuoteCategory) -> Unit = {},
    onSetDarkMode: (Boolean) -> Unit = {},
    onSetNeuralAsrEnabled: (Boolean) -> Unit = {},
    onNavigateToWidgetStudio: (() -> Unit)? = null,
    onNavigateToBlocker: (() -> Unit)? = null,
    onNavigateToMascots: (() -> Unit)? = null,
    backupStats: com.drnitz.youcan.data.repository.BackupStats? = null,
    onExportBackup: ((java.io.OutputStream, (Result<Int>) -> Unit) -> Unit)? = null,
    onImportBackup: ((java.io.InputStream, (Result<Int>) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = context.applicationContext as YoucanApplication
    val presetStates by app.liveWallpaperManager.presetStates.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()

    var focusMinutesText by remember(userPreferences.focusDurationMinutes) {
        mutableStateOf(userPreferences.focusDurationMinutes.toString())
    }
    var shortBreakText by remember(userPreferences.shortBreakMinutes) {
        mutableStateOf(userPreferences.shortBreakMinutes.toString())
    }
    var longBreakText by remember(userPreferences.longBreakMinutes) {
        mutableStateOf(userPreferences.longBreakMinutes.toString())
    }
    var cyclesText by remember(userPreferences.cyclesBeforeLongBreak) {
        mutableStateOf(userPreferences.cyclesBeforeLongBreak.toString())
    }
    var dailyGoalText by remember(userPreferences.dailyStudyGoalMinutes) {
        mutableStateOf(userPreferences.dailyStudyGoalMinutes.toString())
    }

    var selectedBackground by remember(userPreferences.backgroundType) {
        mutableStateOf(userPreferences.backgroundType)
    }
    var customUri by remember(userPreferences.customWallpaperUri) {
        mutableStateOf(userPreferences.customWallpaperUri)
    }
    var customVideoPath by remember(userPreferences.customVideoUri) {
        mutableStateOf(userPreferences.customVideoUri)
    }
    var isImportingVideo by remember { mutableStateOf(false) }
    var wallpaperDim by remember(userPreferences.wallpaperDimAlpha) {
        mutableFloatStateOf(userPreferences.wallpaperDimAlpha)
    }
    var showOverlayDisclosure by remember { mutableStateOf(false) }
    var showUsageDisclosure by remember { mutableStateOf(false) }
    var showPrivacyNoticeDialog by remember { mutableStateOf(false) }

    if (showOverlayDisclosure) {
        AlertDialog(
            onDismissRequest = { showOverlayDisclosure = false },
            title = { Text("Display Over Other Apps") },
            text = {
                Text(
                    "Youcan uses the system overlay permission only when you enable the floating timer pill or Distraction Shield. " +
                        "It draws timer controls on screen and does not capture screen content."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showOverlayDisclosure = false
                    PermissionHelper.openOverlaySettings(context)
                }) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayDisclosure = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showUsageDisclosure) {
        AlertDialog(
            onDismissRequest = { showUsageDisclosure = false },
            title = { Text("App Usage Access Disclosure") },
            text = {
                Text(
                    "Youcan inspects foreground app usage locally on your device to power Digital Balance charts and Focus Shield. " +
                        "App usage records never leave your phone."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showUsageDisclosure = false
                    PermissionHelper.openUsageAccessSettings(context)
                }) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUsageDisclosure = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPrivacyNoticeDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyNoticeDialog = false },
            title = { Text("Privacy & On-Device Data") },
            text = {
                Text(
                    "All focus sessions, schedules, reminders, streaks, voice audio processing, and app usage logs stay local on your device.\n\n" +
                        "Network access is used only when you choose to download optional offline Whisper/ONNX models or live wallpaper presets over HTTPS."
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyNoticeDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            customUri = uri.toString()
            selectedBackground = BackgroundType.CUSTOM
            onUpdateBackground(BackgroundType.CUSTOM, uri.toString(), 10f, wallpaperDim)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isImportingVideo = true
            coroutineScope.launch {
                val imported = app.liveWallpaperManager.importCustomVideo(uri)
                isImportingVideo = false
                if (imported != null) {
                    customVideoPath = imported
                    selectedBackground = BackgroundType.CUSTOM_VIDEO
                    onUpdateBackground(BackgroundType.CUSTOM_VIDEO, imported, 10f, wallpaperDim)
                    Toast.makeText(context, "Live video wallpaper ready!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Unable to read selected video.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val bottomClearance = rememberBottomOverlayClearance()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Study & Timer Intervals Card
        item {
            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Timer & Intervals",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        TactileButton(
                            onClick = {
                                haptic.success()
                                val f = focusMinutesText.toIntOrNull() ?: 25
                                val sb = shortBreakText.toIntOrNull() ?: 5
                                val lb = longBreakText.toIntOrNull() ?: 15
                                val c = cyclesText.toIntOrNull() ?: 4
                                val g = dailyGoalText.toIntOrNull() ?: 120
                                onUpdateDurations(f, sb, lb, c)
                                onUpdateDailyGoal(g)
                            },
                            shape = RoundedCornerShape(10.dp),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 4 Compact Metric Fields: 2x2 grid on standard widths, stacked on narrow screens or scaled fonts
                    ResponsiveSettingFieldPair(
                        first = { fieldModifier ->
                            OutlinedTextField(
                                value = focusMinutesText,
                                onValueChange = { focusMinutesText = it },
                                label = { Text("Focus (m)", maxLines = 1) },
                                modifier = fieldModifier,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        },
                        second = { fieldModifier ->
                            OutlinedTextField(
                                value = shortBreakText,
                                onValueChange = { shortBreakText = it },
                                label = { Text("Short Break", maxLines = 1) },
                                modifier = fieldModifier,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ResponsiveSettingFieldPair(
                        first = { fieldModifier ->
                            OutlinedTextField(
                                value = longBreakText,
                                onValueChange = { longBreakText = it },
                                label = { Text("Long Break", maxLines = 1) },
                                modifier = fieldModifier,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        },
                        second = { fieldModifier ->
                            OutlinedTextField(
                                value = cyclesText,
                                onValueChange = { cyclesText = it },
                                label = { Text("Cycles", maxLines = 1) },
                                modifier = fieldModifier,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = dailyGoalText,
                        onValueChange = { dailyGoalText = it },
                        label = { Text("Daily Study Goal (minutes)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Focus Screensaver Switch
                    SettingToggleRow(
                        title = "Focus Screensaver",
                        subtitle = "Hides pause/stop controls while studying to prevent breaking focus",
                        checked = userPreferences.focusScreensaverEnabled,
                        onCheckedChange = onSetFocusScreensaver
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Audio cue toggle
                    SettingToggleRow(
                        title = "Phase Completion Sound",
                        subtitle = "Gentle chime when timer completes",
                        checked = userPreferences.soundAlertEnabled,
                        onCheckedChange = { onUpdateAlerts(it, userPreferences.vibrationAlertEnabled) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Vibration toggle
                    SettingToggleRow(
                        title = "Haptic Vibration Alert",
                        subtitle = "Subtle tactile confirmation on phase end",
                        checked = userPreferences.vibrationAlertEnabled,
                        onCheckedChange = { onUpdateAlerts(userPreferences.soundAlertEnabled, it) }
                    )
                }
            }
        }

        // 2. Aesthetic Design Style & Themes
        item {
            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ColorLens,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Aesthetic & Design Style",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val isSystemDark = isSystemInDarkTheme()
                    val isDarkThemeActive = userPreferences.isDarkMode ?: isSystemDark

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Theme Mode",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (isDarkThemeActive) "Dark Theme" else "Light Theme",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ThemeSwitch(
                            theme = if (isDarkThemeActive) "dark" else "light",
                            onThemeChange = { mode: String -> onSetDarkMode(mode == "dark") },
                            defaultEffect = "rain"
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Surface Physics (Monochrome, Claymorphism, Neumorphism)
                    Text("Surface Physics", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    val styles = ThemeStyle.entries
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth < 310.dp || fontScale > 1.15f) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                styles.chunked(2).forEach { rowStyles ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowStyles.forEach { style ->
                                            ThemeStylePill(
                                                style = style,
                                                isSelected = userPreferences.themeStyle == style,
                                                onClick = { onSetThemeStyle(style) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowStyles.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                styles.forEach { style ->
                                    ThemeStylePill(
                                        style = style,
                                        isSelected = userPreferences.themeStyle == style,
                                        onClick = { onSetThemeStyle(style) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Pomodoro Theme Palette Horizontal Swatches (17 palettes in a smooth strip!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Color Palette",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = userPreferences.pomodoroTheme.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(PomodoroTheme.entries) { theme ->
                            val isSelected = userPreferences.pomodoroTheme == theme
                            val (c1, c2, c3) = theme.previewColors()

                            Surface(
                                onClick = {
                                    haptic.lightClick()
                                    onSetPomodoroTheme(theme)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c1))
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c2))
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c3))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = theme.displayName,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Clock Face Styles Horizontal Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clock Face Style",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = userPreferences.clockStyle.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ClockStyle.entries) { style ->
                            val isSelected = userPreferences.clockStyle == style
                            Surface(
                                onClick = {
                                    haptic.lightClick()
                                    onSetClockStyle(style)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Daily Quotes Category Horizontal Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Quote Category",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = userPreferences.quoteCategory.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(QuoteCategory.entries) { category ->
                            val isSelected = userPreferences.quoteCategory == category
                            Surface(
                                onClick = {
                                    haptic.lightClick()
                                    onSetQuoteCategory(category)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Background Engine Selector
                    Text("Ambient Canvas Background", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    val orderedBackgrounds = remember {
                        listOf(
                            BackgroundType.LIVE_VIDEO,
                            BackgroundType.CUSTOM_VIDEO
                        ) + BackgroundType.entries.filterNot {
                            it == BackgroundType.LIVE_VIDEO || it == BackgroundType.CUSTOM_VIDEO
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(orderedBackgrounds) { bg ->
                            val isSelected = selectedBackground == bg
                            Surface(
                                onClick = {
                                    haptic.lightClick()
                                    selectedBackground = bg
                                    val activeUri = if (bg == BackgroundType.CUSTOM_VIDEO) customVideoPath else customUri
                                    onUpdateBackground(bg, activeUri, 10f, wallpaperDim)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Text(
                                    text = bg.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (selectedBackground == BackgroundType.LIVE_VIDEO) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "CURATED ON-DEMAND VIDEO LOOPS (CC0 / NASA PD)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiveWallpaperManager.PRESETS.forEach { preset ->
                                val st = presetStates[preset.id] ?: LiveWallpaperDownloadState.NotDownloaded
                                val isActivePreset = userPreferences.liveWallpaperId == preset.id
                                val sizeMb = preset.expectedBytes / (1024f * 1024f)

                                Surface(
                                    onClick = {
                                        haptic.lightClick()
                                        when (st) {
                                            is LiveWallpaperDownloadState.Ready -> onSelectLiveWallpaper(preset.id)
                                            is LiveWallpaperDownloadState.NotDownloaded,
                                            is LiveWallpaperDownloadState.Error -> app.liveWallpaperManager.downloadPreset(preset.id, activateOnReady = true)
                                            is LiveWallpaperDownloadState.Downloading -> Unit
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isActivePreset && st is LiveWallpaperDownloadState.Ready) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = if (isActivePreset && st is LiveWallpaperDownloadState.Ready) {
                                        androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else null
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = "${preset.title} • ${preset.category}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${preset.subtitle} (${"%.1f".format(sizeMb)} MB • ${preset.licenseLabel})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            when (st) {
                                                is LiveWallpaperDownloadState.Ready -> {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = if (isActivePreset) "Active ✓" else "Use",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(end = 4.dp)
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                haptic.lightClick()
                                                                app.liveWallpaperManager.deletePreset(preset.id)
                                                            },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Delete,
                                                                contentDescription = "Delete",
                                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                is LiveWallpaperDownloadState.Downloading -> {
                                                    IconButton(
                                                        onClick = { app.liveWallpaperManager.cancelDownload(preset.id) },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Cancel",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                is LiveWallpaperDownloadState.NotDownloaded,
                                                is LiveWallpaperDownloadState.Error -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Download,
                                                        contentDescription = "Download",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (st is LiveWallpaperDownloadState.Downloading) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            LinearProgressIndicator(
                                                progress = { st.progress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                            )
                                        } else if (st is LiveWallpaperDownloadState.Error) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = st.message,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (selectedBackground == BackgroundType.CUSTOM_VIDEO) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            enabled = !isImportingVideo,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            Text(
                                text = if (isImportingVideo) "Importing Video..." else if (customVideoPath.isNotBlank()) "Change Local Video (.mp4 / .webm)" else "Pick Local Video (.mp4 / .webm)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        if (isImportingVideo) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp))
                        }
                    }

                    if (selectedBackground == BackgroundType.CUSTOM) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            Text("Select Wallpaper Photo", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (selectedBackground != BackgroundType.AMOLED) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Dark Contrast Scrim: ${(wallpaperDim * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = wallpaperDim,
                            onValueChange = {
                                wallpaperDim = it
                                val activeUri = if (selectedBackground == BackgroundType.CUSTOM_VIDEO) customVideoPath else customUri
                                onUpdateBackground(selectedBackground, activeUri, 10f, it)
                            },
                            valueRange = 0.2f..0.85f
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            haptic.lightClick()
                            val component = ComponentName(context, YoucanFocusWallpaperService::class.java)
                            val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
                            }
                            runCatching {
                                context.startActivity(directIntent)
                            }.onFailure {
                                runCatching {
                                    context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Live wallpaper picker is unavailable on this device.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Set as Phone Live Wallpaper", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 3. Floating Tools & Focus Shield
        item {
            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tools & Multitasking",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val hasOverlayPermission = PermissionHelper.hasOverlayPermission(context)

                    // Floating Dock Toggle
                    SettingToggleRow(
                        title = "Draggable Floating Timer Pill",
                        subtitle = "Float a mini timer over other apps during active sessions",
                        checked = userPreferences.floatingDockEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (hasOverlayPermission) {
                                    onSetFloatingDock(true)
                                    FloatingOverlayService.start(context)
                                } else {
                                    showOverlayDisclosure = true
                                }
                            } else {
                                onSetFloatingDock(false)
                                FloatingOverlayService.stop(context)
                            }
                        }
                    )

                    if (userPreferences.floatingDockEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingToggleRow(
                            title = "Camera Notch Island Mode",
                            subtitle = "Anchor the timer at the top cutout camera notch",
                            checked = userPreferences.islandPillEnabled,
                            onCheckedChange = { enabled ->
                                onSetIslandPill(enabled)
                                FloatingOverlayService.stop(context)
                                FloatingOverlayService.start(context)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Focus Shield Navigation Button
                    Button(
                        onClick = { onNavigateToBlocker?.invoke() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (userPreferences.appBlockerEnabled) "Manage Focus Shield (Active)" else "Configure Focus Shield",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Mascot Studio & ONNX AI
                    if (onNavigateToMascots != null) {
                        OutlinedButton(
                            onClick = { onNavigateToMascots() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Face, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                            Text("Focus Mascots & ONNX Cartoonizer", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Widget Studio
                    OutlinedButton(
                        onClick = {
                            if (onNavigateToWidgetStudio != null) {
                                onNavigateToWidgetStudio()
                            } else {
                                context.startActivity(Intent(context, WidgetConfigActivity::class.java))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(16.dp).padding(end = 4.dp))
                        Text("Live Widget Studio & Presets", style = MaterialTheme.typography.labelMedium)
                    }

                    if (ShortcutHelper.isPinningSupported(context)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    ShortcutHelper.requestPinShortcut(context, ShortcutHelper.ShortcutTarget.START_TIMER)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp).padding(end = 4.dp))
                                Text("Pin Timer", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    ShortcutHelper.requestPinShortcut(context, ShortcutHelper.ShortcutTarget.ADD_TASK)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp).padding(end = 4.dp))
                                Text("Pin Task", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // 4. Data, Battery & Performance (100% Offline)
        item {
            var backupMessage by remember { mutableStateOf<String?>(null) }

            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri: Uri? ->
                if (uri != null) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                            onExportBackup?.invoke(outputStream) { result ->
                                result.onSuccess { count ->
                                    haptic.success()
                                    backupMessage = "Export complete ($count records)"
                                    android.widget.Toast.makeText(context, "Exported $count records successfully", android.widget.Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    backupMessage = "Export failed"
                                    android.widget.Toast.makeText(context, "Export failed: ${err.localizedMessage}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } catch (e: Exception) {
                        backupMessage = "Export error"
                    }
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            onImportBackup?.invoke(inputStream) { result ->
                                result.onSuccess { count ->
                                    haptic.success()
                                    backupMessage = "Restored ($count records)"
                                    android.widget.Toast.makeText(context, "Restored $count records", android.widget.Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    backupMessage = "Restore failed"
                                    android.widget.Toast.makeText(context, "Restore failed: ${err.localizedMessage}", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } catch (e: Exception) {
                        backupMessage = "Import error"
                    }
                }
            }

            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Data & Performance",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // AMOLED switch
                    SettingToggleRow(
                        title = "True Black AMOLED Mode",
                        subtitle = "Pitch black OLED power saving",
                        checked = userPreferences.amoledModeEnabled,
                        onCheckedChange = onSetAmoledMode
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Reduced motion switch
                    SettingToggleRow(
                        title = "Reduce Canvas Motion",
                        subtitle = "Disables particle animations for battery efficiency",
                        checked = userPreferences.reducedMotionOverride,
                        onCheckedChange = onSetReducedMotion
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // 100% Offline Local Backup
                    Text("100% Offline Local Backup", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (backupStats != null) {
                            "${backupStats.sessionCount} sessions • ${backupStats.planCount} tasks • ${backupStats.countdownCount} countdowns"
                        } else {
                            "Export all records to JSON on-device"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )

                    if (backupMessage != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(backupMessage ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.lightClick()
                                exportLauncher.launch("youcan_backup_${java.time.LocalDate.now()}.json")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Export JSON", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.lightClick()
                                importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Restore JSON", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            if (PermissionHelper.hasUsageStatsPermission(context)) {
                                PermissionHelper.openUsageAccessSettings(context)
                            } else {
                                showUsageDisclosure = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Configure App Usage Access", style = MaterialTheme.typography.labelSmall)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { showPrivacyNoticeDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Privacy & On-Device Data Notice", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = style.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * Arranges two numeric settings inputs side-by-side when space permits and stacks
 * them vertically on compact widths or large accessibility font scales to keep labels legible.
 */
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
