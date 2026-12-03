package com.drnitz.youcan.ui.settings

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.designsystem.AppWindowWidthClass
import com.drnitz.youcan.core.designsystem.CompactCardShape
import com.drnitz.youcan.core.designsystem.MinTouchTargetBox
import com.drnitz.youcan.core.designsystem.PillShape
import com.drnitz.youcan.core.designsystem.StandardCardShape
import com.drnitz.youcan.core.designsystem.components.SegmentedPill
import com.drnitz.youcan.core.designsystem.components.ThemeSwitch
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberWindowWidthClass
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.BackgroundType
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.service.wallpaper.YoucanFocusWallpaperService
import kotlinx.coroutines.launch

private const val FILTER_ALL = "ALL"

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
    onNavigateToCustomizeWorkspace: (() -> Unit)? = null,
    backupStats: com.drnitz.youcan.data.repository.BackupStats? = null,
    onExportBackup: ((java.io.OutputStream, (Result<Int>) -> Unit) -> Unit)? = null,
    onImportBackup: ((java.io.InputStream, (Result<Int>) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val widthClass = rememberWindowWidthClass()
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as YoucanApplication
    val presetStates by app.liveWallpaperManager.presetStates.collectAsState()

    // Preserved form, background, navigation, and dialog states across configuration changes
    var focusMinutesText by rememberSaveable(userPreferences.focusDurationMinutes) {
        mutableStateOf(userPreferences.focusDurationMinutes.toString())
    }
    var shortBreakText by rememberSaveable(userPreferences.shortBreakMinutes) {
        mutableStateOf(userPreferences.shortBreakMinutes.toString())
    }
    var longBreakText by rememberSaveable(userPreferences.longBreakMinutes) {
        mutableStateOf(userPreferences.longBreakMinutes.toString())
    }
    var cyclesText by rememberSaveable(userPreferences.cyclesBeforeLongBreak) {
        mutableStateOf(userPreferences.cyclesBeforeLongBreak.toString())
    }
    var dailyGoalText by rememberSaveable(userPreferences.dailyStudyGoalMinutes) {
        mutableStateOf(userPreferences.dailyStudyGoalMinutes.toString())
    }

    var selectedBackgroundName by rememberSaveable(userPreferences.backgroundType) {
        mutableStateOf(userPreferences.backgroundType.name)
    }
    val selectedBackground = remember(selectedBackgroundName) {
        BackgroundType.entries.firstOrNull { it.name == selectedBackgroundName } ?: BackgroundType.GENTLE_WAVES
    }
    var customUri by rememberSaveable(userPreferences.customWallpaperUri) {
        mutableStateOf(userPreferences.customWallpaperUri)
    }
    var customVideoPath by rememberSaveable(userPreferences.customVideoUri) {
        mutableStateOf(userPreferences.customVideoUri)
    }
    var isImportingVideo by rememberSaveable { mutableStateOf(false) }
    var wallpaperDim by rememberSaveable(userPreferences.wallpaperDimAlpha) {
        mutableFloatStateOf(userPreferences.wallpaperDimAlpha)
    }

    var showOverlayDisclosure by rememberSaveable { mutableStateOf(false) }
    var showUsageDisclosure by rememberSaveable { mutableStateOf(false) }
    var showPrivacyNoticeDialog by rememberSaveable { mutableStateOf(false) }
    var showRateAppDialog by rememberSaveable { mutableStateOf(false) }
    var backupMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterKey by rememberSaveable { mutableStateOf(FILTER_ALL) }
    var expandedSectionKey by rememberSaveable { mutableStateOf(SettingsCategory.TIMER.name) }

    if (showOverlayDisclosure) {
        AlertDialog(
            onDismissRequest = { showOverlayDisclosure = false },
            title = { Text("Display Over Other Apps") },
            text = {
                Text(
                    "Youcan uses Android's Draw Over Other Apps permission solely to keep your Floating Focus Pill or Camera Notch timer visible across apps during sessions.\n\n" +
                        "No screen content is recorded or transmitted."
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

    if (showRateAppDialog) {
        val app = context.applicationContext as? com.drnitz.youcan.YoucanApplication
        com.drnitz.youcan.ui.components.RateAppDialog(
            onRateNow = {
                showRateAppDialog = false
                scope.launch { app?.preferences?.recordReviewRated() }
                com.drnitz.youcan.core.util.InAppReviewHelper.launchPlayInAppReviewOrStore(context)
            },
            onRemindLater = {
                showRateAppDialog = false
                scope.launch { app?.preferences?.recordReviewRemindLater() }
            },
            onNotNow = {
                showRateAppDialog = false
                scope.launch { app?.preferences?.recordReviewNotNow() }
            }
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            customUri = uri.toString()
            selectedBackgroundName = BackgroundType.CUSTOM.name
            onUpdateBackground(BackgroundType.CUSTOM, uri.toString(), 10f, wallpaperDim)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isImportingVideo = true
            scope.launch {
                val imported = app.liveWallpaperManager.importCustomVideo(uri)
                isImportingVideo = false
                if (imported != null) {
                    customVideoPath = imported
                    selectedBackgroundName = BackgroundType.CUSTOM_VIDEO.name
                    onUpdateBackground(BackgroundType.CUSTOM_VIDEO, imported, 10f, wallpaperDim)
                    Toast.makeText(context, "Focus loop imported", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not import video loop", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null && onExportBackup != null) {
            try {
                val out = context.contentResolver.openOutputStream(uri)
                if (out != null) {
                    onExportBackup(out) { res ->
                        res.onSuccess { count ->
                            backupMessage = "Exported $count records to JSON"
                            Toast.makeText(context, "Backup exported", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            backupMessage = "Export failed: ${err.message}"
                        }
                    }
                }
            } catch (e: Exception) {
                backupMessage = "Export error: ${e.message}"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && onImportBackup != null) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                if (input != null) {
                    onImportBackup(input) { res ->
                        res.onSuccess { count ->
                            backupMessage = "Restored $count records"
                            Toast.makeText(context, "Backup restored", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            backupMessage = "Restore failed: ${err.message}"
                        }
                    }
                }
            } catch (e: Exception) {
                backupMessage = "Import error: ${e.message}"
            }
        }
    }

    val saveDurationsAndGoal: () -> Unit = {
        val f = focusMinutesText.toIntOrNull()?.coerceIn(1, 180) ?: 25
        val sb = shortBreakText.toIntOrNull()?.coerceIn(1, 60) ?: 5
        val lb = longBreakText.toIntOrNull()?.coerceIn(1, 90) ?: 15
        val c = cyclesText.toIntOrNull()?.coerceIn(1, 12) ?: 4
        val dg = dailyGoalText.toIntOrNull()?.coerceIn(15, 720) ?: 120
        focusMinutesText = f.toString()
        shortBreakText = sb.toString()
        longBreakText = lb.toString()
        cyclesText = c.toString()
        dailyGoalText = dg.toString()
        onUpdateDurations(f, sb, lb, c)
        onUpdateDailyGoal(dg)
        Toast.makeText(context, "Timer settings updated", Toast.LENGTH_SHORT).show()
    }

    val launchSystemLiveWallpaper: () -> Unit = {
        try {
            val component = ComponentName(context, YoucanFocusWallpaperService::class.java)
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                Toast.makeText(context, "Live wallpaper chooser unavailable", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val renderCategoryBody: @Composable (SettingsCategory, Boolean) -> Unit = { category, twoColumns ->
        when (category) {
            SettingsCategory.TIMER -> TimerSettingsContent(
                userPreferences = userPreferences,
                focusMinutesText = focusMinutesText,
                onFocusMinutesChange = { focusMinutesText = it },
                shortBreakText = shortBreakText,
                onShortBreakChange = { shortBreakText = it },
                longBreakText = longBreakText,
                onLongBreakChange = { longBreakText = it },
                cyclesText = cyclesText,
                onCyclesChange = { cyclesText = it },
                dailyGoalText = dailyGoalText,
                onDailyGoalChange = { dailyGoalText = it },
                twoColumnLayout = twoColumns,
                onSaveDurationsAndGoal = saveDurationsAndGoal,
                onSetFocusScreensaver = onSetFocusScreensaver,
                onUpdateAlerts = onUpdateAlerts
            )

            SettingsCategory.APPEARANCE -> AppearanceSettingsContent(
                context = context,
                userPreferences = userPreferences,
                selectedBackground = selectedBackground,
                customUri = customUri,
                customVideoPath = customVideoPath,
                isImportingVideo = isImportingVideo,
                wallpaperDim = wallpaperDim,
                presetStates = presetStates,
                liveWallpaperManager = app.liveWallpaperManager,
                onSetDarkMode = onSetDarkMode,
                onSetAmoledMode = onSetAmoledMode,
                onSetThemeStyle = onSetThemeStyle,
                onSetPomodoroTheme = onSetPomodoroTheme,
                onSetClockStyle = onSetClockStyle,
                onSetQuoteCategory = onSetQuoteCategory,
                onSelectBackground = { bg ->
                    selectedBackgroundName = bg.name
                    val activeUri = if (bg == BackgroundType.CUSTOM_VIDEO) customVideoPath else customUri
                    onUpdateBackground(bg, activeUri, 10f, wallpaperDim)
                },
                onSelectLiveWallpaper = onSelectLiveWallpaper,
                onUpdateDim = { dim ->
                    wallpaperDim = dim
                    val activeUri = if (selectedBackground == BackgroundType.CUSTOM_VIDEO) customVideoPath else customUri
                    onUpdateBackground(selectedBackground, activeUri, 10f, dim)
                },
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onPickVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                onSetSystemLiveWallpaper = launchSystemLiveWallpaper
            )

            SettingsCategory.TOOLS -> ToolsSettingsContent(
                context = context,
                userPreferences = userPreferences,
                twoColumnLayout = twoColumns,
                startScreenTitle = userPreferences.resolveWorkspace().startModule?.title ?: "Settings",
                onRequestOverlayPermission = { showOverlayDisclosure = true },
                onRequestUsagePermission = { showUsageDisclosure = true },
                onSetFloatingDock = onSetFloatingDock,
                onSetIslandPill = onSetIslandPill,
                onNavigateToCustomizeWorkspace = onNavigateToCustomizeWorkspace,
                onNavigateToBlocker = onNavigateToBlocker,
                onNavigateToMascots = onNavigateToMascots,
                onNavigateToWidgetStudio = onNavigateToWidgetStudio
            )

            SettingsCategory.DATA -> DataSettingsContent(
                userPreferences = userPreferences,
                backupStats = backupStats,
                backupMessage = backupMessage,
                twoColumnLayout = twoColumns,
                onSetReducedMotion = onSetReducedMotion,
                onExportClick = {
                    exportLauncher.launch("youcan_backup_${java.time.LocalDate.now()}.json")
                },
                onImportClick = {
                    importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                },
                onOpenPrivacyNotice = { showPrivacyNoticeDialog = true },
                onRateApp = { showRateAppDialog = true }
            )
        }
    }

    val normalizedQuery = searchQuery.trim().lowercase()
    val filteredCategories = remember(normalizedQuery, selectedFilterKey) {
        if (normalizedQuery.isNotBlank()) {
            SettingsCategory.entries.filter { category ->
                category.title.lowercase().contains(normalizedQuery) ||
                    category.searchKeywords.contains(normalizedQuery)
            }
        } else if (selectedFilterKey == FILTER_ALL) {
            SettingsCategory.entries
        } else {
            SettingsCategory.entries.filter { it.name == selectedFilterKey }
        }
    }

    val bottomClearance = rememberBottomOverlayClearance(basePadding = 24.dp)

    if (widthClass == AppWindowWidthClass.EXPANDED) {
        val activeRailCategory = remember(selectedFilterKey) {
            SettingsCategory.entries.firstOrNull { it.name == selectedFilterKey } ?: SettingsCategory.TIMER
        }
        val railListState = rememberLazyListState()
        val detailListState = rememberLazyListState()
        val systemDark = isSystemInDarkTheme()
        val isCurrentlyDark = userPreferences.isDarkMode ?: systemDark

        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LazyColumn(
                state = railListState,
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "rail_search") {
                    SettingsSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it }
                    )
                }

                items(SettingsCategory.entries, key = { it.name }) { category ->
                    SettingsCategoryHeaderCard(
                        category = category,
                        summary = category.summary(userPreferences, backupStats),
                        isSelected = normalizedQuery.isBlank() && activeRailCategory == category,
                        onClick = {
                            searchQuery = ""
                            selectedFilterKey = category.name
                        }
                    )
                }

                item(key = "rail_quick_actions") {
                    YoucanCard(shape = StandardCardShape, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Quick Access",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isCurrentlyDark) "Dark Mode" else "Light Mode",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                )
                                ThemeSwitch(
                                    isDark = isCurrentlyDark,
                                    onThemeChange = { onSetDarkMode(it) }
                                )
                            }
                            if (onNavigateToBlocker != null) {
                                OutlinedButton(
                                    onClick = {
                                        haptic.lightClick()
                                        onNavigateToBlocker()
                                    },
                                    shape = CompactCardShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Focus Shield")
                                }
                            }
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxSize()
            ) {
                val useTwoColumnsInPane = maxWidth >= 560.dp
                LazyColumn(
                    state = detailListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (normalizedQuery.isNotBlank()) {
                        if (filteredCategories.isEmpty()) {
                            item(key = "empty_search") {
                                SettingsEmptySearchCard(
                                    query = searchQuery,
                                    onClear = { searchQuery = "" }
                                )
                            }
                        } else {
                            items(filteredCategories, key = { it.name }) { category ->
                                YoucanCard(shape = StandardCardShape, modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = category.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = category.title,
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                        }
                                        renderCategoryBody(category, useTwoColumnsInPane)
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "detail_${activeRailCategory.name}") {
                            YoucanCard(shape = StandardCardShape, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = activeRailCategory.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Column {
                                            Text(
                                                text = activeRailCategory.title,
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                            Text(
                                                text = activeRailCategory.summary(userPreferences, backupStats),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    renderCategoryBody(activeRailCategory, useTwoColumnsInPane)
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        // COMPACT (<600.dp) and MEDIUM (600..839.dp) adaptive layout
        val isMedium = widthClass == AppWindowWidthClass.MEDIUM
        val listState = rememberLazyListState()
        val filterRowState = rememberLazyListState()
        val filterKeys = remember { listOf(FILTER_ALL) + SettingsCategory.entries.map { it.name } }
        val filterLabels = remember { listOf("All") + SettingsCategory.entries.map { it.shortLabel } }

        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = bottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "settings_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it }
                    )
                    if (isMedium) {
                        val selectedIndex = filterKeys.indexOf(selectedFilterKey).coerceAtLeast(0)
                        SegmentedPill(
                            items = filterKeys,
                            selectedIndex = selectedIndex,
                            onSelect = { index ->
                                selectedFilterKey = filterKeys[index]
                                if (filterKeys[index] != FILTER_ALL) {
                                    expandedSectionKey = filterKeys[index]
                                }
                            },
                            label = { key ->
                                val idx = filterKeys.indexOf(key)
                                filterLabels.getOrElse(idx) { key }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LazyRow(
                            state = filterRowState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filterKeys, key = { it }) { key ->
                                val isSelected = selectedFilterKey == key && normalizedQuery.isBlank()
                                val label = if (key == FILTER_ALL) {
                                    "All"
                                } else {
                                    SettingsCategory.valueOf(key).shortLabel
                                }
                                Surface(
                                    onClick = {
                                        haptic.lightClick()
                                        searchQuery = ""
                                        selectedFilterKey = key
                                        if (key != FILTER_ALL) {
                                            expandedSectionKey = key
                                        }
                                    },
                                    shape = PillShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                                    },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filteredCategories.isEmpty()) {
                item(key = "empty_search_compact") {
                    SettingsEmptySearchCard(
                        query = searchQuery,
                        onClear = { searchQuery = "" }
                    )
                }
            } else {
                items(filteredCategories, key = { it.name }) { category ->
                    val isSingleCategoryMode = selectedFilterKey != FILTER_ALL || normalizedQuery.isNotBlank()
                    val isExpanded = isSingleCategoryMode || expandedSectionKey == category.name
                    SettingsAccordionCard(
                        category = category,
                        summary = category.summary(userPreferences, backupStats),
                        expanded = isExpanded,
                        onToggleExpand = {
                            if (selectedFilterKey != FILTER_ALL && normalizedQuery.isBlank()) {
                                selectedFilterKey = FILTER_ALL
                                expandedSectionKey = category.name
                            } else {
                                expandedSectionKey = if (expandedSectionKey == category.name) "NONE" else category.name
                            }
                        }
                    ) {
                        renderCategoryBody(category, isMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Find a setting...") },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                MinTouchTargetBox(
                    onClick = { onQueryChange("") }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        singleLine = true,
        shape = PillShape,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SettingsEmptySearchCard(
    query: String,
    onClear: () -> Unit
) {
    YoucanCard(shape = StandardCardShape, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No settings match \"$query\"",
                style = MaterialTheme.typography.titleSmall
            )
            OutlinedButton(
                onClick = onClear,
                shape = CompactCardShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Clear Search")
            }
        }
    }
}
