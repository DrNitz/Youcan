package com.drnitz.youcan.ui.blocker

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.drnitz.youcan.core.util.PermissionHelper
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

/**
 * Thread-safe singleton managing the full-screen Focus Shield overlay window.
 */
object BlockOverlayManager {
    private var windowManager: WindowManager? = null
    private var overlayRootView: View? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    @Volatile
    private var isPendingShow = false

    private val _isShowing = MutableStateFlow(false)
    val isShowing: StateFlow<Boolean> = _isShowing.asStateFlow()

    var currentPackage: String? = null
        private set

    var emergencyPassUntilEpochMillis: Long = 0L
        private set

    fun grantEmergencyPass(durationSeconds: Long = 60L) {
        emergencyPassUntilEpochMillis = System.currentTimeMillis() + (durationSeconds * 1000L)
        hide()
    }

    fun isEmergencyPassActive(): Boolean {
        return System.currentTimeMillis() < emergencyPassUntilEpochMillis
    }

    fun show(
        context: Context,
        packageName: String,
        appName: String,
        quoteText: String = "Defeat is not the worst of failures. Not to have tried is the true failure.",
        quoteAuthor: String = "George Edward Woodberry",
        allowEmergencyPass: Boolean = true,
        mascot: com.drnitz.youcan.domain.model.MascotItem? = null
    ) {
        if (!PermissionHelper.hasOverlayPermission(context)) return
        if (isEmergencyPassActive()) return

        // If already showing or pending for this exact package, nothing to do
        if ((_isShowing.value || isPendingShow) && currentPackage == packageName) return
        isPendingShow = true
        currentPackage = packageName

        val appContext = context.applicationContext
        val wm = (appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm

        Handler(Looper.getMainLooper()).post {
            try {
                isPendingShow = false
                hideInternal()

                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val layoutParams = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.CENTER
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }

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
                                context.startActivity(homeIntent)
                            } catch (_: Exception) {}
                            hide()
                            return true
                        }
                        return super.dispatchKeyEvent(event)
                    }
                }
                owner.attach(containerView)

                val composeView = ComposeView(appContext).apply {
                    owner.attach(this)
                    setContent {
                        BlockOverlayScreen(
                            blockedPackage = packageName,
                            blockedAppName = appName,
                            quoteText = quoteText,
                            quoteAuthor = quoteAuthor,
                            allowEmergencyPass = allowEmergencyPass,
                            mascot = mascot,
                            onEmergencyPassGranted = {
                                grantEmergencyPass()
                            },
                            onDismissOverlay = {
                                hide()
                            }
                        )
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
                currentPackage = packageName
                _isShowing.value = true
            } catch (e: Exception) {
                isPendingShow = false
                currentPackage = null
                _isShowing.value = false
                android.util.Log.e("BlockOverlayManager", "Failed to show block overlay", e)
            }
        }
    }

    fun hide() {
        isPendingShow = false
        Handler(Looper.getMainLooper()).post {
            hideInternal()
        }
    }

    private fun hideInternal() {
        try {
            isPendingShow = false
            overlayRootView?.let { view ->
                windowManager?.removeViewImmediate(view)
            }
        } catch (_: Exception) {
            // Already removed or detached
        } finally {
            overlayRootView = null
            lifecycleOwner?.destroy()
            lifecycleOwner = null
            currentPackage = null
            _isShowing.value = false
        }
    }
}
