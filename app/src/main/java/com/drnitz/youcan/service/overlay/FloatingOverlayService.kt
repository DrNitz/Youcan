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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
    var isDragging by remember { mutableStateOf(false) }
    var appeared by remember { mutableStateOf(false) }
    val expandedWidth = (LocalConfiguration.current.screenWidthDp - 32).coerceIn(196, 224).dp

    LaunchedEffect(Unit) {
        appeared = true
    }

    val mins = snapshot.remainingSeconds / 60
    val secs = snapshot.remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", mins, secs)
    val isRunning = snapshot.status == TimerStatus.RUNNING
    val progress = if (snapshot.totalSeconds > 0) {
        (snapshot.remainingSeconds.toFloat() / snapshot.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val phaseColor by animateColorAsState(
        targetValue = when {
            !isRunning -> Color(0xFFE2B774)
            snapshot.phase == TimerPhase.FOCUS -> Color(0xFF7EB09B)
            snapshot.phase == TimerPhase.SHORT_BREAK -> Color(0xFF689FB8)
            else -> Color(0xFF9B87BA)
        },
        animationSpec = tween(220),
        label = "dock_phase_color"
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
        label = "dock_scale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(150),
        label = "dock_alpha"
    )

    val dragModifier = if (!isIslandMode) {
        Modifier.pointerInput(Unit) {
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
    } else {
        Modifier
    }

    val surfaceColor = if (isIslandMode) Color(0xF7090B0A) else Color(0xF2151817)
    val borderColor = if (isExpanded || isRunning) {
        phaseColor.copy(alpha = 0.42f)
    } else {
        Color.White.copy(alpha = 0.14f)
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
            .then(dragModifier)
    ) {
        Surface(
            shape = RoundedCornerShape(if (isExpanded) 20.dp else 999.dp),
            color = surfaceColor,
            contentColor = Color.White,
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
                label = "dock_expand"
            ) { expanded ->
                if (!expanded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .clickable { isExpanded = true }
                            .padding(
                                horizontal = if (isIslandMode) 11.dp else 12.dp,
                                vertical = if (isIslandMode) 6.dp else 7.dp
                            )
                    ) {
                        MiniProgressRing(
                            progress = progress,
                            color = phaseColor,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            isPaused = !isRunning,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(if (isIslandMode) 13.dp else 14.dp)
                        )
                        Text(
                            text = timeFormatted,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = if (isIslandMode) 12.5.sp else 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .width(expandedWidth)
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${snapshot.phase.displayName} · ${snapshot.subject}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = phaseColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            OverlayActionCircle(
                                size = 30.dp,
                                backgroundColor = Color.White.copy(alpha = 0.08f),
                                onClick = onOpenApp
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Open YouCan",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            OverlayActionCircle(
                                size = 30.dp,
                                backgroundColor = Color.White.copy(alpha = 0.08f),
                                onClick = { isExpanded = false }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Collapse",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = timeFormatted,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White,
                                modifier = Modifier.clickable(onClick = onOpenApp)
                            )
                            Text(
                                text = if (isRunning) "Running" else "Paused",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }

                        PillProgressTrack(
                            progress = progress,
                            color = phaseColor,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            height = 4.dp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isRunning) Color.White.copy(alpha = 0.14f) else phaseColor)
                                    .clickable(onClick = if (isRunning) onPause else onResume)
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isRunning) Color.White else Color(0xFF151817),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isRunning) "Pause" else "Resume",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = if (isRunning) Color.White else Color(0xFF151817)
                                )
                            }

                            OverlayActionCircle(
                                size = 36.dp,
                                backgroundColor = Color.White.copy(alpha = 0.14f),
                                onClick = onStop,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            OverlayActionCircle(
                                size = 36.dp,
                                backgroundColor = Color.White.copy(alpha = 0.08f),
                                onClick = onClose,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss Dock",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
