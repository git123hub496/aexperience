package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.ui.components.CameraNotchPill
import com.example.ui.components.VolumeBezelStretchOverlay
import com.example.ui.components.computeNotchDimensions
import com.example.ui.theme.AexperienceTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class NotchOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    companion object {
        const val ACTION_START = "com.example.overlay.ACTION_START"
        const val ACTION_STOP = "com.example.overlay.ACTION_STOP"
        private const val FGS_CHANNEL_ID = "aexperience_overlay_service"
        private const val FGS_NOTIFICATION_ID = 4091
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var controller: AexperienceController
    private var overlayContainer: FrameLayout? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var volumeOverlayView: ComposeView? = null
    private var volumeObserveJob: Job? = null
    private var volumeDetachJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        controller = AexperienceController.getInstance(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundWithType()
        attachOverlayIfNeeded()
        observeVolumeOverlayVisibility()
        controller.setOverlayServiceActive(true)
        return START_STICKY
    }

    private fun observeVolumeOverlayVisibility() {
        if (volumeObserveJob != null) return
        volumeObserveJob = serviceScope.launch {
            controller.uiState
                .map { it.volumeStretch.visible }
                .distinctUntilChanged()
                .collect { visible ->
                    if (visible) {
                        volumeDetachJob?.cancel()
                        attachVolumeStretchOverlayIfNeeded()
                    } else {
                        volumeDetachJob?.cancel()
                        volumeDetachJob = serviceScope.launch {
                            delay(340L)
                            if (!controller.uiState.value.volumeStretch.visible) {
                                removeVolumeStretchOverlay()
                            }
                        }
                    }
                }
        }
    }

    private fun attachVolumeStretchOverlayIfNeeded() {
        if (volumeOverlayView != null || !Settings.canDrawOverlays(this)) return

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            // Keep under Android's untrusted touch opacity limit so touches always pass through cleanly
            alpha = 0.80f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@NotchOverlayService)
            setViewTreeSavedStateRegistryOwner(this@NotchOverlayService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                AexperienceTheme {
                    val state by controller.uiState.collectAsStateWithLifecycle()
                    VolumeBezelStretchOverlay(
                        state = state,
                        onBezelPress = {},
                        onBezelRelease = {},
                        enableEdgeTouchTriggers = false,
                    )
                }
            }
        }

        volumeOverlayView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun removeVolumeStretchOverlay() {
        volumeOverlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        volumeOverlayView = null
    }

    private fun startForegroundWithType() {
        ensureOverlayChannel()
        val notification = buildOverlayNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                FGS_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(FGS_NOTIFICATION_ID, notification)
        }
    }

    private fun attachOverlayIfNeeded() {
        if (overlayContainer != null) return

        val metrics = detectOverlayWindowMetrics()
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = metrics.defaultCenterXPx - (metrics.initialWidthPx / 2)
            y = metrics.topPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }

        val container = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE &&
                    controller.uiState.value.isNotchExpanded
                ) {
                    controller.collapseNotch()
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@NotchOverlayService)
            setViewTreeSavedStateRegistryOwner(this@NotchOverlayService)
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@NotchOverlayService)
            setViewTreeSavedStateRegistryOwner(this@NotchOverlayService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                AexperienceTheme {
                    val state by controller.uiState.collectAsStateWithLifecycle()
                    val density = LocalDensity.current
                    val screenWidthDp = with(density) { metrics.screenWidthPx.toDp() }
                    val cutoutWidthDp = with(density) { metrics.cutoutWidthPx.toDp() }
                    val cutoutHeightDp = with(density) { metrics.cutoutHeightPx.toDp() }
                    val cutoutTopDp = with(density) { metrics.topPx.toDp() }
                    val cutoutCenterXDp = with(density) { metrics.defaultCenterXPx.toDp() }

                    val target = computeNotchDimensions(
                        state = state,
                        cutoutWidthDp = cutoutWidthDp,
                        cutoutHeightDp = cutoutHeightDp,
                        hasHardwareCutout = metrics.hasHardwareCutout,
                        maxScreenWidthDp = screenWidthDp,
                    )

                    val animatedWidth by animateDpAsState(
                        targetValue = target.widthDp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "svc_notch_width",
                    )
                    val animatedHeight by animateDpAsState(
                        targetValue = target.heightDp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "svc_notch_height",
                    )
                    val animatedCorner by animateDpAsState(
                        targetValue = target.cornerDp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "svc_notch_corner",
                    )

                    val touchWidth = if (state.isNotchExpanded) animatedWidth else maxOf(animatedWidth, 124.dp)
                    val desiredCenterX = cutoutCenterXDp + state.config.notchOffsetXDp.dp
                    val leftDp = (desiredCenterX - touchWidth / 2f).coerceIn(
                        8.dp,
                        (screenWidthDp - touchWidth - 8.dp).coerceAtLeast(8.dp),
                    )
                    val topDp = (cutoutTopDp - 2.dp + state.config.notchOffsetYDp.dp).coerceAtLeast(2.dp)
                    val newX = with(density) { leftDp.toPx() }.roundToInt()
                    val newY = with(density) { topDp.toPx() }.roundToInt()

                    LaunchedEffect(newX, newY, state.isNotchExpanded) {
                        params.x = newX
                        params.y = newY
                        runCatching {
                            if (container.isAttachedToWindow) {
                                windowManager.updateViewLayout(container, params)
                            }
                        }
                    }

                    CameraNotchPill(
                        state = state,
                        widthDp = animatedWidth,
                        heightDp = animatedHeight,
                        cornerDp = animatedCorner,
                        cutoutWidthDp = cutoutWidthDp,
                        onToggleExpand = controller::toggleNotchExpanded,
                        onCollapse = controller::collapseNotch,
                        onTogglePlayPause = controller::togglePlayPause,
                        onNextTrack = controller::nextTrack,
                        onPreviousTrack = controller::previousTrack,
                        onSeekAudio = controller::seekAudio,
                        onDismissNotification = controller::dismissNotification,
                        onToggleTimer = controller::toggleTimer,
                        onVolumeAdjust = { up ->
                            controller.onHardwareVolumeKeyDown(up)
                            controller.onHardwareVolumeKeyUp(up)
                        },
                        onOpenApp = {
                            controller.collapseNotch()
                            val openIntent = Intent(this@NotchOverlayService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            startActivity(openIntent)
                        },
                    )
                }
            }
        }

        container.addView(composeView)
        overlayParams = params
        overlayContainer = container
        runCatching { windowManager.addView(container, params) }
    }

    private data class OverlayWindowMetrics(
        val screenWidthPx: Int,
        val defaultCenterXPx: Int,
        val topPx: Int,
        val cutoutWidthPx: Int,
        val cutoutHeightPx: Int,
        val initialWidthPx: Int,
        val hasHardwareCutout: Boolean,
    )

    private fun detectOverlayWindowMetrics(): OverlayWindowMetrics {
        val densityPx = resources.displayMetrics.density
        val fallbackWidth = resources.displayMetrics.widthPixels

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val winMetrics = windowManager.currentWindowMetrics
            val screenWidth = winMetrics.bounds.width().coerceAtLeast(fallbackWidth)
            val cutout = winMetrics.windowInsets.displayCutout
            val topRect = cutout?.boundingRects?.minByOrNull { it.top }
            if (topRect != null && topRect.width() > 0 && topRect.height() > 0) {
                return OverlayWindowMetrics(
                    screenWidthPx = screenWidth,
                    defaultCenterXPx = (topRect.left + topRect.right) / 2,
                    topPx = topRect.top.coerceAtLeast((4f * densityPx).roundToInt()),
                    cutoutWidthPx = topRect.width(),
                    cutoutHeightPx = topRect.height(),
                    initialWidthPx = maxOf(topRect.width() + (16f * densityPx).roundToInt(), (124f * densityPx).roundToInt()),
                    hasHardwareCutout = true,
                )
            }
            return OverlayWindowMetrics(
                screenWidthPx = screenWidth,
                defaultCenterXPx = screenWidth / 2,
                topPx = (10f * densityPx).roundToInt(),
                cutoutWidthPx = (24f * densityPx).roundToInt(),
                cutoutHeightPx = (24f * densityPx).roundToInt(),
                initialWidthPx = (124f * densityPx).roundToInt(),
                hasHardwareCutout = false,
            )
        }

        return OverlayWindowMetrics(
            screenWidthPx = fallbackWidth,
            defaultCenterXPx = fallbackWidth / 2,
            topPx = (10f * densityPx).roundToInt(),
            cutoutWidthPx = (24f * densityPx).roundToInt(),
            cutoutHeightPx = (24f * densityPx).roundToInt(),
            initialWidthPx = (124f * densityPx).roundToInt(),
            hasHardwareCutout = false,
        )
    }

    private fun ensureOverlayChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                FGS_CHANNEL_ID,
                "Aexperience Floating Notch",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps the compact camera notch floating over other apps"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildOverlayNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NotchOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, FGS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_fgs_title))
            .setContentText(getString(R.string.overlay_fgs_body))
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_disable_overlay), stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun stopOverlayAndSelf() {
        controller.setOverlayServiceActive(false)
        removeOverlayView()
        removeVolumeStretchOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun removeOverlayView() {
        overlayContainer?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayContainer = null
        overlayParams = null
    }

    override fun onDestroy() {
        controller.setOverlayServiceActive(false)
        volumeObserveJob?.cancel()
        volumeDetachJob?.cancel()
        serviceScope.cancel()
        removeOverlayView()
        removeVolumeStretchOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
