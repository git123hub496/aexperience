package com.example.overlay

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.DisplayCutoutCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.ui.components.CameraCutoutMetrics
import com.example.ui.components.CameraNotchPill
import com.example.ui.components.NotchEdge
import com.example.ui.components.computeNotchDimensions
import com.example.ui.components.computeNotchTouchSize
import com.example.ui.components.resolveCameraCutoutMetrics
import com.example.ui.theme.AexperienceTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Owns the floating notch window. Used by whichever service is allowed to draw it:
 * the accessibility service (type ACCESSIBILITY_OVERLAY, shows on the lock screen and above
 * system UI) or, as a fallback, the plain overlay service (TYPE_APPLICATION_OVERLAY).
 * Only one host is ever attached at a time, so the notch is never drawn twice.
 */
class NotchWindowHost<T>(
    private val context: Context,
    private val windowManager: WindowManager,
    private val owner: T,
    private val controller: AexperienceController,
    private val windowType: Int,
) where T : LifecycleOwner, T : SavedStateRegistryOwner {

    private var overlayContainer: FrameLayout? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private val metricsState = mutableStateOf<OverlayWindowMetrics?>(null)

    val isAttached: Boolean get() = overlayContainer != null

    private val resources get() = context.resources
    private val hostContext get() = context
    private val displayManager: DisplayManager?
        get() = hostContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

    fun detach() {
        displayListener?.let { listener ->
            displayManager?.unregisterDisplayListener(listener)
        }
        displayListener = null
        overlayContainer?.let { view ->
            ViewCompat.setOnApplyWindowInsetsListener(view, null)
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayContainer = null
        overlayParams = null
        metricsState.value = null
    }

    fun attach() {
        if (overlayContainer != null) return

        val initialMetrics = detectOverlayWindowMetrics(null)
        metricsState.value = initialMetrics
        val initialCutout = initialMetrics.cutout

        val densityPx = resources.displayMetrics.density
        val initialWidthPx = maxOf(
            (initialCutout.widthDp.value * densityPx + 16f * densityPx).roundToInt(),
            (124f * densityPx).roundToInt(),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            when (initialCutout.edge) {
                NotchEdge.TOP -> {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    x = 0
                    y = (initialCutout.topDp.value * densityPx).roundToInt()
                }
                NotchEdge.BOTTOM -> {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    x = 0
                    y = (initialCutout.bottomMarginDp.value * densityPx).roundToInt()
                }
                NotchEdge.LEFT -> {
                    gravity = Gravity.CENTER_VERTICAL or Gravity.START
                    x = (initialCutout.leftDp.value * densityPx).roundToInt()
                    y = 0
                }
                NotchEdge.RIGHT -> {
                    gravity = Gravity.CENTER_VERTICAL or Gravity.END
                    x = (initialCutout.rightMarginDp.value * densityPx).roundToInt()
                    y = 0
                }
            }
            if (initialCutout.edge == NotchEdge.TOP &&
                abs(initialCutout.centerXDp.value - initialMetrics.screenWidthPx / densityPx / 2f) >= 6f
            ) {
                gravity = Gravity.TOP or Gravity.START
                x = ((initialCutout.centerXDp.value * densityPx) - initialWidthPx / 2f).roundToInt()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }

        val container = object : FrameLayout(hostContext) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE &&
                    controller.uiState.value.isNotchExpanded
                ) {
                    controller.collapseNotch()
                }
                return super.dispatchTouchEvent(ev)
            }

            override fun onConfigurationChanged(newConfig: Configuration) {
                super.onConfigurationChanged(newConfig)
                refreshMetrics()
            }
        }.apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
        }

        ViewCompat.setOnApplyWindowInsetsListener(container) { _, insets ->
            refreshMetrics(insets.displayCutout)
            insets
        }

        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                container.post { refreshMetrics() }
            }
        }
        displayListener = listener
        displayManager?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))

        val composeView = ComposeView(hostContext).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                AexperienceTheme {
                    val state by controller.uiState.collectAsStateWithLifecycle()
                    val metrics = metricsState.value ?: initialMetrics
                    val cutout = metrics.cutout
                    val density = LocalDensity.current
                    val screenWidthDp = with(density) { metrics.screenWidthPx.toDp() }
                    val screenHeightDp = with(density) { metrics.screenHeightPx.toDp() }

                    // Foldables: optionally hide the notch while the big inside screen is in use.
                    // Re-checked every time the screen size changes (fold / unfold) or the setting flips.
                    LaunchedEffect(
                        metrics.screenWidthPx,
                        metrics.screenHeightPx,
                        state.config.hideNotchOnInnerScreen,
                    ) {
                        val hide = state.config.hideNotchOnInnerScreen &&
                            controller.isInnerFoldableScreen(
                                metrics.screenWidthPx,
                                metrics.screenHeightPx,
                                resources.displayMetrics.density,
                            )
                        container.visibility = if (hide) View.GONE else View.VISIBLE
                    }

                    val target = computeNotchDimensions(
                        state = state,
                        cutoutWidthDp = cutout.widthDp,
                        cutoutHeightDp = cutout.heightDp,
                        hasHardwareCutout = cutout.hasHardwareCutout,
                        maxScreenWidthDp = screenWidthDp,
                        maxScreenHeightDp = screenHeightDp,
                        edge = cutout.edge,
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

                    val (touchWidth, touchHeight) = computeNotchTouchSize(
                        edge = cutout.edge,
                        isExpanded = state.isNotchExpanded,
                        widthDp = animatedWidth,
                        heightDp = animatedHeight,
                    )

                    val placement = computeWindowPlacement(
                        edge = cutout.edge,
                        cutout = cutout,
                        isExpanded = state.isNotchExpanded,
                        offsetXDp = state.config.notchOffsetXDp.dp,
                        offsetYDp = state.config.notchOffsetYDp.dp,
                        touchWidth = touchWidth,
                        touchHeight = touchHeight,
                        screenWidthDp = screenWidthDp,
                        screenHeightDp = screenHeightDp,
                        density = density,
                    )

                    // Real see-through blur of whatever is behind the notch (Android 12+).
                    val blurWindow = state.config.blurNotch && state.isNotchExpanded
                    LaunchedEffect(blurWindow) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            @Suppress("DEPRECATION")
                            val blurFlag = WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                            if (blurWindow && windowManager.isCrossWindowBlurEnabled) {
                                params.flags = params.flags or blurFlag
                                params.blurBehindRadius = 48
                            } else {
                                params.flags = params.flags and blurFlag.inv()
                                params.blurBehindRadius = 0
                            }
                            runCatching {
                                if (container.isAttachedToWindow) {
                                    windowManager.updateViewLayout(container, params)
                                }
                            }
                        }
                    }

                    val isReplying = state.replyingNotificationId != null && state.isNotchExpanded
                    LaunchedEffect(
                        placement.gravity,
                        placement.xPx,
                        placement.yPx,
                        state.isNotchExpanded,
                        isReplying,
                    ) {
                        params.gravity = placement.gravity
                        params.x = placement.xPx
                        params.y = placement.yPx
                        params.flags = if (isReplying) {
                            (params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv())
                        } else {
                            (params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                        }
                        @Suppress("DEPRECATION")
                        params.softInputMode = if (isReplying) {
                            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                        } else {
                            WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
                        }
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
                        cutoutWidthDp = cutout.widthDp,
                        notchEdge = cutout.edge,
                        onToggleExpand = controller::toggleNotchExpanded,
                        onCollapse = controller::collapseNotch,
                        onTogglePlayPause = controller::togglePlayPause,
                        onNextTrack = controller::nextTrack,
                        onPreviousTrack = controller::previousTrack,
                        onSeekAudio = controller::seekAudio,
                        onDismissNotification = controller::dismissNotification,
                        onRefreshWeather = controller::refreshWeather,
                        onTurnOffFlashlight = controller::turnOffFlashlight,
                        onOpenNavigation = controller::openNavigation,
                        onHideNavigation = controller::hideNavigation,
                        onTriggerNavigationAction = controller::triggerNavigationAction,
                        onTriggerClockAction = controller::triggerClockAction,
                        onOpenClockEntry = controller::openClockEntry,
                        onHideClockEntry = controller::hideClockEntry,
                        onHideCompactItem = controller::hideCompactNotchItem,
                        onCycleNotification = controller::cycleNotification,
                        onStartReply = controller::startReply,
                        onCancelReply = controller::cancelReply,
                        onSendReply = controller::sendNotificationReply,
                        onHideLiveActivity = controller::hideLiveActivity,
                        onOpenLiveActivity = controller::openLiveActivity,
                        onTriggerLiveActivityAction = controller::triggerLiveActivityAction,
                        onDismissHardwareBanner = controller::dismissHardwareBanner,
                        onOpenNotification = controller::openNotification,
                        onTriggerNotificationAction = controller::triggerNotificationAction,
                        onSelectVolumeStream = controller::selectVolumeStream,
                        onSetStreamVolume = controller::setStreamVolumeFraction,
                        onOpenApp = {
                            controller.collapseNotch()
                            val openIntent = Intent(hostContext, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            hostContext.startActivity(openIntent)
                        },
                    )
                }
            }
        }

        container.addView(composeView)
        overlayParams = params
        overlayContainer = container
        runCatching { windowManager.addView(container, params) }
        container.post { refreshMetrics() }
    }

    private fun refreshMetrics(insetsCutout: DisplayCutoutCompat? = null) {
        if (overlayContainer == null) return
        val updated = detectOverlayWindowMetrics(insetsCutout)
        if (updated != metricsState.value) {
            metricsState.value = updated
        }
    }

    private data class WindowPlacement(
        val gravity: Int,
        val xPx: Int,
        val yPx: Int,
    )

    private fun computeWindowPlacement(
        edge: NotchEdge,
        cutout: CameraCutoutMetrics,
        isExpanded: Boolean,
        offsetXDp: androidx.compose.ui.unit.Dp,
        offsetYDp: androidx.compose.ui.unit.Dp,
        touchWidth: androidx.compose.ui.unit.Dp,
        touchHeight: androidx.compose.ui.unit.Dp,
        screenWidthDp: androidx.compose.ui.unit.Dp,
        screenHeightDp: androidx.compose.ui.unit.Dp,
        density: Density,
    ): WindowPlacement {
        val horizCutoutCentered = abs(cutout.centerXDp.value - (screenWidthDp.value / 2f)) < 6f
        val vertCutoutCentered = abs(cutout.centerYDp.value - (screenHeightDp.value / 2f)) < 6f
        return with(density) {
            when (edge) {
                NotchEdge.TOP -> {
                    val topDp = (cutout.topDp - 2.dp + offsetYDp).coerceIn(
                        2.dp,
                        (screenHeightDp - touchHeight - 4.dp).coerceAtLeast(2.dp),
                    )
                    if (isExpanded || horizCutoutCentered) {
                        val maxShift = ((screenWidthDp - touchWidth) / 2f - 8.dp).coerceAtLeast(0.dp)
                        val clampedOffsetX = offsetXDp.coerceIn(-maxShift, maxShift)
                        WindowPlacement(
                            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                            xPx = clampedOffsetX.toPx().roundToInt(),
                            yPx = topDp.toPx().roundToInt(),
                        )
                    } else {
                        val leftDp = (cutout.centerXDp + offsetXDp - touchWidth / 2f).coerceIn(
                            8.dp,
                            (screenWidthDp - touchWidth - 8.dp).coerceAtLeast(8.dp),
                        )
                        WindowPlacement(
                            gravity = Gravity.TOP or Gravity.START,
                            xPx = leftDp.toPx().roundToInt(),
                            yPx = topDp.toPx().roundToInt(),
                        )
                    }
                }
                NotchEdge.BOTTOM -> {
                    val bottomMarginDp = (cutout.bottomMarginDp - 2.dp - offsetYDp).coerceIn(
                        2.dp,
                        (screenHeightDp - touchHeight - 4.dp).coerceAtLeast(2.dp),
                    )
                    if (isExpanded || horizCutoutCentered) {
                        val maxShift = ((screenWidthDp - touchWidth) / 2f - 8.dp).coerceAtLeast(0.dp)
                        val clampedOffsetX = offsetXDp.coerceIn(-maxShift, maxShift)
                        WindowPlacement(
                            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                            xPx = clampedOffsetX.toPx().roundToInt(),
                            yPx = bottomMarginDp.toPx().roundToInt(),
                        )
                    } else {
                        val leftDp = (cutout.centerXDp + offsetXDp - touchWidth / 2f).coerceIn(
                            8.dp,
                            (screenWidthDp - touchWidth - 8.dp).coerceAtLeast(8.dp),
                        )
                        WindowPlacement(
                            gravity = Gravity.BOTTOM or Gravity.START,
                            xPx = leftDp.toPx().roundToInt(),
                            yPx = bottomMarginDp.toPx().roundToInt(),
                        )
                    }
                }
                NotchEdge.LEFT -> {
                    val leftMarginDp = (cutout.leftDp - 2.dp + offsetXDp).coerceIn(
                        2.dp,
                        (screenWidthDp - touchWidth - 8.dp).coerceAtLeast(2.dp),
                    )
                    if (isExpanded || vertCutoutCentered) {
                        val maxShift = ((screenHeightDp - touchHeight) / 2f - 8.dp).coerceAtLeast(0.dp)
                        val clampedOffsetY = offsetYDp.coerceIn(-maxShift, maxShift)
                        WindowPlacement(
                            gravity = Gravity.CENTER_VERTICAL or Gravity.START,
                            xPx = leftMarginDp.toPx().roundToInt(),
                            yPx = clampedOffsetY.toPx().roundToInt(),
                        )
                    } else {
                        val topDp = (cutout.centerYDp + offsetYDp - touchHeight / 2f).coerceIn(
                            8.dp,
                            (screenHeightDp - touchHeight - 8.dp).coerceAtLeast(8.dp),
                        )
                        WindowPlacement(
                            gravity = Gravity.TOP or Gravity.START,
                            xPx = leftMarginDp.toPx().roundToInt(),
                            yPx = topDp.toPx().roundToInt(),
                        )
                    }
                }
                NotchEdge.RIGHT -> {
                    val rightMarginDp = (cutout.rightMarginDp - 2.dp - offsetXDp).coerceIn(
                        2.dp,
                        (screenWidthDp - touchWidth - 8.dp).coerceAtLeast(2.dp),
                    )
                    if (isExpanded || vertCutoutCentered) {
                        val maxShift = ((screenHeightDp - touchHeight) / 2f - 8.dp).coerceAtLeast(0.dp)
                        val clampedOffsetY = offsetYDp.coerceIn(-maxShift, maxShift)
                        WindowPlacement(
                            gravity = Gravity.CENTER_VERTICAL or Gravity.END,
                            xPx = rightMarginDp.toPx().roundToInt(),
                            yPx = clampedOffsetY.toPx().roundToInt(),
                        )
                    } else {
                        val topDp = (cutout.centerYDp + offsetYDp - touchHeight / 2f).coerceIn(
                            8.dp,
                            (screenHeightDp - touchHeight - 8.dp).coerceAtLeast(8.dp),
                        )
                        WindowPlacement(
                            gravity = Gravity.TOP or Gravity.END,
                            xPx = rightMarginDp.toPx().roundToInt(),
                            yPx = topDp.toPx().roundToInt(),
                        )
                    }
                }
            }
        }
    }

    private data class OverlayWindowMetrics(
        val screenWidthPx: Int,
        val screenHeightPx: Int,
        val cutout: CameraCutoutMetrics,
    )

    private fun detectOverlayWindowMetrics(
        insetsCutout: DisplayCutoutCompat?,
    ): OverlayWindowMetrics {
        val densityPx = resources.displayMetrics.density.coerceAtLeast(1f)
        val density = Density(densityPx, resources.configuration.fontScale)
        val rotation = overlayContainer?.display?.rotation
            ?: displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            ?: Surface.ROTATION_0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val winMetrics = windowManager.currentWindowMetrics
            val screenWidth = winMetrics.bounds.width().coerceAtLeast(1)
            val screenHeight = winMetrics.bounds.height().coerceAtLeast(1)
            val platformCutout = winMetrics.windowInsets.displayCutout
            val rootCompatCutout = insetsCutout
                ?: overlayContainer?.let { ViewCompat.getRootWindowInsets(it)?.displayCutout }

            val boundingRects = when {
                platformCutout != null && platformCutout.boundingRects.isNotEmpty() ->
                    platformCutout.boundingRects
                rootCompatCutout != null && rootCompatCutout.boundingRects.isNotEmpty() ->
                    rootCompatCutout.boundingRects
                else -> emptyList()
            }
            val safeTop = platformCutout?.safeInsetTop ?: rootCompatCutout?.safeInsetTop ?: 0
            val safeLeft = platformCutout?.safeInsetLeft ?: rootCompatCutout?.safeInsetLeft ?: 0
            val safeRight = platformCutout?.safeInsetRight ?: rootCompatCutout?.safeInsetRight ?: 0
            val safeBottom = platformCutout?.safeInsetBottom ?: rootCompatCutout?.safeInsetBottom ?: 0

            val resolved = with(density) {
                resolveCameraCutoutMetrics(
                    screenWidthDp = screenWidth.toDp(),
                    screenHeightDp = screenHeight.toDp(),
                    screenWidthPx = screenWidth,
                    screenHeightPx = screenHeight,
                    density = density,
                    rotation = rotation,
                    boundingRects = boundingRects,
                    safeInsetTop = safeTop,
                    safeInsetLeft = safeLeft,
                    safeInsetRight = safeRight,
                    safeInsetBottom = safeBottom,
                )
            }
            return OverlayWindowMetrics(
                screenWidthPx = screenWidth,
                screenHeightPx = screenHeight,
                cutout = resolved,
            )
        }

        val fallbackWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val fallbackHeight = resources.displayMetrics.heightPixels.coerceAtLeast(1)
        val rootCompatCutout = insetsCutout
            ?: overlayContainer?.let { ViewCompat.getRootWindowInsets(it)?.displayCutout }
        val resolved = with(density) {
            resolveCameraCutoutMetrics(
                screenWidthDp = fallbackWidth.toDp(),
                screenHeightDp = fallbackHeight.toDp(),
                screenWidthPx = fallbackWidth,
                screenHeightPx = fallbackHeight,
                density = density,
                rotation = rotation,
                boundingRects = rootCompatCutout?.boundingRects ?: emptyList(),
                safeInsetTop = rootCompatCutout?.safeInsetTop ?: 0,
                safeInsetLeft = rootCompatCutout?.safeInsetLeft ?: 0,
                safeInsetRight = rootCompatCutout?.safeInsetRight ?: 0,
                safeInsetBottom = rootCompatCutout?.safeInsetBottom ?: 0,
            )
        }
        return OverlayWindowMetrics(
            screenWidthPx = fallbackWidth,
            screenHeightPx = fallbackHeight,
            cutout = resolved,
        )
    }
}
