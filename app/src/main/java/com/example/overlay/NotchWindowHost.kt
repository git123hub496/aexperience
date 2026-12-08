package com.example.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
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
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.ui.components.CameraNotchPill
import com.example.ui.components.computeNotchDimensions
import com.example.ui.theme.AexperienceTheme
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

    val isAttached: Boolean get() = overlayContainer != null

    private val resources get() = context.resources
    private val hostContext get() = context

    fun detach() {
        overlayContainer?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayContainer = null
        overlayParams = null
    }

    fun attach() {
        if (overlayContainer != null) return

        val metrics = detectOverlayWindowMetrics()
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

        val container = object : FrameLayout(hostContext) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE &&
                    controller.uiState.value.isNotchExpanded
                ) {
                    controller.collapseNotch()
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
        }

        val composeView = ComposeView(hostContext).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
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
}
