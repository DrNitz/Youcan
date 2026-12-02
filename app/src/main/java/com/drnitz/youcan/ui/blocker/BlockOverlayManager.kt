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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.domain.model.MascotItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    fun grantEmergencyPass(durationSeconds: Long = 60L) {
        lastExplicitDismissPackage = currentPackage
        lastExplicitDismissEpochMillis = System.currentTimeMillis()
        emergencyPassUntilEpochMillis = System.currentTimeMillis() + (durationSeconds * 1000L)
        hide()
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
                                    grantEmergencyPass(durationSeconds = s.emergencyPassMinutes * 60L)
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
                        LaunchedEffect(Unit) {
                            while (secsLeft > 0) {
                                delay(1000L)
                                secsLeft--
                            }
                        }
                        YoucanTheme(
                            darkTheme = darkTheme,
                            amoled = amoledMode,
                            pomodoroTheme = pomodoroTheme
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = "Tap X to close $appName · ${secsLeft}s",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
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
