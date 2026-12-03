package com.drnitz.youcan

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import com.drnitz.youcan.core.designsystem.AppWindowWidthClass
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberWindowWidthClass
import com.drnitz.youcan.core.util.WidgetPinningHelper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first
import com.drnitz.youcan.core.designsystem.YoucanTheme
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.ShortcutHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.core.viewmodel.YoucanViewModelFactory
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.service.timer.TimerStateManager
import com.drnitz.youcan.ui.analytics.AnalyticsScreen
import com.drnitz.youcan.ui.analytics.AnalyticsViewModel
import com.drnitz.youcan.domain.model.TaskPriority
import com.drnitz.youcan.ui.voice.VoiceActionSheet
import com.drnitz.youcan.ui.voice.voiceMicGestures
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Mic
import com.drnitz.youcan.ui.countdowns.AddCountdownDialog
import com.drnitz.youcan.ui.countdowns.CountdownsScreen
import com.drnitz.youcan.ui.countdowns.CountdownsViewModel
import com.drnitz.youcan.ui.home.HomeScreen
import com.drnitz.youcan.ui.home.HomeViewModel
import com.drnitz.youcan.ui.mascot.MascotCreatorSheet
import com.drnitz.youcan.ui.mascot.MascotOnboardingDialog
import com.drnitz.youcan.ui.mascot.MascotStudioScreen
import com.drnitz.youcan.ui.mascot.MascotViewModel
import com.drnitz.youcan.ui.navigation.AppIcons
import com.drnitz.youcan.ui.navigation.DynamicHorizonCapsule
import com.drnitz.youcan.ui.navigation.ExpandableSideBar
import com.drnitz.youcan.ui.navigation.QuickActionHubSheet
import com.drnitz.youcan.ui.navigation.SideBarCollapsedWidth
import com.drnitz.youcan.ui.navigation.effectiveStartDestination
import com.drnitz.youcan.ui.navigation.isDestinationAllowed
import com.drnitz.youcan.ui.navigation.sideBarDestinations
import com.drnitz.youcan.ui.reminders.AddReminderDialog
import com.drnitz.youcan.ui.settings.CustomizeWorkspaceScreen
import com.drnitz.youcan.ui.settings.SettingsScreen
import com.drnitz.youcan.ui.settings.SettingsViewModel
import com.drnitz.youcan.ui.streaks.StreaksScreen
import com.drnitz.youcan.ui.streaks.StreaksViewModel
import com.drnitz.youcan.ui.tasks.AddTaskDialog
import com.drnitz.youcan.ui.tasks.TasksScreen
import com.drnitz.youcan.ui.tasks.TasksViewModel
import com.drnitz.youcan.ui.timer.TimerScreen
import com.drnitz.youcan.ui.timer.TimerViewModel
import com.drnitz.youcan.ui.usage.UsageScreen
import com.drnitz.youcan.ui.usage.UsageViewModel
import com.drnitz.youcan.voice.VoiceCommandHandler
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class AppDestination(val title: String, val icon: ImageVector) {
    HOME("Home", AppIcons.House),
    TIMER("Focus", AppIcons.Timer),
    STREAKS("Streaks", AppIcons.Flame),
    COUNTDOWNS("Countdowns", AppIcons.CalendarDays),
    ANALYTICS("Analytics", AppIcons.ChartColumn),
    TASKS("Schedule", AppIcons.CircleCheckBig),
    USAGE("Usage", AppIcons.Smartphone),
    BLOCKER("Focus Shield", Icons.Rounded.Security),
    MASCOTS("Mascots", Icons.Rounded.Face),
    WIDGET_STUDIO("Widget Studio", AppIcons.LayoutGrid),
    SETTINGS("Settings", AppIcons.Settings),
    CUSTOMIZE_WORKSPACE("Workspace", Icons.Rounded.Tune),
    MORE("More", AppIcons.Ellipsis)
}

class MainActivity : ComponentActivity() {

    private val app by lazy { application as YoucanApplication }
    private val viewModelFactory by lazy { YoucanViewModelFactory(this) }
    private var initialDestination = mutableStateOf(AppDestination.HOME)
    private var hasExplicitDeepLink = mutableStateOf(false)
    private var deepLinkNonce = mutableStateOf(0)
    private var deepLinkQuickAction = mutableStateOf<DeepLinkQuickAction?>(null)
    private var requestedTasksTab = mutableStateOf(0)

    enum class DeepLinkQuickAction { ADD_TASK, ADD_COUNTDOWN, ADD_REMINDER }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        ShortcutHelper.initDynamicShortcuts(this)
        handleIntent(intent)

        lifecycleScope.launch {
            app.preferences.applyEmberRefreshIfNeeded()
            app.preferences.applyBlockerDefaultsMigrationIfNeeded()
            app.preferences.ensureReviewFirstSeenTimestamp()
            try {
                val userPrefs = app.preferences.userPreferencesFlow.first()
                if (userPrefs.appBlockerEnabled &&
                    com.drnitz.youcan.core.util.PermissionHelper.hasOverlayPermission(this@MainActivity) &&
                    com.drnitz.youcan.core.util.PermissionHelper.hasUsageStatsPermission(this@MainActivity)
                ) {
                    com.drnitz.youcan.service.blocker.AppBlockerService.start(this@MainActivity)
                }
            } catch (_: Exception) {}
        }

        setContent {
            val loadedPrefs by app.preferences.userPreferencesFlow.collectAsStateWithLifecycle(initialValue = null)
            val userPrefs = loadedPrefs ?: UserPreferences()
            val allSessions by remember(app.database) {
                app.database.sessionDao().getAllSessions()
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            val completedSessionsCount = remember(allSessions) { allSessions.count { it.isCompleted } }
            var showRateAppDialog by remember { mutableStateOf(false) }
            var hasEvaluatedReviewPrompt by remember { mutableStateOf(false) }
            var lastKnownCompletedCount by remember { mutableIntStateOf(-1) }

            LaunchedEffect(loadedPrefs, completedSessionsCount) {
                if (loadedPrefs == null) return@LaunchedEffect
                val prevCount = lastKnownCompletedCount
                lastKnownCompletedCount = completedSessionsCount
                val justCompletedSession = prevCount in 0 until completedSessionsCount
                if (!hasEvaluatedReviewPrompt || justCompletedSession) {
                    hasEvaluatedReviewPrompt = true
                    if (com.drnitz.youcan.core.util.InAppReviewHelper.shouldShowReviewPrompt(
                            prefs = userPrefs,
                            completedSessionsCount = completedSessionsCount
                        )
                    ) {
                        showRateAppDialog = true
                    }
                }
            }

            if (showRateAppDialog) {
                com.drnitz.youcan.ui.components.RateAppDialog(
                    onRateNow = {
                        showRateAppDialog = false
                        lifecycleScope.launch { app.preferences.recordReviewRated() }
                        com.drnitz.youcan.core.util.InAppReviewHelper.launchPlayInAppReviewOrStore(this@MainActivity)
                    },
                    onRemindLater = {
                        showRateAppDialog = false
                        lifecycleScope.launch { app.preferences.recordReviewRemindLater() }
                    },
                    onNotNow = {
                        showRateAppDialog = false
                        lifecycleScope.launch { app.preferences.recordReviewNotNow() }
                    }
                )
            }
            val systemInDark = isSystemInDarkTheme()
            val isDark = userPrefs.isDarkMode ?: systemInDark

            YoucanTheme(
                darkTheme = isDark,
                amoled = userPrefs.amoledModeEnabled,
                pomodoroTheme = userPrefs.pomodoroTheme,
                themeStyle = userPrefs.themeStyle
            ) {
                if (loadedPrefs != null) {
                    val workspace = remember(userPrefs) { userPrefs.resolveWorkspace() }
                    val resolvedInitialDest = if (hasExplicitDeepLink.value) {
                        initialDestination.value
                    } else {
                        workspace.effectiveStartDestination()
                    }
                    val resolvedTasksTab = if (hasExplicitDeepLink.value) {
                        requestedTasksTab.value
                    } else {
                        workspace.startTasksTab
                    }
                    MainAppScaffold(
                        initialDestination = resolvedInitialDest,
                        deepLinkNonce = deepLinkNonce.value,
                        deepLinkQuickAction = deepLinkQuickAction.value,
                        requestedTasksTab = resolvedTasksTab,
                        onConsumeDeepLinkAction = {
                            deepLinkQuickAction.value = null
                            hasExplicitDeepLink.value = false
                        },
                        userPreferences = userPrefs,
                        viewModelFactory = viewModelFactory,
                        isDarkMode = isDark
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(this)
        com.drnitz.youcan.widget.WidgetUpdateHelper.scheduleAllWidgetSync(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val action = VoiceCommandHandler.parseIntent(intent)
        VoiceCommandHandler.executeAction(this, action)
        when (action) {
            is VoiceCommandHandler.VoiceAction.StartTimer,
            is VoiceCommandHandler.VoiceAction.OpenTimer -> {
                initialDestination.value = AppDestination.TIMER
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenStats -> {
                initialDestination.value = AppDestination.ANALYTICS
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenWidgetStudio -> {
                initialDestination.value = AppDestination.WIDGET_STUDIO
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.AddCountdown -> {
                initialDestination.value = AppDestination.COUNTDOWNS
                deepLinkQuickAction.value = DeepLinkQuickAction.ADD_COUNTDOWN
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenCountdowns -> {
                initialDestination.value = AppDestination.COUNTDOWNS
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenStreaks -> {
                initialDestination.value = AppDestination.STREAKS
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenUsage -> {
                initialDestination.value = AppDestination.USAGE
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenBlocker -> {
                initialDestination.value = AppDestination.BLOCKER
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenSettings -> {
                initialDestination.value = AppDestination.SETTINGS
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.AddReminder -> {
                requestedTasksTab.value = 1
                initialDestination.value = AppDestination.TASKS
                deepLinkQuickAction.value = DeepLinkQuickAction.ADD_REMINDER
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenReminders -> {
                requestedTasksTab.value = 1
                initialDestination.value = AppDestination.TASKS
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.AddTask -> {
                requestedTasksTab.value = 0
                initialDestination.value = AppDestination.TASKS
                deepLinkQuickAction.value = DeepLinkQuickAction.ADD_TASK
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenTasks -> {
                requestedTasksTab.value = 0
                initialDestination.value = AppDestination.TASKS
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            is VoiceCommandHandler.VoiceAction.OpenHome -> {
                initialDestination.value = AppDestination.HOME
                hasExplicitDeepLink.value = true
                deepLinkNonce.value++
            }
            else -> {}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(
    initialDestination: AppDestination,
    deepLinkNonce: Int = 0,
    deepLinkQuickAction: MainActivity.DeepLinkQuickAction? = null,
    requestedTasksTab: Int = 0,
    onConsumeDeepLinkAction: () -> Unit = {},
    userPreferences: UserPreferences,
    viewModelFactory: YoucanViewModelFactory,
    isDarkMode: Boolean = false
) {
    val widthClass = rememberWindowWidthClass()
    val isWideScreen = widthClass != AppWindowWidthClass.COMPACT

    val context = LocalContext.current
    val app = remember { context.applicationContext as YoucanApplication }
    val coroutineScope = rememberCoroutineScope()

    val homeVm: HomeViewModel = viewModel(factory = viewModelFactory)
    val streakData by homeVm.streakData.collectAsStateWithLifecycle()
    val mascotVm: MascotViewModel = viewModel(factory = viewModelFactory)

    val workspace = remember(userPreferences) { userPreferences.resolveWorkspace() }
    val homeStartDest = remember(workspace) { workspace.effectiveStartDestination() }

    var currentDestinationName by rememberSaveable { mutableStateOf(initialDestination.name) }
    var currentDestination by remember {
        mutableStateOf(
            AppDestination.entries.firstOrNull { it.name == currentDestinationName } ?: homeStartDest
        )
    }
    fun navigateTo(dest: AppDestination) {
        currentDestination = dest
        currentDestinationName = dest.name
    }

    var customizeReturnDestName by rememberSaveable { mutableStateOf(AppDestination.SETTINGS.name) }
    var activeTasksTab by rememberSaveable { mutableIntStateOf(requestedTasksTab) }
    var lastHandledDeepLinkNonce by rememberSaveable { mutableIntStateOf(0) }

    var sideBarExpanded by rememberSaveable { mutableStateOf(widthClass == AppWindowWidthClass.EXPANDED) }
    val haptic = rememberHapticFeedback()
    var showQuickActionSheet by rememberSaveable { mutableStateOf(false) }
    var showQuickAddTaskDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickAddCountdownDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickAddReminderDialog by rememberSaveable { mutableStateOf(false) }
    var showVoiceActionSheet by rememberSaveable { mutableStateOf(false) }
    var initialVoicePushToTalk by rememberSaveable { mutableStateOf(false) }
    var showOnboardingCreatorSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(deepLinkNonce, deepLinkQuickAction, initialDestination, requestedTasksTab) {
        if (deepLinkNonce > lastHandledDeepLinkNonce || deepLinkQuickAction != null) {
            lastHandledDeepLinkNonce = deepLinkNonce
            navigateTo(initialDestination)
            activeTasksTab = requestedTasksTab
            when (deepLinkQuickAction) {
                MainActivity.DeepLinkQuickAction.ADD_TASK -> {
                    showQuickAddTaskDialog = true
                    onConsumeDeepLinkAction()
                }
                MainActivity.DeepLinkQuickAction.ADD_COUNTDOWN -> {
                    showQuickAddCountdownDialog = true
                    onConsumeDeepLinkAction()
                }
                MainActivity.DeepLinkQuickAction.ADD_REMINDER -> {
                    showQuickAddReminderDialog = true
                    onConsumeDeepLinkAction()
                }
                null -> {
                    onConsumeDeepLinkAction()
                }
            }
        }
    }

    LaunchedEffect(workspace) {
        if (!workspace.isDestinationAllowed(currentDestination)) {
            navigateTo(homeStartDest)
        }
    }

    BackHandler(enabled = currentDestination != homeStartDest) {
        if (currentDestination == AppDestination.CUSTOMIZE_WORKSPACE) {
            val backDest = AppDestination.entries.firstOrNull { it.name == customizeReturnDestName } ?: homeStartDest
            navigateTo(backDest)
        } else {
            navigateTo(homeStartDest)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!PermissionHelper.hasNotificationPermission(context)) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val visibleItems = remember(workspace) { workspace.sideBarDestinations() }

    val timerSnapshot by TimerStateManager.snapshot.collectAsStateWithLifecycle()
    val isFocusTimerRunning = timerSnapshot.status == TimerStatus.RUNNING
    val isFocusScreensaverActive = currentDestination == AppDestination.TIMER &&
        isFocusTimerRunning &&
        userPreferences.focusScreensaverEnabled

    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val pendingTasksCount by remember(app, todayEpochDay) {
        app.database.dailyPlanDao().getPlansForDay(todayEpochDay).map { list ->
            list.count { !it.isCompleted }
        }
    }.collectAsStateWithLifecycle(initialValue = 0)

    val view = LocalView.current
    DisposableEffect(isFocusScreensaverActive) {
        val activity = context as? ComponentActivity
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (isFocusScreensaverActive) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            val activity = context as? ComponentActivity
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val onSelectNavDest: (AppDestination) -> Unit = { dest ->
        if (dest == AppDestination.TASKS) {
            activeTasksTab = workspace.startTasksTab
        }
        navigateTo(dest)
        sideBarExpanded = false
    }

    val effectiveDest = currentDestination

    LaunchedEffect(isFocusScreensaverActive) {
        if (isFocusScreensaverActive) sideBarExpanded = false
    }

    @Composable
    fun ContentArea() {
        val destOrder = remember {
            listOf(
                AppDestination.HOME,
                AppDestination.TIMER,
                AppDestination.STREAKS,
                AppDestination.COUNTDOWNS,
                AppDestination.ANALYTICS,
                AppDestination.TASKS,
                AppDestination.USAGE,
                AppDestination.MASCOTS,
                AppDestination.WIDGET_STUDIO,
                AppDestination.SETTINGS,
                AppDestination.CUSTOMIZE_WORKSPACE,
                AppDestination.MORE
            )
        }

        AnimatedContent(
            targetState = effectiveDest,
            transitionSpec = {
                val fromIndex = destOrder.indexOf(initialState).takeIf { it >= 0 } ?: 0
                val toIndex = destOrder.indexOf(targetState).takeIf { it >= 0 } ?: 0
                val isForward = toIndex >= fromIndex

                val slideFraction = 0.06f
                val enter = if (isForward) {
                    slideInVertically(
                        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                    ) { (it * slideFraction).toInt() }
                } else {
                    slideInVertically(
                        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                    ) { (-it * slideFraction).toInt() }
                } + fadeIn(animationSpec = tween(220, easing = LinearOutSlowInEasing)) +
                    scaleIn(initialScale = 0.98f, animationSpec = tween(220, easing = LinearOutSlowInEasing))

                val exit = if (isForward) {
                    slideOutVertically(
                        animationSpec = tween(170, easing = FastOutLinearInEasing)
                    ) { (-it * slideFraction).toInt() }
                } else {
                    slideOutVertically(
                        animationSpec = tween(170, easing = FastOutLinearInEasing)
                    ) { (it * slideFraction).toInt() }
                } + fadeOut(animationSpec = tween(170, easing = FastOutLinearInEasing))

                enter togetherWith exit
            },
            label = "DestinationScreenTransition"
        ) { dest ->
            when (dest) {
                AppDestination.TIMER -> {
                    val timerVm: TimerViewModel = viewModel(factory = viewModelFactory)
                        TimerScreen(
                            userPreferences = userPreferences,
                            viewModel = timerVm,
                            onNavigateToCountdowns = { navigateTo(AppDestination.COUNTDOWNS) },
                            onNavigateToBlocker = { navigateTo(AppDestination.BLOCKER) }
                        )
                }
                AppDestination.HOME -> {
                    val nearestCountdown by homeVm.nearestCountdown.collectAsStateWithLifecycle()
                    val allCountdowns by homeVm.allCountdowns.collectAsStateWithLifecycle()
                    val todayPlans by homeVm.todayPlans.collectAsStateWithLifecycle()
                    val homeSelectedDate by homeVm.selectedDate.collectAsStateWithLifecycle()
                    val selectedDatePlans by homeVm.selectedDatePlans.collectAsStateWithLifecycle()
                    val allUpcomingTasks by homeVm.allUpcomingTasks.collectAsStateWithLifecycle()
                    val favoriteQuotes by homeVm.favoriteQuotes.collectAsStateWithLifecycle()
                    val userMantras by homeVm.userMantras.collectAsStateWithLifecycle()
                    val sessions by homeVm.sessions.collectAsStateWithLifecycle()
                    val allReminders by homeVm.allReminders.collectAsStateWithLifecycle()

                    AdaptiveScreenWrapper {
                        HomeScreen(
                            countdowns = allCountdowns,
                            nearestCountdown = nearestCountdown,
                            plans = selectedDatePlans,
                            allUpcomingTasks = allUpcomingTasks,
                            allReminders = allReminders,
                            selectedDate = homeSelectedDate,
                            onDateSelected = { homeVm.selectDate(it) },
                            onToggleReminder = { homeVm.toggleReminder(it) },
                            streakData = streakData,
                            sessions = sessions,
                            dailyGoalMinutes = userPreferences.dailyStudyGoalMinutes,
                            onStartFocus = {
                                navigateTo(AppDestination.TIMER)
                                FocusTimerService.startTimer(context)
                            },
                            onNavigateToStreaks = {
                                navigateTo(AppDestination.STREAKS)
                            },
                            onNavigateToCountdowns = {
                                navigateTo(AppDestination.COUNTDOWNS)
                            },
                            onNavigateToAnalytics = {
                                navigateTo(AppDestination.ANALYTICS)
                            },
                            onNavigateToTasks = {
                                activeTasksTab = workspace.startTasksTab
                                navigateTo(AppDestination.TASKS)
                            },
                            onNavigateToBlocker = {
                                navigateTo(AppDestination.BLOCKER)
                            },
                            onNavigateToWidgetStudio = {
                                navigateTo(AppDestination.WIDGET_STUDIO)
                            },
                            onTogglePlan = { plan -> homeVm.togglePlan(plan) },
                            onDeletePlan = { plan -> homeVm.deletePlan(plan) },
                            onAddTask = { task, date, mins, hasRem, remH, remM, priority, estimatedMins, subtasks, startMin, endMin, catLabel ->
                                homeVm.addTask(
                                    task = task,
                                    date = date,
                                    targetMinutes = mins,
                                    hasReminder = hasRem,
                                    reminderHour = remH,
                                    reminderMinute = remM,
                                    priority = priority,
                                    estimatedMinutes = estimatedMins,
                                    subtasks = subtasks,
                                    startMinuteOfDay = startMin,
                                    endMinuteOfDay = endMin,
                                    categoryLabel = catLabel
                                )
                            },
                            onAddCountdown = { title, targetMillis, subject, offsets, dailyTargetMins, phases ->
                                homeVm.addCountdown(title, targetMillis, subject, offsets, dailyTargetMins, phases)
                            },
                            onAddReminder = { title, hour, minute, days, oneOffDate ->
                                homeVm.addReminder(title, hour, minute, days, oneOffDate)
                            },
                            onCopyPlanToTomorrow = { homeVm.copyPlanToTomorrow() },
                            quoteCategory = userPreferences.quoteCategory,
                            favoriteQuotes = favoriteQuotes,
                            userMantras = userMantras,
                            onToggleFavoriteQuote = { text, author, cat ->
                                homeVm.toggleFavoriteQuote(text, author, cat)
                            },
                            onRemoveFavoriteQuote = { fav -> homeVm.removeFavoriteQuote(fav) },
                            onAddUserMantra = { mantra -> homeVm.addUserMantra(mantra) },
                            onToggleUserMantra = { mantra -> homeVm.toggleUserMantra(mantra) },
                            onDeleteUserMantra = { mantra -> homeVm.deleteUserMantra(mantra) },
                            onQuoteCategoryChanged = { cat -> homeVm.setQuoteCategory(cat) },
                            workspace = workspace
                        )
                    }
                }
                AppDestination.STREAKS -> {
                    val streaksVm: StreaksViewModel = viewModel(factory = viewModelFactory)
                    val streakData by streaksVm.streakData.collectAsStateWithLifecycle()
                    val sessions by streaksVm.sessions.collectAsStateWithLifecycle()
                    val streakInsights by streaksVm.insights.collectAsStateWithLifecycle()

                    AdaptiveScreenWrapper {
                        StreaksScreen(
                            streakData = streakData,
                            sessions = sessions,
                            insights = streakInsights,
                            onFreezeStreak = { date -> streaksVm.freezeStreak(date) },
                            onManualLog = { subject, minutes, note ->
                                streaksVm.logManualSession(subject, minutes, note)
                            },
                            onDeleteSession = { session -> streaksVm.deleteSession(session) }
                        )
                    }
                }
                AppDestination.COUNTDOWNS -> {
                    val countdownsVm: CountdownsViewModel = viewModel(factory = viewModelFactory)
                    val countdowns by countdownsVm.countdowns.collectAsStateWithLifecycle()

                    MoreSubScreenContainer(
                        title = "Countdowns",
                        onBack = { navigateTo(homeStartDest) },
                        actions = {
                            IconButton(
                                onClick = {
                                    WidgetPinningHelper.pinWidget(context, com.drnitz.youcan.widget.CountdownWidgetReceiver::class.java, "Countdown Widget")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = "Pin Widget",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    ) {
                        CountdownsScreen(
                            countdowns = countdowns,
                            onAddCountdown = { title, subject, targetMillis, offsets, dailyTargetMins, phases ->
                                countdownsVm.addCountdown(title, targetMillis, subject, offsets, dailyTargetMins, phases)
                            },
                            onDeleteCountdown = { item -> countdownsVm.deleteCountdown(item) },
                            onUpdateCountdown = { item -> countdownsVm.updateCountdown(item) },
                            onToggleReminderOffset = { item, offset -> countdownsVm.toggleReminderOffset(item, offset) },
                            onStartFocus = { subject ->
                                FocusTimerService.startTimer(context = context, subject = subject, customDurationMinutes = 25)
                                navigateTo(AppDestination.TIMER)
                            }
                        )
                    }
                }
                AppDestination.ANALYTICS -> {
                    val analyticsVm: AnalyticsViewModel = viewModel(factory = viewModelFactory)
                    val sessions by analyticsVm.sessions.collectAsStateWithLifecycle()
                    val streakData by analyticsVm.streakData.collectAsStateWithLifecycle()
                    val breakPasses by analyticsVm.breakPasses.collectAsStateWithLifecycle()

                    MoreSubScreenContainer(
                        title = "Study Analytics",
                        onBack = { navigateTo(homeStartDest) },
                        actions = {
                            IconButton(
                                onClick = {
                                    WidgetPinningHelper.pinWidget(context, com.drnitz.youcan.widget.AnalyticsWidgetReceiver::class.java, "Study Analytics Widget")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = "Pin Widget",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    ) {
                        AnalyticsScreen(
                            sessions = sessions,
                            streakData = streakData,
                            breakPasses = breakPasses
                        )
                    }
                }
                AppDestination.TASKS -> {
                    val tasksVm: TasksViewModel = viewModel(factory = viewModelFactory)
                    val selectedTasksDate by tasksVm.selectedDate.collectAsStateWithLifecycle()
                    val tasksForSelectedDate by tasksVm.tasks.collectAsStateWithLifecycle()
                    val scheduledDateEpochDays by tasksVm.scheduledDateEpochDays.collectAsStateWithLifecycle()
                    val reminders by tasksVm.reminders.collectAsStateWithLifecycle()

                    AdaptiveScreenWrapper {
                        TasksScreen(
                            tasks = tasksForSelectedDate,
                            selectedDate = selectedTasksDate,
                            scheduledDateEpochDays = scheduledDateEpochDays,
                            onDateChanged = { tasksVm.selectDate(it) },
                            onAddTask = { task, date, targetMinutes, hasReminder, reminderHour, reminderMinute, priority, estimatedMinutes, subtasks, startMin, endMin, catLabel ->
                                tasksVm.addTask(
                                    task = task,
                                    date = date,
                                    targetMinutes = targetMinutes,
                                    hasReminder = hasReminder,
                                    reminderHour = reminderHour,
                                    reminderMinute = reminderMinute,
                                    priority = priority,
                                    estimatedMinutes = estimatedMinutes,
                                    subtasks = subtasks,
                                    startMinuteOfDay = startMin,
                                    endMinuteOfDay = endMin,
                                    categoryLabel = catLabel
                                )
                            },
                            onToggleTask = { task -> tasksVm.toggleTask(task) },
                            onDeleteTask = { task -> tasksVm.deleteTask(task) },
                            onUpdateTaskReminder = { task, hasReminder, hour, minute ->
                                tasksVm.updateTaskReminder(task, hasReminder, hour, minute)
                            },
                            onCopyTasksToTomorrow = { tasksVm.copyTasksToTomorrow() },
                            onFocusTask = { task ->
                                val durationMins = if (task.scheduleDurationMinutes > 0) task.scheduleDurationMinutes else 25
                                FocusTimerService.startTimer(
                                    context = context,
                                    subject = task.task,
                                    customDurationMinutes = durationMins
                                )
                                navigateTo(AppDestination.TIMER)
                            },
                            onToggleSubTask = { task, subTaskId ->
                                tasksVm.toggleSubTask(task, subTaskId)
                            },
                            onAddSubTask = { task, title, mins ->
                                tasksVm.addSubTaskToSchedule(task, title, mins)
                            },
                            onMoveSubTaskToTomorrow = { task, subTaskId ->
                                tasksVm.moveSubTaskToDate(task, subTaskId, task.date.plusDays(1))
                            },
                            onContinueScheduleToTomorrow = { task ->
                                tasksVm.continueScheduleToDate(task, task.date.plusDays(1))
                            },
                            onRescheduleSameDayTime = { task, sMin, eMin, remH, remM ->
                                tasksVm.rescheduleTaskTime(task, sMin, eMin, remH, remM)
                            },
                            onContinueScheduleToDate = { task, targetDate ->
                                tasksVm.continueScheduleToDate(task, targetDate)
                            },
                            onRevertScheduleMove = { task, sMin, eMin, hasOverride, remH, remM ->
                                tasksVm.revertScheduleMove(task, sMin, eMin, hasOverride, remH, remM)
                            },
                            onUndoSourceScheduleMove = { task, sMin, eMin, hasOverride, remH, remM ->
                                tasksVm.undoMoveFromSourceSchedule(task, sMin, eMin, hasOverride, remH, remM)
                            },
                            onRevertSubTaskMove = { task, subId, sMin, eMin, hasOverride ->
                                tasksVm.revertSubTaskMove(task, subId, sMin, eMin, hasOverride)
                            },
                            reminders = reminders,
                            onToggleReminder = { item, isEnabled -> tasksVm.toggleReminder(item, isEnabled) },
                            onDeleteReminder = { item -> tasksVm.deleteReminder(item) },
                            onAddReminder = { title, hour, minute, daysOfWeek, oneOffDate ->
                                tasksVm.addReminder(title, hour, minute, daysOfWeek, oneOffDate)
                            },
                            onToggleReminderCompleted = { item -> tasksVm.toggleReminderCompletion(item) },
                            onRescheduleReminder = { item, title, hour, minute, daysOfWeek, oneOffDate ->
                                tasksVm.rescheduleReminder(item, title, hour, minute, daysOfWeek, oneOffDate)
                            },
                            initialTab = activeTasksTab,
                            showScheduleTab = workspace.isTasksEnabled,
                            showRemindersTab = workspace.isRemindersEnabled
                        )
                    }
                }
                AppDestination.USAGE -> {
                    val usageVm: UsageViewModel = viewModel(factory = viewModelFactory)
                    val usageList by usageVm.usageList.collectAsStateWithLifecycle()
                    val hasUsagePermission by usageVm.hasPermission.collectAsStateWithLifecycle()
                    val hourlyStats by usageVm.hourlyStats.collectAsStateWithLifecycle()
                    val todayFocusMinutes by usageVm.todayFocusMinutes.collectAsStateWithLifecycle()
                    val selectedDate by usageVm.selectedDate.collectAsStateWithLifecycle()
                    val selectedFilter by usageVm.selectedFilter.collectAsStateWithLifecycle()
                    val searchQuery by usageVm.searchQuery.collectAsStateWithLifecycle()
                    val inspectedApp by usageVm.inspectedApp.collectAsStateWithLifecycle()
                    val inspectedAppHourly by usageVm.inspectedAppHourly.collectAsStateWithLifecycle()

                    LaunchedEffect(Unit) {
                        usageVm.checkPermissionAndLoad()
                    }

                    MoreSubScreenContainer(
                        title = "App Usage",
                        onBack = { navigateTo(homeStartDest) },
                        actions = {
                            IconButton(onClick = { usageVm.applyPresets() }) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = "Auto-Tag Distracting Apps",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    ) {
                        UsageScreen(
                            usageList = usageList,
                            hasPermission = hasUsagePermission,
                            hourlyStats = hourlyStats,
                            todayFocusMinutes = todayFocusMinutes,
                            selectedDate = selectedDate,
                            selectedFilter = selectedFilter,
                            searchQuery = searchQuery,
                            inspectedApp = inspectedApp,
                            inspectedAppHourly = inspectedAppHourly,
                            onSelectDate = { usageVm.selectDate(it) },
                            onSelectFilter = { usageVm.setFilter(it) },
                            onSearchQueryChange = { usageVm.setSearchQuery(it) },
                            onInspectApp = { usageVm.inspectApp(it) },
                            onDismissInspector = { usageVm.dismissAppInspector() },
                            onRefreshUsage = { usageVm.checkPermissionAndLoad() },
                            onToggleDistracting = { info, isDistracting ->
                                usageVm.setDistracting(info, isDistracting)
                            },
                            onSetAppCategory = { info, category ->
                                usageVm.setAppCategory(info, category)
                            },
                            onApplyPresets = { usageVm.applyPresets() }
                        )
                    }
                }
                AppDestination.BLOCKER -> {
                    val blockerVm: com.drnitz.youcan.ui.blocker.AppBlockerViewModel = viewModel(factory = viewModelFactory)
                    AdaptiveScreenWrapper {
                        com.drnitz.youcan.ui.blocker.AppBlockerScreen(
                            viewModel = blockerVm,
                            onOpenMascotStudio = { navigateTo(AppDestination.MASCOTS) },
                            onNavigateBack = { navigateTo(homeStartDest) }
                        )
                    }
                }
                AppDestination.MASCOTS -> {
                    val settingsVm: SettingsViewModel = viewModel(factory = viewModelFactory)
                    MoreSubScreenContainer(
                        title = "Focus Mascots",
                        onBack = { navigateTo(homeStartDest) }
                    ) {
                        MascotStudioScreen(
                            viewModel = mascotVm,
                            userPreferences = userPreferences,
                            onSetShowOnBlocker = { settingsVm.setShowMascotOnBlocker(it) }
                        )
                    }
                }
                AppDestination.WIDGET_STUDIO -> {
                    AdaptiveScreenWrapper {
                        com.drnitz.youcan.widget.WidgetStudioScreen(
                            isConfigActivity = false,
                            onBack = { navigateTo(homeStartDest) }
                        )
                    }
                }
                AppDestination.SETTINGS -> {
                    val settingsVm: SettingsViewModel = viewModel(factory = viewModelFactory)
                    val userPrefs by settingsVm.userPreferences.collectAsStateWithLifecycle()
                    val backupStats by settingsVm.backupStats.collectAsStateWithLifecycle()

                    MoreSubScreenContainer(
                        title = "Settings",
                        onBack = { navigateTo(homeStartDest) }
                    ) {
                        SettingsScreen(
                            userPreferences = userPrefs,
                            backupStats = backupStats,
                            onExportBackup = { stream, cb -> settingsVm.exportBackup(stream, cb) },
                            onImportBackup = { stream, cb -> settingsVm.importBackup(stream, cb) },
                            onUpdateDurations = { f, sb, lb, c -> settingsVm.updateTimerDurations(f, sb, lb, c) },
                            onUpdateDailyGoal = { g -> settingsVm.updateDailyGoal(g) },
                            onUpdateBackground = { bg, uri, blur, dim -> settingsVm.updateBackground(bg, uri, blur, dim) },
                            onSelectLiveWallpaper = { presetId -> settingsVm.selectLiveWallpaper(presetId) },
                            onUpdateAlerts = { sound, vib -> settingsVm.updateAlerts(sound, vib) },
                            onSetFloatingDock = { enabled -> settingsVm.setFloatingDockEnabled(enabled) },
                            onSetIslandPill = { enabled -> settingsVm.setIslandPillEnabled(enabled) },
                            onSetAmoledMode = { enabled -> settingsVm.setAmoledMode(enabled) },
                            onSetReducedMotion = { enabled -> settingsVm.setReducedMotion(enabled) },
                            onSetFocusScreensaver = { enabled -> settingsVm.setFocusScreensaverEnabled(enabled) },
                            onSetClockStyle = { style -> settingsVm.setClockStyle(style) },
                            onSetPomodoroTheme = { theme -> settingsVm.setPomodoroTheme(theme) },
                            onSetThemeStyle = { style -> settingsVm.setThemeStyle(style) },
                            onSetQuoteCategory = { cat -> settingsVm.setQuoteCategory(cat) },
                            onSetDarkMode = { isDark -> settingsVm.setDarkMode(isDark) },
                            onSetNeuralAsrEnabled = { enabled -> settingsVm.setNeuralAsrEnabled(enabled) },
                            onNavigateToWidgetStudio = {
                                navigateTo(AppDestination.WIDGET_STUDIO)
                            },
                            onNavigateToBlocker = {
                                navigateTo(AppDestination.BLOCKER)
                            },
                            onNavigateToMascots = {
                                navigateTo(AppDestination.MASCOTS)
                            },
                            onNavigateToCustomizeWorkspace = {
                                customizeReturnDestName = AppDestination.SETTINGS.name
                                navigateTo(AppDestination.CUSTOMIZE_WORKSPACE)
                            }
                        )
                    }
                }
                AppDestination.CUSTOMIZE_WORKSPACE -> {
                    val settingsVm: SettingsViewModel = viewModel(factory = viewModelFactory)
                    MoreSubScreenContainer(
                        title = "Start Screen & Features",
                        onBack = {
                            val backDest = AppDestination.entries.firstOrNull {
                                it.name == customizeReturnDestName
                            } ?: homeStartDest
                            navigateTo(backDest)
                        }
                    ) {
                        CustomizeWorkspaceScreen(
                            workspace = workspace,
                            onSelectPreset = { preset -> settingsVm.applyWorkspacePreset(preset) },
                            onReorderModules = { order -> settingsVm.setFeatureModuleOrder(order) },
                            onToggleModule = { module, enabled -> settingsVm.setFeatureModuleEnabled(module, enabled) }
                        )
                    }
                }
                AppDestination.MORE -> {
                    AdaptiveScreenWrapper {
                        MoreHubScreen(
                            onSelect = { sub -> navigateTo(sub) }
                        )
                    }
                }
            }
        }
    }

    if (isWideScreen) {
        val barInset by animateDpAsState(
            targetValue = if (isFocusScreensaverActive) 0.dp else SideBarCollapsedWidth,
            animationSpec = tween(240),
            label = "SideBarInset"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Compose navigation chrome before content (with zIndex) so keyboard/TalkBack traversal reaches nav first
            AnimatedVisibility(
                visible = !isFocusScreensaverActive,
                enter = slideInHorizontally { -it } + fadeIn(),
                exit = slideOutHorizontally { -it } + fadeOut(),
                modifier = Modifier.zIndex(2f)
            ) {
                ExpandableSideBar(
                    items = visibleItems,
                    selectedDestination = currentDestination,
                    onDestinationSelected = onSelectNavDest,
                    expanded = sideBarExpanded,
                    onExpandedChange = { sideBarExpanded = it },
                    isFocusTimerRunning = isFocusTimerRunning,
                    focusSecondsRemaining = timerSnapshot.remainingSeconds,
                    pendingTasksCount = pendingTasksCount,
                    onHeaderClick = {
                        navigateTo(homeStartDest)
                        sideBarExpanded = false
                    },
                    onVoiceTap = {
                        initialVoicePushToTalk = false
                        showVoiceActionSheet = true
                    },
                    onVoiceHoldStart = {
                        initialVoicePushToTalk = true
                        showVoiceActionSheet = true
                    },
                    onVoiceHoldEnd = {
                        initialVoicePushToTalk = false
                    },
                    onHubClick = {
                        sideBarExpanded = false
                        showQuickActionSheet = true
                    }
                )
            }

            // Dim only the content area; the bar stays fully interactive above it.
            AnimatedVisibility(
                visible = sideBarExpanded && !isFocusScreensaverActive,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.zIndex(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { sideBarExpanded = false }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = barInset)
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onBackground
                ) {
                    ContentArea()
                }
            }
        }
    } else {
        val showFab = !isFocusScreensaverActive && currentDestination != AppDestination.WIDGET_STUDIO

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Compose floating Hub & Voice bar before content (with zIndex) for predictable focus traversal
            AnimatedVisibility(
                visible = showFab,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(1f)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DynamicHorizonCapsule(
                        onClick = {
                            showQuickActionSheet = true
                        },
                        isFocusTimerRunning = isFocusTimerRunning,
                        focusSecondsRemaining = timerSnapshot.remainingSeconds,
                        focusTotalSeconds = timerSnapshot.totalSeconds,
                        currentStreak = streakData.currentStreak,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(
                            width = 1.2.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .voiceMicGestures(
                                onTap = {
                                    haptic.standardClick()
                                    initialVoicePushToTalk = false
                                    showVoiceActionSheet = true
                                },
                                onHoldStart = {
                                    haptic.heavyClick()
                                    initialVoicePushToTalk = true
                                    showVoiceActionSheet = true
                                },
                                onHoldEnd = {
                                    haptic.lightClick()
                                    initialVoicePushToTalk = false
                                }
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice Capture",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onBackground
                ) {
                    ContentArea()
                }
            }
        }
    }

    if (showQuickActionSheet) {
        QuickActionHubSheet(
            onDismiss = { showQuickActionSheet = false },
            currentDestination = currentDestination,
            onNavigate = { dest ->
                showQuickActionSheet = false
                navigateTo(dest)
            },
            onNavigateWithTasksTab = { dest, tab ->
                showQuickActionSheet = false
                if (tab != null) {
                    activeTasksTab = tab
                }
                navigateTo(dest)
            },
            onOpenCustomize = {
                showQuickActionSheet = false
                customizeReturnDestName = currentDestinationName
                navigateTo(AppDestination.CUSTOMIZE_WORKSPACE)
            },
            workspace = workspace,
            onNewTask = {
                showQuickActionSheet = false
                showQuickAddTaskDialog = true
            },
            onNewCountdown = {
                showQuickActionSheet = false
                showQuickAddCountdownDialog = true
            },
            onNewReminder = {
                showQuickActionSheet = false
                showQuickAddReminderDialog = true
            },
            onInstantFocus = {
                showQuickActionSheet = false
                navigateTo(AppDestination.TIMER)
                FocusTimerService.startTimer(context = context, customDurationMinutes = 25)
            },
            isFocusTimerRunning = isFocusTimerRunning,
            focusSecondsRemaining = timerSnapshot.remainingSeconds,
            pendingTasksCount = pendingTasksCount,
            currentStreak = streakData.currentStreak,
            isDarkMode = isDarkMode,
            onSetDarkMode = { isDark ->
                coroutineScope.launch {
                    app.preferences.setDarkMode(isDark)
                }
            },
            onOpenVoice = {
                initialVoicePushToTalk = false
                showVoiceActionSheet = true
            }
        )
    }

    if (showQuickAddTaskDialog) {
        AddTaskDialog(
            initialDate = LocalDate.now(),
            onConfirm = { task, date, mins, hasRem, remH, remM, priority, estMins, subtasks, startMin, endMin, catLabel ->
                homeVm.addTask(task, date, mins, hasRem, remH, remM, priority, estMins, subtasks, startMin, endMin, catLabel)
                showQuickAddTaskDialog = false
            },
            onDismiss = { showQuickAddTaskDialog = false }
        )
    }

    if (showQuickAddCountdownDialog) {
        AddCountdownDialog(
            onDismiss = { showQuickAddCountdownDialog = false },
            onSave = { title, subject, targetEpochMillis, offsets, dailyTargetMins, phases ->
                homeVm.addCountdown(title, targetEpochMillis, subject, offsets, dailyTargetMins, phases)
                showQuickAddCountdownDialog = false
            }
        )
    }

    if (showQuickAddReminderDialog) {
        val tasksVm: TasksViewModel = viewModel(factory = viewModelFactory)
        AddReminderDialog(
            onDismiss = { showQuickAddReminderDialog = false },
            onSave = { title, hour, minute, daysOfWeek, oneOffDate ->
                tasksVm.addReminder(title, hour, minute, daysOfWeek, oneOffDate)
                showQuickAddReminderDialog = false
            }
        )
    }

    if (showVoiceActionSheet) {
        val tasksVm: TasksViewModel = viewModel(factory = viewModelFactory)
        VoiceActionSheet(
            initialPushToTalk = initialVoicePushToTalk,
            useNeuralAsr = userPreferences.neuralAsrEnabled,
            onSetNeuralAsrEnabled = { enabled ->
                coroutineScope.launch {
                    app.preferences.setNeuralAsrEnabled(enabled)
                }
            },
            onDismiss = {
                initialVoicePushToTalk = false
                showVoiceActionSheet = false
            },
            onSaveCountdown = { title, targetEpochMillis, subject ->
                homeVm.addCountdown(title, targetEpochMillis, subject, listOf(1440, 60))
                android.widget.Toast.makeText(context, "Countdown \"$title\" created!", android.widget.Toast.LENGTH_SHORT).show()
                showVoiceActionSheet = false
            },
            onSaveTask = { title, epochDay, priority, targetMinutes ->
                homeVm.addTask(
                    task = title,
                    date = LocalDate.ofEpochDay(epochDay),
                    targetMinutes = targetMinutes,
                    hasReminder = false,
                    reminderHour = null,
                    reminderMinute = null,
                    priority = TaskPriority.fromString(priority),
                    estimatedMinutes = targetMinutes,
                    subtasks = emptyList()
                )
                android.widget.Toast.makeText(context, "Task \"$title\" created!", android.widget.Toast.LENGTH_SHORT).show()
                showVoiceActionSheet = false
            },
            onSaveReminder = { title, hour, minute, epochDay ->
                tasksVm.addReminder(
                    title = title,
                    hour = hour,
                    minute = minute,
                    daysOfWeek = emptyList(),
                    oneOffDate = LocalDate.ofEpochDay(epochDay)
                )
                android.widget.Toast.makeText(context, "Reminder \"$title\" created!", android.widget.Toast.LENGTH_SHORT).show()
                showVoiceActionSheet = false
            },
            onStartFocus = { subject, minutes ->
                currentDestination = AppDestination.TIMER
                val subj = subject.ifBlank { "General Study" }
                FocusTimerService.startTimer(context = context, subject = subj, customDurationMinutes = minutes)
                android.widget.Toast.makeText(context, "Focus timer started for $minutes mins on $subj!", android.widget.Toast.LENGTH_SHORT).show()
                showVoiceActionSheet = false
            }
        )
    }

    if (!userPreferences.hasCompletedMascotOnboarding && !showOnboardingCreatorSheet) {
        MascotOnboardingDialog(
            onUsePrebuilt = {
                mascotVm.selectMascot(1L)
                mascotVm.completeOnboarding()
            },
            onCreateFromPhoto = {
                showOnboardingCreatorSheet = true
            }
        )
    }

    if (showOnboardingCreatorSheet) {
        MascotCreatorSheet(
            viewModel = mascotVm,
            onDismiss = {
                showOnboardingCreatorSheet = false
            },
            onMascotCreated = {
                showOnboardingCreatorSheet = false
            }
        )
    }
}

@Composable
fun AdaptiveScreenWrapper(
    modifier: Modifier = Modifier,
    maxWidth: Dp? = null,
    content: @Composable () -> Unit
) {
    val widthClass = rememberWindowWidthClass()
    val effectiveMaxWidth = maxWidth ?: if (widthClass == AppWindowWidthClass.EXPANDED) 1040.dp else 860.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = effectiveMaxWidth)
                .fillMaxWidth()
        ) {
            content()
        }
    }
}

@Composable
fun MoreHubScreen(
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val widthClass = rememberWindowWidthClass()
    val bottomClearance = rememberBottomOverlayClearance()
    val columns = when (widthClass) {
        AppWindowWidthClass.COMPACT -> 1
        AppWindowWidthClass.MEDIUM -> 2
        AppWindowWidthClass.EXPANDED -> 3
    }

    val items = listOf(
        Triple(AppDestination.COUNTDOWNS, "Deadlines, exams, and milestone targets", AppIcons.CalendarDays),
        Triple(AppDestination.ANALYTICS, "Weekly trends, distribution, and peak focus hours", AppIcons.ChartColumn),
        Triple(AppDestination.USAGE, "Screen time awareness and distracting apps insight", AppIcons.Smartphone),
        Triple(AppDestination.BLOCKER, "Mindful distraction shield and app blocking over social apps", Icons.Rounded.Security),
        Triple(AppDestination.MASCOTS, "Prebuilt coach or ONNX cartoon mascot from your own photo", Icons.Rounded.Face),
        Triple(AppDestination.WIDGET_STUDIO, "Design live widgets, themes, and home screen pinning", AppIcons.LayoutGrid),
        Triple(AppDestination.SETTINGS, "Timer intervals, theme presets, and offline JSON backup", AppIcons.Settings)
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                Text(
                    text = "Tools & Preferences",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Countdowns, analytics, usage awareness, and application settings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (columns == 1) {
            items(items, key = { it.first.name }) { (dest, desc, icon) ->
                MoreHubToolCard(
                    dest = dest,
                    desc = desc,
                    icon = icon,
                    onSelect = onSelect,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(items.chunked(columns)) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for ((dest, desc, icon) in rowItems) {
                        MoreHubToolCard(
                            dest = dest,
                            desc = desc,
                            icon = icon,
                            onSelect = onSelect,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreHubToolCard(
    dest: AppDestination,
    desc: String,
    icon: ImageVector,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onSelect(dest) },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dest.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreSubScreenContainer(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = actions
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
        ) {
            AdaptiveScreenWrapper {
                content()
            }
        }
    }
}
