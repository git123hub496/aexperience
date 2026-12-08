package com.example.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import android.os.Build
import com.example.ui.components.VolumeBezelStretchOverlay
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

/**
 * Two jobs:
 *  1. Grabs the hardware volume keys before Android does, so the stock volume panel never opens.
 *  2. Hosts the volume HUD in an accessibility overlay window, which sits above system UI,
 *     so it replaces the stock panel instead of stacking with it.
 */
class AexperienceAccessibilityService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {

    companion object {
        private val _connected = kotlinx.coroutines.flow.MutableStateFlow(false)
        val connectedFlow: kotlinx.coroutines.flow.StateFlow<Boolean> = _connected
        val isConnected: Boolean get() = _connected.value
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var controller: AexperienceController
    private lateinit var windowManager: WindowManager
    private var notchHost: NotchWindowHost<AexperienceAccessibilityService>? = null
    private var notchJob: Job? = null
    private var hudView: ComposeView? = null
    private var hudObserveJob: Job? = null
    private var hudDetachJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        controller = AexperienceController.getInstance(applicationContext)
        _connected.value = true
        controller.refreshPermissions()
        notchHost = NotchWindowHost(
            context = this,
            windowManager = windowManager,
            owner = this,
            controller = controller,
            windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        )
        observeNotch()
        observeHud()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (!::controller.isInitialized) return false
        val isUp = code == KeyEvent.KEYCODE_VOLUME_UP
        when (event.action) {
            KeyEvent.ACTION_DOWN -> controller.onHardwareVolumeKeyDown(isUp)
            KeyEvent.ACTION_UP -> controller.onHardwareVolumeKeyUp(isUp)
        }
        // Consumed: Android never sees the key, so its own volume panel never appears.
        return true
    }

    // Accessibility overlay windows are allowed on the lock screen and above system UI,
    // so the notch lives here whenever the floating notch is switched on.
    private fun observeNotch() {
        notchJob?.cancel()
        notchJob = serviceScope.launch {
            controller.uiState.map { it.isOverlayActive }.distinctUntilChanged().collect { active ->
                if (active) notchHost?.attach() else notchHost?.detach()
            }
        }
    }

    private fun shouldShowHud(): Boolean =
        controller.uiState.value.volumeStretch.visible && !controller.appInForeground.value

    private fun observeHud() {
        hudObserveJob?.cancel()
        hudObserveJob = serviceScope.launch {
            combine(
                controller.uiState.map { it.volumeStretch.visible },
                controller.appInForeground,
            ) { visible, inApp -> visible && !inApp }
                .distinctUntilChanged()
                .collect { show ->
                    hudDetachJob?.cancel()
                    if (show) {
                        attachHud()
                    } else {
                        hudDetachJob = serviceScope.launch {
                            delay(340L)
                            if (!shouldShowHud()) removeHud()
                        }
                    }
                }
        }
    }

    private fun attachHud() {
        if (hudView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AexperienceAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@AexperienceAccessibilityService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                AexperienceTheme {
                    val state = controller.uiState.collectAsStateWithLifecycle().value
                    VolumeBezelStretchOverlay(
                        state = state,
                        onBezelPress = {},
                        onBezelRelease = {},
                        enableEdgeTouchTriggers = false,
                    )
                }
            }
        }
        hudView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun removeHud() {
        hudView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        hudView = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        _connected.value = false
        hudObserveJob?.cancel()
        hudDetachJob?.cancel()
        notchJob?.cancel()
        serviceScope.cancel()
        notchHost?.detach()
        removeHud()
        if (::controller.isInitialized) controller.refreshPermissions()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        _connected.value = false
        return super.onUnbind(intent)
    }
}
