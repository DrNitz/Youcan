package com.drnitz.youcan.service.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import com.drnitz.youcan.R
import com.drnitz.youcan.YoucanApplication
import com.drnitz.youcan.core.designsystem.YoucanTheme
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.TimerPhase
import com.drnitz.youcan.domain.model.TimerSnapshot
import com.drnitz.youcan.domain.model.TimerStatus
import com.drnitz.youcan.service.timer.FocusTimerService
import com.drnitz.youcan.service.timer.TimerStateManager
import kotlin.math.roundToInt

class FloatingOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val appViewModelStore = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = appViewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var overlayComposeView: ComposeView? = null
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var savedFloatingX = 40
    private var savedFloatingY = 200
    private var lastAppliedIslandMode: Boolean? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isServiceRunning.value = true
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        if (!PermissionHelper.hasOverlayPermission(this)) {
            stopSelf()
            return
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    buildServiceNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, buildServiceNotification())
            }
        } catch (e: Exception) {
            android.util.Log.e("FloatingOverlayService", "Failed to start foreground service", e)
            stopSelf()
            return
        }
        initOverlayWindow()
    }

    private fun initOverlayWindow() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 200
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val app = application as YoucanApplication

        overlayComposeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingOverlayService)
            setViewTreeViewModelStoreOwner(this@FloatingOverlayService)
            setViewTreeSavedStateRegistryOwner(this@FloatingOverlayService)

            setContent {
                val userPrefs by app.preferences.userPreferencesFlow.collectAsStateWithLifecycle(UserPreferences())

                LaunchedEffect(userPrefs.islandPillEnabled) {
                    if (lastAppliedIslandMode == userPrefs.islandPillEnabled) return@LaunchedEffect
                    lastAppliedIslandMode = userPrefs.islandPillEnabled
                    val lp = this@FloatingOverlayService.layoutParams
                    if (userPrefs.islandPillEnabled) {
                        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        lp.x = 0
                        lp.y = 8
                    } else {
                        lp.gravity = Gravity.TOP or Gravity.START
                        lp.x = savedFloatingX
                        lp.y = savedFloatingY
                    }
                    runCatching { windowManager?.updateViewLayout(this@apply, lp) }
                }

                YoucanTheme(
                    darkTheme = userPrefs.isDarkMode ?: isSystemInDarkTheme(),
                    amoled = userPrefs.amoledModeEnabled,
                    pomodoroTheme = userPrefs.pomodoroTheme,
                    themeStyle = userPrefs.themeStyle
                ) {
                    val snapshot by TimerStateManager.snapshot.collectAsStateWithLifecycle()
                    val openApp: () -> Unit = {
                        val intent = Intent(this@FloatingOverlayService, com.drnitz.youcan.MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        this@FloatingOverlayService.startActivity(intent)
                    }

                    FloatingDockContent(
                        snapshot = snapshot,
                        isIslandMode = userPrefs.islandPillEnabled,
                        onDrag = { dx, dy ->
                            if (!userPrefs.islandPillEnabled) {
                                this@FloatingOverlayService.layoutParams.x += dx.roundToInt()
                                this@FloatingOverlayService.layoutParams.y += dy.roundToInt()
                                savedFloatingX = this@FloatingOverlayService.layoutParams.x
                                savedFloatingY = this@FloatingOverlayService.layoutParams.y
                                runCatching {
                                    windowManager?.updateViewLayout(this@apply, this@FloatingOverlayService.layoutParams)
                                }
                            }
                        },
                        onClose = { stopSelf() },
                        onPause = { FocusTimerService.pauseTimer(this@FloatingOverlayService) },
                        onResume = { FocusTimerService.resumeTimer(this@FloatingOverlayService) },
                        onStop = { FocusTimerService.stopTimer(this@FloatingOverlayService) },
                        onOpenApp = openApp
                    )
                }
            }
        }

        try {
            windowManager?.addView(overlayComposeView, layoutParams)
        } catch (e: Exception) {
            android.util.Log.e("FloatingOverlayService", "Failed to attach overlay window", e)
            overlayComposeView = null
            stopSelf()
        }
    }

    private fun buildServiceNotification(): Notification {
        return NotificationCompat.Builder(this, YoucanApplication.CHANNEL_OVERLAY_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Floating Focus Dock Active")
            .setContentText("Overlay controls for your focus session")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    override fun onDestroy() {
        _isServiceRunning.value = false
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        appViewModelStore.clear()

        overlayComposeView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {}
        }
        overlayComposeView = null
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 2002
        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        fun isRunning(): Boolean = _isServiceRunning.value

        fun start(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
            _isServiceRunning.value = false
        }
    }
}

@Composable
fun FloatingDockContent(
    snapshot: TimerSnapshot,
    isIslandMode: Boolean,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onClose: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onOpenApp: () -> Unit = {}
) {
    var isExpanded by remember { mutableStateOf(false) }

    val mins = snapshot.remainingSeconds / 60
    val secs = snapshot.remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", mins, secs)

    val phaseColor = when (snapshot.phase) {
        TimerPhase.FOCUS -> Color(0xFF7EB09B)
        TimerPhase.SHORT_BREAK -> Color(0xFF689FB8)
        TimerPhase.LONG_BREAK -> Color(0xFF9B87BA)
    }

    val containerModifier = if (isIslandMode) {
        Modifier
            .clip(if (isExpanded) RoundedCornerShape(24.dp) else CircleShape)
            .background(Color.Black)
            .padding(horizontal = if (isExpanded) 14.dp else 10.dp, vertical = if (isExpanded) 12.dp else 6.dp)
    } else {
        Modifier
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xE6141A17))
            .padding(8.dp)
    }

    Box(modifier = containerModifier) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "dock_expand"
        ) { expanded ->
            if (!expanded) {
                // Compact pill view (camera cutout punch hole or draggable bubble)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { isExpanded = true }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (snapshot.status == TimerStatus.RUNNING) phaseColor else Color(0xFFE2B774)
                            )
                    )
                    Text(
                        text = timeFormatted,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = Color.White
                    )
                }
            } else {
                // Expanded controls card
                Column(
                    modifier = Modifier.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.width(180.dp)
                    ) {
                        Text(
                            text = snapshot.phase.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = phaseColor
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenApp,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Open YouCan",
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { isExpanded = false },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Collapse",
                                    tint = Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = timeFormatted,
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
                        color = Color.White,
                        modifier = Modifier.clickable(onClick = onOpenApp)
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = snapshot.subject,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (snapshot.status == TimerStatus.RUNNING) {
                            IconButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f))
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        } else {
                            IconButton(
                                onClick = onResume,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(phaseColor)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color(0xFF141A17), modifier = Modifier.size(20.dp))
                            }
                        }

                        IconButton(
                            onClick = onStop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.1f))
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss Dock", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
