package com.example.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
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
import com.example.ui.components.VolumeBezelStretchOverlay
import com.example.ui.theme.AexperienceTheme
import com.example.viewmodel.GeminiPhase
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
 * Intercepts hardware volume keys, hosts the notch window above system UI,
 * and watches for system Google Gemini overlay activity so the notch pulses around the camera.
 */
class AexperienceAccessibilityService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {

    companion object {
        private val _connected = kotlinx.coroutines.flow.MutableStateFlow(false)
        val connectedFlow: kotlinx.coroutines.flow.StateFlow<Boolean> = _connected
        val isConnected: Boolean get() = _connected.value

        private val GEMINI_PACKAGES = setOf(
            "com.google.android.apps.bard",
            "com.google.android.googlequicksearchbox",
        )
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
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) controller.onHardwareVolumeKeyDown(isUp)
            KeyEvent.ACTION_UP -> controller.onHardwareVolumeKeyUp(isUp)
        }
        return true
    }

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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::controller.isInitialized) return
        detectGeminiAssistantState(event)
    }

    private fun detectGeminiAssistantState(event: AccessibilityEvent?) {
        val currentWindows = runCatching { windows.orEmpty() }.getOrDefault(emptyList())
        var assistantWindow: AccessibilityWindowInfo? = null
        var assistantRoot: AccessibilityNodeInfo? = null

        for (win in currentWindows) {
            val root = runCatching { win.root }.getOrNull() ?: continue
            val pkg = root.packageName?.toString().orEmpty()
            if (pkg == packageName || pkg !in GEMINI_PACKAGES) continue

            val title = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                win.title?.toString().orEmpty().lowercase()
            } else {
                ""
            }
            val looksLikeGeminiOverlay = title.contains("gemini") ||
                title.contains("assistant") ||
                title.contains("robin") ||
                title.contains("bard")
            val isSystemOverlayWindow = win.type == AccessibilityWindowInfo.TYPE_SYSTEM ||
                win.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY

            if (pkg == "com.google.android.apps.bard" || isSystemOverlayWindow || looksLikeGeminiOverlay) {
                assistantWindow = win
                assistantRoot = root
                break
            }

            val labels = collectShortNodeLabels(root, maxNodes = 24)
            if (labels.any { it.contains("gemini") || it.contains("assistant") || it.contains("listening") }) {
                assistantWindow = win
                assistantRoot = root
                break
            }
        }

        if (assistantWindow == null) {
            val evtPkg = event?.packageName?.toString().orEmpty()
            val evtCls = event?.className?.toString().orEmpty().lowercase()
            val evtMatch = evtPkg != packageName && evtPkg in GEMINI_PACKAGES && (
                evtCls.contains("robin") ||
                    evtCls.contains("assistant") ||
                    evtCls.contains("opa") ||
                    evtCls.contains("gemini") ||
                    evtCls.contains("bard") ||
                    evtCls.contains("voiceinteraction")
                )
            if (evtMatch) {
                val evtLabels = event?.text
                    ?.mapNotNull { it?.toString()?.trim()?.lowercase() }
                    ?.filter { it.isNotBlank() && it.length <= 48 }
                    .orEmpty()
                val hint = inferPhaseFromLabels(evtLabels)
                controller.updateGeminiWindow(visible = true, hintPhase = hint)
            } else {
                controller.updateGeminiWindow(visible = false, hintPhase = null)
            }
            return
        }

        val labels = if (assistantRoot != null) {
            collectShortNodeLabels(assistantRoot, maxNodes = 36)
        } else {
            emptyList()
        }
        val hintPhase = inferPhaseFromLabels(labels)
        controller.updateGeminiWindow(visible = true, hintPhase = hintPhase)
    }

    private fun inferPhaseFromLabels(lowerLabels: List<String>): GeminiPhase? {
        for (label in lowerLabels) {
            when {
                label == "listening" ||
                    label == "listening..." ||
                    label.startsWith("listening") ||
                    label.contains("speak now") ||
                    label.contains("say something") ||
                    label.contains("stop listening") -> return GeminiPhase.LISTENING
                label == "thinking" ||
                    label == "thinking..." ||
                    label == "just a sec" ||
                    label == "just a sec..." ||
                    label.contains("stop generating") ||
                    label.contains("stop responding") ||
                    label.startsWith("generating") ||
                    label.startsWith("searching") -> return GeminiPhase.RESPONDING
            }
        }
        return null
    }

    private fun collectShortNodeLabels(root: AccessibilityNodeInfo, maxNodes: Int): List<String> {
        val labels = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            val t = node.text?.toString()?.trim()?.lowercase()
            val d = node.contentDescription?.toString()?.trim()?.lowercase()
            if (!t.isNullOrBlank() && t.length <= 48) {
                labels.add(t)
            } else if (!d.isNullOrBlank() && d.length <= 48) {
                labels.add(d)
            }
            val count = node.childCount
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return labels
    }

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
