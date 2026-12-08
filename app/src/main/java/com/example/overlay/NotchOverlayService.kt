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
import kotlinx.coroutines.flow.combine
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
    private var notchHost: NotchWindowHost<NotchOverlayService>? = null
    private var connectedJob: Job? = null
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
        notchHost = NotchWindowHost(
            context = this,
            windowManager = windowManager,
            owner = this,
            controller = controller,
            windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            BootPrefs.setOverlayEnabled(this, false)
            stopOverlayAndSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundWithType()
        BootPrefs.setOverlayEnabled(this, true)
        observeWhoDrawsNotch()
        observeVolumeOverlayVisibility()
        controller.setOverlayServiceActive(true)
        return START_STICKY
    }

    // Only this service draws the HUD when the accessibility service is off. When it is on, the
    // accessibility service draws it (above system UI), so we stay out of the way. Never inside the app.
    private fun shouldShowFallbackHud(): Boolean =
        controller.uiState.value.volumeStretch.visible &&
            !controller.appInForeground.value &&
            !AexperienceAccessibilityService.isConnected

    // The accessibility service draws the notch when it is on (works on the lock screen).
    // This service only draws it as a fallback, so the two never overlap.
    private fun observeWhoDrawsNotch() {
        if (connectedJob != null) return
        connectedJob = serviceScope.launch {
            AexperienceAccessibilityService.connectedFlow.collect { a11yOn ->
                if (a11yOn) notchHost?.detach() else notchHost?.attach()
            }
        }
    }

    private fun observeVolumeOverlayVisibility() {
        if (volumeObserveJob != null) return
        volumeObserveJob = serviceScope.launch {
            combine(
                controller.uiState.map { it.volumeStretch.visible },
                controller.appInForeground,
                controller.uiState.map { it.hasKeyAccess },
            ) { visible, inApp, _ -> visible && !inApp && !AexperienceAccessibilityService.isConnected }
                .distinctUntilChanged()
                .collect { show ->
                    volumeDetachJob?.cancel()
                    if (show) {
                        attachVolumeStretchOverlayIfNeeded()
                    } else {
                        volumeDetachJob = serviceScope.launch {
                            delay(340L)
                            if (!shouldShowFallbackHud()) {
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
        notchHost?.detach()
        removeVolumeStretchOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        controller.setOverlayServiceActive(false)
        volumeObserveJob?.cancel()
        volumeDetachJob?.cancel()
        connectedJob?.cancel()
        serviceScope.cancel()
        notchHost?.detach()
        removeVolumeStretchOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
