package com.drnitz.youcan.ui.blocker

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.MiniProgressRing
import com.drnitz.youcan.core.designsystem.components.OverlayActionCircle
import com.drnitz.youcan.core.designsystem.components.PillProgressTrack
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.drnitz.youcan.core.designsystem.YoucanTheme
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.local.entity.BreakPassEntity
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.service.blocker.FloatingAwarenessMode
import com.drnitz.youcan.service.blocker.FloatingAwarenessSnapshot
import com.drnitz.youcan.service.blocker.SocialAwarenessStore
import com.drnitz.youcan.service.blocker.SocialAwarenessTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Dedicated lifecycle host for overlay compose views rendered outside of Activities.
 */
class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val appViewModelStore = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = appViewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun attach(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    fun destroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        appViewModelStore.clear()
    }
}

private data class BlockOverlayUiState(
    val packageName: String,
    val appName: String,
    val quoteText: String,
    val quoteAuthor: String,
    val showQuote: Boolean,
    val allowEmergencyPass: Boolean,
    val emergencyPassMinutes: Int,
    val floatingBreakTimerEnabled: Boolean,
    val isFloatingWindow: Boolean,
    val canGrantCloseGrace: Boolean,
    val mascot: MascotItem?,
    val darkThemeOverride: Boolean?,
    val amoledMode: Boolean,
    val pomodoroTheme: PomodoroTheme,
    val themeStyle: ThemeStyle,
    val reducedMotionOverride: Boolean
)

/**
 * Thread-safe singleton managing the full-screen Focus Shield overlay window.
 * Keeps the window mounted in place across resizes/rotations and synchronizes real display
 * metrics with WindowManager so multi-window or freeform app resizing cannot punch holes.
 */
object BlockOverlayManager {
    private var windowManager: WindowManager? = null
    private var displayManager: DisplayManager? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var overlayRootView: View? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var closeGracePillView: View? = null
    private var closeGraceLifecycleOwner: OverlayLifecycleOwner? = null
    private var awarenessPillView: View? = null
    private var awarenessPillLayoutParams: WindowManager.LayoutParams? = null
    private var awarenessLifecycleOwner: OverlayLifecycleOwner? = null
    private var awarenessDarkThemeOverride: Boolean? = null
    private var awarenessAmoledMode: Boolean = false
    private var awarenessPomodoroTheme: PomodoroTheme = PomodoroTheme.EMBER_INK
    private var awarenessThemeStyle: ThemeStyle = ThemeStyle.CLAYMORPHISM
    private var savedAwarenessX: Int = 24
    private var savedAwarenessY: Int = 140
    private val trackerLock = Any()
    private val socialTracker = SocialAwarenessTracker()
    @OptIn(ExperimentalCoroutinesApi::class)
    private val dbScope = CoroutineScope(Dispatchers.IO.limitedParallelism(1) + SupervisorJob())
    @Volatile
    private var activeBreakAppContext: Context? = null
    @Volatile
    private var activeBreakRecordId: Long? = null
    @Volatile
    private var activeBreakStartedAtMillis: Long = 0L
    @Volatile
    private var activeBreakGrantedSeconds: Int = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var pendingShowState: BlockOverlayUiState? = null

    private val _uiState = MutableStateFlow<BlockOverlayUiState?>(null)

    private val _isShowing = MutableStateFlow(false)
    val isShowing: StateFlow<Boolean> = _isShowing.asStateFlow()

    @Volatile
    var currentPackage: String? = null
        private set

    @Volatile
    var shownAtEpochMillis: Long = 0L
        private set

    @Volatile
    var lastExplicitDismissEpochMillis: Long = 0L
        private set

    @Volatile
    var lastExplicitDismissPackage: String? = null
        private set

    @Volatile
    var closeGracePackage: String? = null
        private set

    @Volatile
    var closeGraceStartedAtMillis: Long = 0L
        private set

    @Volatile
    var closeGraceUntilMillis: Long = 0L
        private set

    @Volatile
    private var closeGraceCooldownUntilMillis: Long = 0L

    @Volatile
    var emergencyPassUntilEpochMillis: Long = 0L
        private set

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun grantEmergencyPass(
        durationSeconds: Long = 60L,
        appContext: Context? = null,
        packageName: String? = currentPackage,
        appName: String? = _uiState.value?.appName,
        showFloatingPill: Boolean = true,
        darkThemeOverride: Boolean? = _uiState.value?.darkThemeOverride,
        amoledMode: Boolean = _uiState.value?.amoledMode ?: false,
        pomodoroTheme: PomodoroTheme = _uiState.value?.pomodoroTheme ?: PomodoroTheme.EMBER_INK,
        themeStyle: ThemeStyle = _uiState.value?.themeStyle ?: ThemeStyle.CLAYMORPHISM
    ) {
        val resolvedPkg = packageName ?: currentPackage ?: ""
        val resolvedName = appName ?: _uiState.value?.appName
            ?: SocialAwarenessTracker.resolveSocialAppLabel(resolvedPkg)
            ?: "Break"
        val safeDuration = durationSeconds.coerceAtLeast(1L)
        val now = System.currentTimeMillis()
        lastExplicitDismissPackage = resolvedPkg.ifBlank { currentPackage }
        lastExplicitDismissEpochMillis = now
        emergencyPassUntilEpochMillis = now + (safeDuration * 1000L)

        val snapshot = synchronized(trackerLock) {
            socialTracker.startBreakPass(
                packageName = resolvedPkg,
                appName = resolvedName,
                durationSeconds = safeDuration.toInt(),
                nowMillis = now
            )
        }
        SocialAwarenessStore.publish(snapshot)

        if (appContext != null) {
            val safeCtx = appContext.applicationContext
            activeBreakAppContext = safeCtx
            activeBreakStartedAtMillis = now
            activeBreakGrantedSeconds = safeDuration.toInt()
            dbScope.launch {
                runCatching {
                    val insertedId = YoucanDatabase.getInstance(safeCtx).breakPassDao().insertBreakPass(
                        BreakPassEntity(
                            packageName = resolvedPkg,
                            appName = resolvedName,
                            startedAtMillis = now,
                            endedAtMillis = now + safeDuration * 1000L,
                            grantedSeconds = safeDuration.toInt(),
                            actualSeconds = safeDuration.toInt(),
                            endedEarly = false
                        )
                    )
                    activeBreakRecordId = insertedId
                }
            }
        }

        if (appContext != null && showFloatingPill && PermissionHelper.hasOverlayPermission(appContext)) {
            awarenessDarkThemeOverride = darkThemeOverride
            awarenessAmoledMode = amoledMode
            awarenessPomodoroTheme = pomodoroTheme
            awarenessThemeStyle = themeStyle
            showOrUpdateAwarenessPill(appContext.applicationContext)
        }
        hide()
    }

    fun cancelEmergencyPass() {
        val now = System.currentTimeMillis()
        emergencyPassUntilEpochMillis = 0L
        val ctx = activeBreakAppContext
        val started = activeBreakStartedAtMillis
        val granted = activeBreakGrantedSeconds
        if (ctx != null && started > 0L && granted > 0) {
            val elapsed = ((now - started) / 1000L).toInt().coerceIn(1, granted)
            dbScope.launch {
                val recordId = activeBreakRecordId
                if (recordId != null) {
                    runCatching {
                        YoucanDatabase.getInstance(ctx).breakPassDao().finalizeBreakPass(
                            id = recordId,
                            endedAtMillis = now,
                            actualSeconds = elapsed,
                            endedEarly = elapsed < granted
                        )
                    }
                }
                activeBreakRecordId = null
            }
        }
        val snapshot = synchronized(trackerLock) {
            socialTracker.endBreakPass(nowMillis = now)
        }
        SocialAwarenessStore.publish(snapshot)
        hideAwarenessPill()
    }

    fun syncForegroundAwareness(
        context: Context,
        foregroundPackage: String?,
        foregroundAppName: String?,
        shouldShowPill: Boolean,
        darkThemeOverride: Boolean?,
        amoledMode: Boolean,
        pomodoroTheme: PomodoroTheme,
        themeStyle: ThemeStyle
    ): FloatingAwarenessSnapshot {
        val now = System.currentTimeMillis()
        val snap = synchronized(trackerLock) {
            socialTracker.updateForegroundApp(
                foregroundPackage = foregroundPackage,
                foregroundAppName = foregroundAppName,
                nowMillis = now
            )
        }
        SocialAwarenessStore.publish(snap)

        val inSelfApp = foregroundPackage == context.packageName
        if (shouldShowPill &&
            !_isShowing.value &&
            !inSelfApp &&
            snap.mode != FloatingAwarenessMode.HIDDEN &&
            PermissionHelper.hasOverlayPermission(context)
        ) {
            awarenessDarkThemeOverride = darkThemeOverride
            awarenessAmoledMode = amoledMode
            awarenessPomodoroTheme = pomodoroTheme
            awarenessThemeStyle = themeStyle
            showOrUpdateAwarenessPill(context.applicationContext)
        } else if (!shouldShowPill || _isShowing.value || inSelfApp || snap.mode == FloatingAwarenessMode.HIDDEN) {
            hideAwarenessPill()
        }
        return snap
    }

    fun hideAwarenessPill() {
        mainHandler.post { removeAwarenessPillInternal() }
    }

    fun dismissByUser() {
        lastExplicitDismissPackage = currentPackage
        lastExplicitDismissEpochMillis = System.currentTimeMillis()
        hide()
    }

    fun isEmergencyPassActive(): Boolean {
        return System.currentTimeMillis() < emergencyPassUntilEpochMillis
    }

    fun canGrantCloseWindowGrace(): Boolean {
        return System.currentTimeMillis() >= closeGraceCooldownUntilMillis
    }

    fun clearExplicitDismissTracking() {
        lastExplicitDismissPackage = null
        lastExplicitDismissEpochMillis = 0L
    }

    fun grantCloseWindowGrace(
        context: Context,
        packageName: String,
        appName: String,
        darkTheme: Boolean,
        amoledMode: Boolean,
        pomodoroTheme: PomodoroTheme,
        durationSeconds: Long = 5L
    ) {
        val now = System.currentTimeMillis()
        if (now < closeGraceCooldownUntilMillis) return

        closeGracePackage = packageName
        closeGraceStartedAtMillis = now
        closeGraceUntilMillis = now + (durationSeconds * 1000L)
        closeGraceCooldownUntilMillis = now + 15_000L
        clearExplicitDismissTracking()
        hide()
        showCloseGracePill(context.applicationContext, appName, durationSeconds.toInt(), darkTheme, amoledMode, pomodoroTheme)
    }

    fun clearCloseWindowGrace() {
        closeGracePackage = null
        closeGraceStartedAtMillis = 0L
        closeGraceUntilMillis = 0L
        mainHandler.post { removeCloseGracePillInternal() }
    }

    fun show(
        context: Context,
        packageName: String,
        appName: String,
        quoteText: String = "",
        quoteAuthor: String = "",
        showQuote: Boolean = true,
        allowEmergencyPass: Boolean = true,
        emergencyPassMinutes: Int = 1,
        floatingBreakTimerEnabled: Boolean = true,
        isFloatingWindow: Boolean = false,
        mascot: MascotItem? = null,
        darkThemeOverride: Boolean? = null,
        amoledMode: Boolean = false,
        pomodoroTheme: PomodoroTheme = PomodoroTheme.EMBER_INK,
        themeStyle: ThemeStyle = ThemeStyle.CLAYMORPHISM,
        reducedMotionOverride: Boolean = false
    ) {
        if (!PermissionHelper.hasOverlayPermission(context)) return
        if (isEmergencyPassActive()) return

        clearCloseWindowGrace()

        val breakMins = emergencyPassMinutes.coerceIn(1, 5)
        val nextState = BlockOverlayUiState(
            packageName = packageName,
            appName = appName,
            quoteText = quoteText,
            quoteAuthor = quoteAuthor,
            showQuote = showQuote,
            allowEmergencyPass = allowEmergencyPass,
            emergencyPassMinutes = breakMins,
            floatingBreakTimerEnabled = floatingBreakTimerEnabled,
            isFloatingWindow = isFloatingWindow,
            canGrantCloseGrace = canGrantCloseWindowGrace(),
            mascot = mascot,
            darkThemeOverride = darkThemeOverride,
            amoledMode = amoledMode,
            pomodoroTheme = pomodoroTheme,
            themeStyle = themeStyle,
            reducedMotionOverride = reducedMotionOverride
        )

        // Short-circuit identical state when already mounted to avoid 150ms handler/relayout churn
        if (_isShowing.value && _uiState.value == nextState && currentPackage == packageName) {
            return
        }

        pendingShowState = nextState
        val appContext = context.applicationContext

        runOnMain {
            val stateToShow = pendingShowState ?: return@runOnMain
            pendingShowState = null

            val wm = windowManager ?: (appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return@runOnMain
            windowManager = wm

            _uiState.value = stateToShow
            currentPackage = stateToShow.packageName

            try {
                // Re-check if already mounted in the meantime
                if (overlayRootView != null) {
                    syncWindowLayout(appContext)
                    _isShowing.value = true
                    return@runOnMain
                }

                val layoutParams = buildFullDisplayLayoutParams(appContext, wm)
                overlayLayoutParams = layoutParams

                val owner = OverlayLifecycleOwner()
                lifecycleOwner = owner

                val containerView = object : FrameLayout(appContext) {
                    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                            try {
                                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                    addCategory(Intent.CATEGORY_HOME)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                appContext.startActivity(homeIntent)
                            } catch (_: Exception) {}
                            dismissByUser()
                            return true
                        }
                        return super.dispatchKeyEvent(event)
                    }

                    override fun onConfigurationChanged(newConfig: Configuration?) {
                        super.onConfigurationChanged(newConfig)
                        syncWindowLayout(appContext)
                    }
                }
                owner.attach(containerView)

                val composeView = ComposeView(appContext).apply {
                    owner.attach(this)
                    setContent {
                        val state by _uiState.collectAsStateWithLifecycle()
                        state?.let { s ->
                            BlockOverlayScreen(
                                blockedPackage = s.packageName,
                                blockedAppName = s.appName,
                                quoteText = s.quoteText,
                                quoteAuthor = s.quoteAuthor,
                                showQuote = s.showQuote,
                                allowEmergencyPass = s.allowEmergencyPass,
                                emergencyPassMinutes = s.emergencyPassMinutes,
                                isFloatingWindow = s.isFloatingWindow,
                                canGrantCloseWindowGrace = s.canGrantCloseGrace,
                                mascot = s.mascot,
                                darkThemeOverride = s.darkThemeOverride,
                                amoledMode = s.amoledMode,
                                pomodoroTheme = s.pomodoroTheme,
                                themeStyle = s.themeStyle,
                                reducedMotionOverride = s.reducedMotionOverride,
                                onRequestCloseFloatingWindow = {
                                    grantCloseWindowGrace(
                                        context = appContext,
                                        packageName = s.packageName,
                                        appName = s.appName,
                                        darkTheme = s.darkThemeOverride ?: true,
                                        amoledMode = s.amoledMode,
                                        pomodoroTheme = s.pomodoroTheme
                                    )
                                },
                                onEmergencyPassGranted = {
                                    grantEmergencyPass(
                                        durationSeconds = s.emergencyPassMinutes * 60L,
                                        appContext = appContext,
                                        packageName = s.packageName,
                                        appName = s.appName,
                                        showFloatingPill = s.floatingBreakTimerEnabled,
                                        darkThemeOverride = s.darkThemeOverride,
                                        amoledMode = s.amoledMode,
                                        pomodoroTheme = s.pomodoroTheme,
                                        themeStyle = s.themeStyle
                                    )
                                },
                                onEmergencyPassWithMinutes = { selectedMinutes ->
                                    val clamped = selectedMinutes.coerceIn(1, 5)
                                    grantEmergencyPass(
                                        durationSeconds = clamped * 60L,
                                        appContext = appContext,
                                        packageName = s.packageName,
                                        appName = s.appName,
                                        showFloatingPill = s.floatingBreakTimerEnabled,
                                        darkThemeOverride = s.darkThemeOverride,
                                        amoledMode = s.amoledMode,
                                        pomodoroTheme = s.pomodoroTheme,
                                        themeStyle = s.themeStyle
                                    )
                                },
                                onDismissOverlay = {
                                    dismissByUser()
                                }
                            )
                        }
                    }
                }

                containerView.addView(
                    composeView,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )

                wm.addView(containerView, layoutParams)
                overlayRootView = containerView
                currentPackage = stateToShow.packageName
                shownAtEpochMillis = System.currentTimeMillis()
                _isShowing.value = true
                registerDisplayListener(appContext)
            } catch (e: Exception) {
                lifecycleOwner?.destroy()
                lifecycleOwner = null
                overlayLayoutParams = null
                currentPackage = null
                _uiState.value = null
                _isShowing.value = false
                android.util.Log.e("BlockOverlayManager", "Failed to show block overlay", e)
            }
        }
    }

    private fun buildFullDisplayLayoutParams(
        appContext: Context,
        wm: WindowManager
    ): WindowManager.LayoutParams {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val (widthPx, heightPx) = resolveDisplaySizePx(appContext, wm)

        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun resolveDisplaySizePx(appContext: Context, wm: WindowManager): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            if (bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val point = Point()
        @Suppress("DEPRECATION")
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            appContext.display
        } else {
            wm.defaultDisplay
        }
        @Suppress("DEPRECATION")
        display?.getRealSize(point)
        return if (point.x > 0 && point.y > 0) {
            point.x to point.y
        } else {
            WindowManager.LayoutParams.MATCH_PARENT to WindowManager.LayoutParams.MATCH_PARENT
        }
    }

    private fun syncWindowLayout(appContext: Context) {
        val view = overlayRootView ?: return
        val wm = windowManager ?: return
        val lp = overlayLayoutParams ?: return
        val (newW, newH) = resolveDisplaySizePx(appContext, wm)
        if (lp.width != newW || lp.height != newH) {
            lp.width = newW
            lp.height = newH
            lp.x = 0
            lp.y = 0
            runCatching { wm.updateViewLayout(view, lp) }
        }
    }

    private fun registerDisplayListener(appContext: Context) {
        unregisterDisplayListener()
        val dm = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                mainHandler.post { syncWindowLayout(appContext) }
            }
        }
        displayManager = dm
        displayListener = listener
        dm.registerDisplayListener(listener, mainHandler)
    }

    private fun unregisterDisplayListener() {
        val listener = displayListener
        if (listener != null) {
            runCatching { displayManager?.unregisterDisplayListener(listener) }
        }
        displayListener = null
        displayManager = null
    }

    private fun showCloseGracePill(
        appContext: Context,
        appName: String,
        durationSeconds: Int,
        darkTheme: Boolean,
        amoledMode: Boolean,
        pomodoroTheme: PomodoroTheme
    ) {
        val wm = windowManager ?: (appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm

        mainHandler.post {
            try {
                removeCloseGracePillInternal()
                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val density = appContext.resources.displayMetrics.density
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = (36f * density).toInt()
                }

                val owner = OverlayLifecycleOwner()
                closeGraceLifecycleOwner = owner

                val pill = ComposeView(appContext).apply {
                    owner.attach(this)
                    setContent {
                        var secsLeft by remember { mutableIntStateOf(durationSeconds) }
                        var visible by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            visible = true
                            while (secsLeft > 0) {
                                delay(1000L)
                                secsLeft--
                            }
                        }
                        val progress = if (durationSeconds > 0) {
                            secsLeft.toFloat() / durationSeconds.toFloat()
                        } else {
                            0f
                        }
                        YoucanTheme(
                            darkTheme = darkTheme,
                            amoled = amoledMode,
                            pomodoroTheme = pomodoroTheme
                        ) {
                            AnimatedVisibility(
                                visible = visible,
                                enter = fadeIn(tween(180)) +
                                    slideInVertically(
                                        initialOffsetY = { it / 2 },
                                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                                    ) +
                                    scaleIn(initialScale = 0.9f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                    shadowElevation = 6.dp
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    ) {
                                        MiniProgressRing(
                                            progress = progress,
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "Tap X to close $appName · ${secsLeft}s",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                wm.addView(pill, lp)
                closeGracePillView = pill
            } catch (_: Exception) {
                removeCloseGracePillInternal()
            }
        }
    }

    private fun showOrUpdateAwarenessPill(appContext: Context) {
        val wm = windowManager ?: (appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm

        mainHandler.post {
            try {
                if (awarenessPillView != null) return@post

                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = savedAwarenessX
                    y = savedAwarenessY
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                awarenessPillLayoutParams = lp

                val owner = OverlayLifecycleOwner()
                awarenessLifecycleOwner = owner

                val pillView = ComposeView(appContext).apply {
                    owner.attach(this)
                    setContent {
                        val snap by SocialAwarenessStore.snapshot.collectAsStateWithLifecycle()
                        val resolvedDark = awarenessDarkThemeOverride ?: isSystemInDarkTheme()
                        YoucanTheme(
                            darkTheme = resolvedDark,
                            amoled = awarenessAmoledMode,
                            pomodoroTheme = awarenessPomodoroTheme,
                            themeStyle = awarenessThemeStyle
                        ) {
                            FloatingAwarenessPillContent(
                                snapshot = snap,
                                onDrag = { dx, dy ->
                                    val params = awarenessPillLayoutParams ?: return@FloatingAwarenessPillContent
                                    params.x += dx.roundToInt()
                                    params.y += dy.roundToInt()
                                    savedAwarenessX = params.x
                                    savedAwarenessY = params.y
                                    runCatching { windowManager?.updateViewLayout(this, params) }
                                },
                                onEndBreak = { cancelEmergencyPass() },
                                onDismissPill = { hideAwarenessPill() }
                            )
                        }
                    }
                }

                wm.addView(pillView, lp)
                awarenessPillView = pillView
            } catch (_: Exception) {
                removeAwarenessPillInternal()
            }
        }
    }

    private fun removeAwarenessPillInternal() {
        try {
            awarenessPillView?.let { view ->
                windowManager?.removeViewImmediate(view)
            }
        } catch (_: Exception) {
        } finally {
            awarenessPillView = null
            awarenessPillLayoutParams = null
            awarenessLifecycleOwner?.destroy()
            awarenessLifecycleOwner = null
        }
    }

    private fun removeCloseGracePillInternal() {
        try {
            closeGracePillView?.let { view ->
                windowManager?.removeViewImmediate(view)
            }
        } catch (_: Exception) {
        } finally {
            closeGracePillView = null
            closeGraceLifecycleOwner?.destroy()
            closeGraceLifecycleOwner = null
        }
    }

    fun hide() {
        pendingShowState = null
        runOnMain {
            hideInternal()
        }
    }

    private fun hideInternal() {
        try {
            pendingShowState = null
            unregisterDisplayListener()
            overlayRootView?.let { view ->
                windowManager?.removeViewImmediate(view)
            }
        } catch (_: Exception) {
            // Already removed or detached
        } finally {
            overlayRootView = null
            overlayLayoutParams = null
            lifecycleOwner?.destroy()
            lifecycleOwner = null
            currentPackage = null
            shownAtEpochMillis = 0L
            _uiState.value = null
            _isShowing.value = false
        }
    }
}

@Composable
private fun FloatingAwarenessPillContent(
    snapshot: FloatingAwarenessSnapshot,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onEndBreak: () -> Unit,
    onDismissPill: () -> Unit
) {
    if (snapshot.mode == FloatingAwarenessMode.HIDDEN) return

    var isExpanded by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var appeared by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val expandedWidth = (LocalConfiguration.current.screenWidthDp - 32).coerceIn(196, 218).dp

    LaunchedEffect(Unit) {
        appeared = true
    }

    LaunchedEffect(snapshot.mode, snapshot.startedAtMillis, snapshot.untilEpochMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val isBreakMode = snapshot.mode == FloatingAwarenessMode.BREAK_COUNTDOWN
    val displaySeconds = if (isBreakMode) {
        snapshot.remainingBreakSeconds(nowMillis)
    } else {
        snapshot.sessionElapsedSeconds(nowMillis)
    }
    val timeFormatted = SocialAwarenessTracker.formatMmSs(displaySeconds)
    val isUrgent = isBreakMode && displaySeconds <= 15

    val ringProgress = if (isBreakMode && snapshot.totalDurationSeconds > 0) {
        (displaySeconds.toFloat() / snapshot.totalDurationSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        ((displaySeconds % 60).toFloat() / 60f).coerceIn(0f, 1f)
    }

    val badgeAccent by animateColorAsState(
        targetValue = when {
            isUrgent -> MaterialTheme.colorScheme.error
            isBreakMode -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.tertiary
        },
        animationSpec = tween(220),
        label = "awareness_accent"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isUrgent) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f)
        },
        animationSpec = tween(220),
        label = "awareness_container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isUrgent) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(220),
        label = "awareness_content"
    )

    val enterScale by animateFloatAsState(
        targetValue = when {
            !appeared -> 0.90f
            isDragging -> 1.03f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "awareness_scale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(150),
        label = "awareness_alpha"
    )

    val borderColor = when {
        isUrgent -> MaterialTheme.colorScheme.error
        isExpanded -> badgeAccent.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    // 4.dp headroom keeps scale lift unclipped; snap() SizeTransform avoids WindowManager relayout thrash.
    Box(
        modifier = Modifier
            .padding(4.dp)
            .graphicsLayer {
                scaleX = enterScale
                scaleY = enterScale
                alpha = enterAlpha
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x, dragAmount.y)
                    }
                )
            }
    ) {
        Surface(
            shape = RoundedCornerShape(if (isExpanded) 18.dp else 999.dp),
            color = containerColor,
            contentColor = contentColor,
            tonalElevation = 4.dp,
            shadowElevation = if (isDragging) 10.dp else 6.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = {
                    (fadeIn(tween(150, easing = FastOutSlowInEasing)) + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = tween(150, easing = FastOutSlowInEasing)
                    )) togetherWith (fadeOut(tween(80)) + scaleOut(targetScale = 0.96f)) using
                        SizeTransform(clip = false) { _, _ -> snap() }
                },
                label = "awareness_pill_expand"
            ) { expanded ->
                if (!expanded) {
                    Row(
                        modifier = Modifier
                            .clickable { isExpanded = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        MiniProgressRing(
                            progress = ringProgress,
                            color = badgeAccent,
                            trackColor = contentColor.copy(alpha = 0.16f),
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = snapshot.shortBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = badgeAccent
                        )
                        Text(
                            text = timeFormatted,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = contentColor
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .width(expandedWidth)
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBreakMode) "Break · ${snapshot.appName}" else "Timer · ${snapshot.appName}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = badgeAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            OverlayActionCircle(
                                size = 30.dp,
                                backgroundColor = contentColor.copy(alpha = 0.08f),
                                onClick = { isExpanded = false }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Collapse",
                                    tint = contentColor.copy(alpha = 0.78f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        val statsLine = if (isBreakMode) {
                            val totalBreakMins = (snapshot.totalBreakSecondsToday + 59) / 60
                            "Pass #${snapshot.breakPassesToday} · ${totalBreakMins}m"
                        } else {
                            val minsToday = snapshot.totalSocialSecondsToday / 60
                            "${snapshot.appOpenCountToday}x · ${minsToday}m"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = timeFormatted,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = contentColor
                            )
                            Text(
                                text = statsLine,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = contentColor.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isBreakMode && snapshot.totalDurationSeconds > 0) {
                            PillProgressTrack(
                                progress = ringProgress,
                                color = badgeAccent,
                                trackColor = contentColor.copy(alpha = 0.16f),
                                height = 4.dp
                            )
                        }

                        if (isBreakMode) {
                            Button(
                                onClick = onEndBreak,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Lock Shield Now",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            Button(
                                onClick = onDismissPill,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                            ) {
                                Text(
                                    text = "Hide Pill",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
