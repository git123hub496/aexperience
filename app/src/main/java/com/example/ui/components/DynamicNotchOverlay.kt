package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.PushPin
import com.example.overlay.AexperienceController
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RoundaboutLeft
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.example.R
import com.example.system.PrivacyIndicatorsState
import com.example.system.VolumeStreamKind
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.NotchPureBlack
import com.example.viewmodel.AexperienceUiState
import com.example.viewmodel.ClockActivityType
import com.example.viewmodel.ClockEntry
import com.example.viewmodel.GeminiPhase
import com.example.viewmodel.HardwareBannerKind
import com.example.viewmodel.LiveSystemActivityItem
import com.example.viewmodel.LiveSystemActivityKind
import com.example.viewmodel.NavigationNotchState
import com.example.viewmodel.NavigationTurnDirection
import com.example.viewmodel.NotchNotificationItem
import com.example.viewmodel.NotchNotificationKind
import com.example.weather.WeatherCondition
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PrivacyLocationBlue = Color(0xFF0A84FF)
private val PrivacyCameraGreen = Color(0xFF30D158)
private val PrivacyMicYellow = Color(0xFFFFD60A)
private val GeminiBlue = Color(0xFF4285F4)
private val GeminiViolet = Color(0xFF9B72CB)
private val GeminiRose = Color(0xFFD96570)
private val GeminiCyan = Color(0xFF4ECDC4)
private val RecordCrimson = Color(0xFFFF453A)
private val LowBatteryOrange = Color(0xFFFF6D00)
private val LowBatteryAmber = Color(0xFFFFAB00)
private val LowBatteryYellow = Color(0xFFFFEA00)
private val LowBatteryGradientColors = listOf(LowBatteryOrange, LowBatteryAmber, LowBatteryYellow)
private val LowBatteryGradientBrush = Brush.horizontalGradient(LowBatteryGradientColors)
private val NotchGray = Color(0xFF8E8E93)

/** True while the expanded notch is in frosted (blur) mode, so inner cards turn see-through too. */
private object NotchFrostState {
    var frosted by mutableStateOf(false)
}

private fun cardFill(base: Color): Color =
    if (NotchFrostState.frosted) base.copy(alpha = 0.42f) else base

enum class NotchEdge {
    TOP,
    LEFT,
    RIGHT,
    BOTTOM,
}

data class CameraCutoutMetrics(
    val edge: NotchEdge,
    val centerXDp: Dp,
    val centerYDp: Dp,
    val topDp: Dp,
    val leftDp: Dp,
    val rightMarginDp: Dp,
    val bottomMarginDp: Dp,
    val widthDp: Dp,
    val heightDp: Dp,
    val hasHardwareCutout: Boolean,
)

fun resolveCameraCutoutMetrics(
    screenWidthDp: Dp,
    screenHeightDp: Dp,
    screenWidthPx: Int,
    screenHeightPx: Int,
    density: Density,
    rotation: Int,
    boundingRects: List<Rect>,
    safeInsetTop: Int,
    safeInsetLeft: Int,
    safeInsetRight: Int,
    safeInsetBottom: Int,
): CameraCutoutMetrics {
    val validRects = boundingRects.filter { it.width() > 0 && it.height() > 0 }
    if (validRects.isNotEmpty()) {
        val primaryRect = validRects.maxByOrNull { it.width() * it.height() }!!
        val distTop = primaryRect.top.coerceAtLeast(0)
        val distLeft = primaryRect.left.coerceAtLeast(0)
        val distRight = (screenWidthPx - primaryRect.right).coerceAtLeast(0)
        val distBottom = (screenHeightPx - primaryRect.bottom).coerceAtLeast(0)
        val edge = when {
            safeInsetLeft > 0 && safeInsetTop == 0 && safeInsetBottom == 0 -> NotchEdge.LEFT
            safeInsetRight > 0 && safeInsetTop == 0 && safeInsetBottom == 0 -> NotchEdge.RIGHT
            safeInsetBottom > 0 && safeInsetLeft == 0 && safeInsetRight == 0 -> NotchEdge.BOTTOM
            safeInsetTop > 0 && safeInsetLeft == 0 && safeInsetRight == 0 -> NotchEdge.TOP
            rotation == Surface.ROTATION_90 -> NotchEdge.LEFT
            rotation == Surface.ROTATION_270 -> NotchEdge.RIGHT
            rotation == Surface.ROTATION_180 -> NotchEdge.BOTTOM
            else -> {
                val minDist = minOf(distTop, distLeft, distRight, distBottom)
                when (minDist) {
                    distLeft -> NotchEdge.LEFT
                    distRight -> NotchEdge.RIGHT
                    distBottom -> NotchEdge.BOTTOM
                    else -> NotchEdge.TOP
                }
            }
        }
        val matchingRect = when (edge) {
            NotchEdge.LEFT -> validRects.minByOrNull { it.left } ?: primaryRect
            NotchEdge.RIGHT -> validRects.maxByOrNull { it.right } ?: primaryRect
            NotchEdge.BOTTOM -> validRects.maxByOrNull { it.bottom } ?: primaryRect
            NotchEdge.TOP -> validRects.minByOrNull { it.top } ?: primaryRect
        }
        with(density) {
            val rectLeft = matchingRect.left.toDp()
            val rectRight = matchingRect.right.toDp()
            val rectTop = matchingRect.top.toDp()
            val rectBottom = matchingRect.bottom.toDp()
            val widthDp = (rectRight - rectLeft).coerceAtLeast(20.dp)
            val heightDp = (rectBottom - rectTop).coerceAtLeast(20.dp)
            val centerXDp = ((rectLeft + rectRight) / 2f)
                .coerceIn(20.dp, (screenWidthDp - 20.dp).coerceAtLeast(20.dp))
            val centerYDp = ((rectTop + rectBottom) / 2f)
                .coerceIn(20.dp, (screenHeightDp - 20.dp).coerceAtLeast(20.dp))
            return CameraCutoutMetrics(
                edge = edge,
                centerXDp = centerXDp,
                centerYDp = centerYDp,
                topDp = rectTop.coerceAtLeast(4.dp),
                leftDp = rectLeft.coerceAtLeast(4.dp),
                rightMarginDp = (screenWidthDp - rectRight).coerceAtLeast(4.dp),
                bottomMarginDp = (screenHeightDp - rectBottom).coerceAtLeast(4.dp),
                widthDp = widthDp,
                heightDp = heightDp,
                hasHardwareCutout = true,
            )
        }
    }

    val fallbackEdge = when (rotation) {
        Surface.ROTATION_90 -> NotchEdge.LEFT
        Surface.ROTATION_270 -> NotchEdge.RIGHT
        Surface.ROTATION_180 -> NotchEdge.BOTTOM
        else -> NotchEdge.TOP
    }
    return CameraCutoutMetrics(
        edge = fallbackEdge,
        centerXDp = screenWidthDp / 2f,
        centerYDp = screenHeightDp / 2f,
        topDp = 10.dp,
        leftDp = 10.dp,
        rightMarginDp = 10.dp,
        bottomMarginDp = 10.dp,
        widthDp = 24.dp,
        heightDp = 24.dp,
        hasHardwareCutout = false,
    )
}

@Composable
fun rememberCameraCutoutMetrics(
    screenWidthDp: Dp,
    screenHeightDp: Dp,
): CameraCutoutMetrics {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    var displayTick by remember { mutableIntStateOf(0) }

    DisposableEffect(view, context) {
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            displayTick++
        }
        view.addOnLayoutChangeListener(layoutListener)
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                displayTick++
            }
        }
        displayManager?.registerDisplayListener(displayListener, null)
        onDispose {
            view.removeOnLayoutChangeListener(layoutListener)
            displayManager?.unregisterDisplayListener(displayListener)
        }
    }

    var metrics by remember {
        mutableStateOf(
            CameraCutoutMetrics(
                edge = if (screenWidthDp > screenHeightDp) NotchEdge.LEFT else NotchEdge.TOP,
                centerXDp = screenWidthDp / 2f,
                centerYDp = screenHeightDp / 2f,
                topDp = 10.dp,
                leftDp = 10.dp,
                rightMarginDp = 10.dp,
                bottomMarginDp = 10.dp,
                widthDp = 24.dp,
                heightDp = 24.dp,
                hasHardwareCutout = false,
            ),
        )
    }

    LaunchedEffect(view, screenWidthDp, screenHeightDp, displayTick) {
        val insets = ViewCompat.getRootWindowInsets(view)
        val cutout = insets?.displayCutout
        val rotation = view.display?.rotation
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                Surface.ROTATION_0
            }
        val screenWidthPx = with(density) { screenWidthDp.roundToPx() }
        val screenHeightPx = with(density) { screenHeightDp.roundToPx() }
        metrics = resolveCameraCutoutMetrics(
            screenWidthDp = screenWidthDp,
            screenHeightDp = screenHeightDp,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            density = density,
            rotation = rotation,
            boundingRects = cutout?.boundingRects ?: emptyList(),
            safeInsetTop = cutout?.safeInsetTop ?: 0,
            safeInsetLeft = cutout?.safeInsetLeft ?: 0,
            safeInsetRight = cutout?.safeInsetRight ?: 0,
            safeInsetBottom = cutout?.safeInsetBottom ?: 0,
        )
    }

    return metrics
}

data class NotchTargetDimensions(
    val widthDp: Dp,
    val heightDp: Dp,
    val cornerDp: Dp,
)

fun computeNotchDimensions(
    state: AexperienceUiState,
    cutoutWidthDp: Dp,
    cutoutHeightDp: Dp,
    hasHardwareCutout: Boolean,
    maxScreenWidthDp: Dp,
    maxScreenHeightDp: Dp = 800.dp,
    edge: NotchEdge = NotchEdge.TOP,
): NotchTargetDimensions {
    val config = state.config
    val isSideEdge = edge == NotchEdge.LEFT || edge == NotchEdge.RIGHT

    val idleWidth = if (isSideEdge) {
        if (hasHardwareCutout) {
            (cutoutWidthDp + 6.dp).coerceIn(26.dp, 38.dp)
        } else {
            28.dp
        }
    } else if (hasHardwareCutout) {
        (cutoutWidthDp + 16.dp + config.notchExtraWidthDp.dp).coerceIn(42.dp, 120.dp)
    } else {
        (58.dp + config.notchExtraWidthDp.dp).coerceIn(42.dp, 120.dp)
    }
    val idleHeight = if (isSideEdge) {
        if (hasHardwareCutout) {
            (cutoutHeightDp + 18.dp + config.notchExtraWidthDp.dp).coerceIn(44.dp, 110.dp)
        } else {
            (58.dp + config.notchExtraWidthDp.dp).coerceIn(44.dp, 110.dp)
        }
    } else if (hasHardwareCutout) {
        (cutoutHeightDp + 6.dp).coerceIn(24.dp, 36.dp)
    } else {
        26.dp
    }

    val torchBonus = if (state.flashlight.isOn) 18.dp else 0.dp
    val privacyBonus = (if (state.privacy.anyActive) (state.privacy.activeCount * 16).dp else 0.dp) + torchBonus
    val liveBase = when {
        state.gemini.isActive -> 196.dp + privacyBonus
        state.volumeStretch.visible -> 216.dp
        state.hardwareBanner.visible -> 214.dp + privacyBonus
        state.activeCall != null -> 208.dp + privacyBonus
        state.clock.isActive -> 198.dp + privacyBonus
        state.navigation != null -> 210.dp + privacyBonus
        state.activeLiveSystemActivity != null -> 206.dp + privacyBonus
        state.music.isPlaying -> 214.dp + privacyBonus
        state.activeNotification != null -> 198.dp + privacyBonus
        state.flashlight.isOn -> 182.dp + if (state.privacy.anyActive) (state.privacy.activeCount * 16).dp else 0.dp
        state.isLowBattery -> 178.dp + privacyBonus
        state.privacy.anyActive -> 114.dp + (state.privacy.activeCount * 24).dp
        else -> 158.dp
    }
    val liveWidth = if (isSideEdge) {
        maxOf(if (state.gemini.isActive) 36.dp else 34.dp, idleWidth + 4.dp)
    } else {
        (liveBase + config.notchExtraWidthDp.dp)
            .coerceIn(118.dp, (maxScreenWidthDp - 24.dp).coerceAtLeast(118.dp))
    }
    val liveHeight = if (isSideEdge) {
        (liveBase + config.notchExtraWidthDp.dp)
            .coerceIn(136.dp, (maxScreenHeightDp - 24.dp).coerceAtLeast(136.dp))
    } else {
        maxOf(if (state.gemini.isActive) 34.dp else 32.dp, idleHeight + 4.dp)
    }

    val expandedWidth = if (isSideEdge) {
        (maxScreenWidthDp * 0.54f).coerceIn(260.dp, 364.dp)
    } else {
        (maxScreenWidthDp - 28.dp).coerceIn(248.dp, 344.dp)
    }
    var expandedHeight = if (state.music.currentTrack != null) 254.dp else 104.dp
    if (state.music.currentTrack != null && !state.config.weatherPinned) expandedHeight -= 46.dp
    if (state.isVolumeMixerOpen || state.volumeStretch.visible) expandedHeight += 184.dp
    if (state.flashlight.isOn) expandedHeight += 54.dp
    state.navigation?.let { nav ->
        expandedHeight += if (nav.actions.isNotEmpty()) 96.dp else 68.dp
    }
    if (state.isLowBattery) expandedHeight += 50.dp
    state.notifications.take(3).forEach { notif ->
        val hasFooter = notif.actions.isNotEmpty() || notif.canReply
        expandedHeight += when {
            state.replyingNotificationId == notif.id -> 122.dp
            hasFooter -> 88.dp
            else -> 58.dp
        }
    }
    state.liveActivities.take(2).forEach { act ->
        expandedHeight += if (act.actions.isNotEmpty() || act.kind == LiveSystemActivityKind.DOWNLOAD) 76.dp else 54.dp
    }
    if (state.clock.isActive) {
        state.clock.entries.take(3).forEach { entry ->
            expandedHeight += if (entry.actions.isNotEmpty()) 76.dp else 44.dp
        }
    }
    if (state.privacy.anyActive) expandedHeight += 34.dp
    if (state.gemini.isActive) expandedHeight += 42.dp
    val maxExpandedHeight = (maxScreenHeightDp - 24.dp).coerceIn(180.dp, 600.dp)
    expandedHeight = expandedHeight.coerceAtMost(maxExpandedHeight)

    return when {
        state.isNotchExpanded -> NotchTargetDimensions(expandedWidth, expandedHeight, 28.dp)
        state.hasLiveActivity -> NotchTargetDimensions(liveWidth, liveHeight, 999.dp)
        else -> NotchTargetDimensions(idleWidth, idleHeight, 999.dp)
    }
}

fun computeNotchTouchSize(
    edge: NotchEdge,
    isExpanded: Boolean,
    widthDp: Dp,
    heightDp: Dp,
): Pair<Dp, Dp> {
    if (isExpanded) return widthDp to heightDp
    val isSideEdge = edge == NotchEdge.LEFT || edge == NotchEdge.RIGHT
    return if (isSideEdge) {
        maxOf(widthDp, 64.dp) to maxOf(heightDp, 124.dp)
    } else {
        maxOf(widthDp, 124.dp) to maxOf(heightDp, 64.dp)
    }
}

@Composable
fun DynamicNotchOverlay(
    state: AexperienceUiState,
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeekAudio: (Float) -> Unit,
    onDismissNotification: (Int) -> Unit,
    onRefreshWeather: () -> Unit,
    onTurnOffFlashlight: () -> Unit = {},
    onOpenNavigation: () -> Unit = {},
    onHideNavigation: () -> Unit = {},
    onTriggerNavigationAction: (Int) -> Unit = {},
    onTriggerClockAction: (String, Int) -> Unit,
    onOpenClockEntry: (String) -> Unit = {},
    onHideClockEntry: (String) -> Unit = {},
    onHideCompactItem: () -> Unit = {},
    onCycleNotification: (Int) -> Unit = {},
    onStartReply: (Int) -> Unit = {},
    onCancelReply: () -> Unit = {},
    onSendReply: (Int, String) -> Unit = { _, _ -> },
    onHideLiveActivity: (String) -> Unit = {},
    onOpenLiveActivity: (String) -> Unit = {},
    onTriggerLiveActivityAction: (String, Int) -> Unit = { _, _ -> },
    onDismissHardwareBanner: () -> Unit = {},
    onOpenNotification: (Int) -> Unit = {},
    onTriggerNotificationAction: (Int, Int) -> Unit = { _, _ -> },
    onSelectVolumeStream: (VolumeStreamKind) -> Unit = {},
    onSetStreamVolume: (VolumeStreamKind, Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val cutout = rememberCameraCutoutMetrics(screenWidth, screenHeight)
        val config = state.config
        val target = computeNotchDimensions(
            state = state,
            cutoutWidthDp = cutout.widthDp,
            cutoutHeightDp = cutout.heightDp,
            hasHardwareCutout = cutout.hasHardwareCutout,
            maxScreenWidthDp = screenWidth,
            maxScreenHeightDp = screenHeight,
            edge = cutout.edge,
        )

        val animatedWidth by animateDpAsState(
            targetValue = target.widthDp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "notch_width",
        )
        val animatedHeight by animateDpAsState(
            targetValue = target.heightDp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "notch_height",
        )
        val animatedCorner by animateDpAsState(
            targetValue = target.cornerDp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "notch_corner",
        )

        val isTopOrBottom = cutout.edge == NotchEdge.TOP || cutout.edge == NotchEdge.BOTTOM
        val expandCenterShiftX by animateDpAsState(
            targetValue = if (isTopOrBottom && state.isNotchExpanded) {
                (screenWidth / 2f) - cutout.centerXDp
            } else {
                0.dp
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "notch_expand_shift_x",
        )
        val expandCenterShiftY by animateDpAsState(
            targetValue = if (!isTopOrBottom && state.isNotchExpanded) {
                (screenHeight / 2f) - cutout.centerYDp
            } else {
                0.dp
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "notch_expand_shift_y",
        )

        val (touchWidth, touchHeight) = computeNotchTouchSize(
            edge = cutout.edge,
            isExpanded = state.isNotchExpanded,
            widthDp = animatedWidth,
            heightDp = animatedHeight,
        )

        val (clampedLeftDp, clampedTopDp) = when (cutout.edge) {
            NotchEdge.TOP -> {
                val centerX = cutout.centerXDp + expandCenterShiftX + config.notchOffsetXDp.dp
                val left = (centerX - touchWidth / 2f).coerceIn(
                    10.dp,
                    (screenWidth - touchWidth - 10.dp).coerceAtLeast(10.dp),
                )
                val top = (cutout.topDp - 2.dp + config.notchOffsetYDp.dp).coerceIn(
                    4.dp,
                    (screenHeight - touchHeight - 8.dp).coerceAtLeast(4.dp),
                )
                left to top
            }
            NotchEdge.BOTTOM -> {
                val centerX = cutout.centerXDp + expandCenterShiftX + config.notchOffsetXDp.dp
                val left = (centerX - touchWidth / 2f).coerceIn(
                    10.dp,
                    (screenWidth - touchWidth - 10.dp).coerceAtLeast(10.dp),
                )
                val bottomMargin = (cutout.bottomMarginDp - 2.dp - config.notchOffsetYDp.dp)
                    .coerceAtLeast(4.dp)
                val top = (screenHeight - bottomMargin - touchHeight).coerceIn(
                    8.dp,
                    (screenHeight - touchHeight - 4.dp).coerceAtLeast(8.dp),
                )
                left to top
            }
            NotchEdge.LEFT -> {
                val left = (cutout.leftDp - 2.dp + config.notchOffsetXDp.dp).coerceIn(
                    4.dp,
                    (screenWidth - touchWidth - 8.dp).coerceAtLeast(4.dp),
                )
                val centerY = cutout.centerYDp + expandCenterShiftY + config.notchOffsetYDp.dp
                val top = (centerY - touchHeight / 2f).coerceIn(
                    8.dp,
                    (screenHeight - touchHeight - 8.dp).coerceAtLeast(8.dp),
                )
                left to top
            }
            NotchEdge.RIGHT -> {
                val rightMargin = (cutout.rightMarginDp - 2.dp - config.notchOffsetXDp.dp)
                    .coerceAtLeast(4.dp)
                val left = (screenWidth - rightMargin - touchWidth).coerceIn(
                    8.dp,
                    (screenWidth - touchWidth - 4.dp).coerceAtLeast(8.dp),
                )
                val centerY = cutout.centerYDp + expandCenterShiftY + config.notchOffsetYDp.dp
                val top = (centerY - touchHeight / 2f).coerceIn(
                    8.dp,
                    (screenHeight - touchHeight - 8.dp).coerceAtLeast(8.dp),
                )
                left to top
            }
        }

        if (state.isNotchExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCollapse,
                    ),
            )
        }

        val density = LocalDensity.current

        Box(
            modifier = Modifier
                .offset {
                    with(density) {
                        IntOffset(clampedLeftDp.roundToPx(), clampedTopDp.roundToPx())
                    }
                },
        ) {
            CameraNotchPill(
                state = state,
                widthDp = animatedWidth,
                heightDp = animatedHeight,
                cornerDp = animatedCorner,
                cutoutWidthDp = cutout.widthDp,
                notchEdge = cutout.edge,
                onToggleExpand = onToggleExpand,
                onCollapse = onCollapse,
                onTogglePlayPause = onTogglePlayPause,
                onNextTrack = onNextTrack,
                onPreviousTrack = onPreviousTrack,
                onSeekAudio = onSeekAudio,
                onDismissNotification = onDismissNotification,
                onRefreshWeather = onRefreshWeather,
                onTurnOffFlashlight = onTurnOffFlashlight,
                onOpenNavigation = onOpenNavigation,
                onHideNavigation = onHideNavigation,
                onTriggerNavigationAction = onTriggerNavigationAction,
                onTriggerClockAction = onTriggerClockAction,
                onOpenClockEntry = onOpenClockEntry,
                onHideClockEntry = onHideClockEntry,
                onHideCompactItem = onHideCompactItem,
                onCycleNotification = onCycleNotification,
                onStartReply = onStartReply,
                onCancelReply = onCancelReply,
                onSendReply = onSendReply,
                onHideLiveActivity = onHideLiveActivity,
                onOpenLiveActivity = onOpenLiveActivity,
                onTriggerLiveActivityAction = onTriggerLiveActivityAction,
                onDismissHardwareBanner = onDismissHardwareBanner,
                onOpenNotification = onOpenNotification,
                onTriggerNotificationAction = onTriggerNotificationAction,
                onSelectVolumeStream = onSelectVolumeStream,
                onSetStreamVolume = onSetStreamVolume,
            )
        }
    }
}

@Composable
fun CameraNotchPill(
    state: AexperienceUiState,
    widthDp: Dp,
    heightDp: Dp,
    cornerDp: Dp,
    cutoutWidthDp: Dp,
    notchEdge: NotchEdge = NotchEdge.TOP,
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeekAudio: (Float) -> Unit,
    onDismissNotification: (Int) -> Unit,
    onRefreshWeather: () -> Unit,
    onTurnOffFlashlight: () -> Unit = {},
    onOpenNavigation: () -> Unit = {},
    onHideNavigation: () -> Unit = {},
    onTriggerNavigationAction: (Int) -> Unit = {},
    onTriggerClockAction: (String, Int) -> Unit = { _, _ -> },
    onOpenClockEntry: (String) -> Unit = {},
    onHideClockEntry: (String) -> Unit = {},
    onHideCompactItem: () -> Unit = {},
    onCycleNotification: (Int) -> Unit = {},
    onStartReply: (Int) -> Unit = {},
    onCancelReply: () -> Unit = {},
    onSendReply: (Int, String) -> Unit = { _, _ -> },
    onHideLiveActivity: (String) -> Unit = {},
    onOpenLiveActivity: (String) -> Unit = {},
    onTriggerLiveActivityAction: (String, Int) -> Unit = { _, _ -> },
    onDismissHardwareBanner: () -> Unit = {},
    onOpenNotification: (Int) -> Unit = {},
    onTriggerNotificationAction: (Int, Int) -> Unit = { _, _ -> },
    onSelectVolumeStream: (VolumeStreamKind) -> Unit = {},
    onSetStreamVolume: (VolumeStreamKind, Float) -> Unit = { _, _ -> },
    onOpenApp: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // Black by default; when "Blur" is on, the expanded notch turns into frosted glass.
    val frosted = state.config.blurNotch && state.isNotchExpanded
    SideEffect { NotchFrostState.frosted = frosted }
    val pillFill by animateColorAsState(
        targetValue = if (frosted) Color(0xFF14151A).copy(alpha = 0.55f) else NotchPureBlack,
        animationSpec = tween(260),
        label = "notch_pill_fill",
    )
    val haptics = LocalHapticFeedback.current
    val notchShape = RoundedCornerShape(cornerDp)
    val geminiActive = state.gemini.isActive

    val infiniteTransition = rememberInfiniteTransition(label = "gemini_pulse")
    val geminiPulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state.gemini.phase == GeminiPhase.LISTENING) 1400 else 2100,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gemini_phase",
    )
    val geminiBreath by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gemini_breath",
    )

    val activeGlow = when {
        state.privacy.locationActive -> PrivacyLocationBlue.copy(alpha = 0.65f)
        state.privacy.cameraActive -> PrivacyCameraGreen.copy(alpha = 0.65f)
        state.privacy.micActive -> PrivacyMicYellow.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.35f)
    }

    val glowAlpha by animateFloatAsState(
        targetValue = if (state.hasLiveActivity || state.isNotchExpanded) 0.62f else 0.22f,
        animationSpec = tween(320),
        label = "notch_rim_glow",
    )

    val borderBrush = when {
        geminiActive -> {
            val shift = 0.5f + 0.5f * sin(geminiPulsePhase)
            Brush.sweepGradient(
                colors = listOf(
                    GeminiBlue.copy(alpha = geminiBreath),
                    GeminiCyan.copy(alpha = 0.9f),
                    GeminiViolet.copy(alpha = geminiBreath),
                    GeminiRose.copy(alpha = 0.85f + 0.15f * shift),
                    GeminiBlue.copy(alpha = geminiBreath),
                ),
            )
        }
        state.isLowBattery -> {
            val lowColors = LowBatteryGradientColors.map {
                it.copy(alpha = if (state.isNotchExpanded) 0.68f else 0.86f)
            }
            if ((notchEdge == NotchEdge.LEFT || notchEdge == NotchEdge.RIGHT) && !state.isNotchExpanded) {
                Brush.verticalGradient(colors = lowColors)
            } else {
                Brush.horizontalGradient(colors = lowColors)
            }
        }
        else -> {
            Brush.verticalGradient(
                colors = listOf(
                    activeGlow.copy(alpha = glowAlpha),
                    Color.White.copy(alpha = 0.16f),
                    activeGlow.copy(alpha = glowAlpha * 0.55f),
                ),
            )
        }
    }

    val borderWidth = when {
        geminiActive -> (1.6f + geminiBreath * 1.1f).dp
        state.isLowBattery && !state.isNotchExpanded -> 1.25.dp
        else -> 1.dp
    }

    val isSideEdge = notchEdge == NotchEdge.LEFT || notchEdge == NotchEdge.RIGHT
    val (touchWidth, touchHeight) = computeNotchTouchSize(
        edge = notchEdge,
        isExpanded = state.isNotchExpanded,
        widthDp = widthDp,
        heightDp = heightDp,
    )

    val showingNotificationsInCompact = !state.isNotchExpanded &&
        !state.gemini.isActive &&
        !state.volumeStretch.visible &&
        !state.hardwareBanner.visible &&
        state.activeCall == null &&
        state.clock.primary == null &&
        state.navigation == null &&
        state.activeLiveSystemActivity == null &&
        !state.music.isPlaying &&
        state.activeNotification != null
    val canCycleCompactNotifications = showingNotificationsInCompact && state.notifications.size > 1
    val canHideCompact = !state.isNotchExpanded &&
        !state.gemini.isActive &&
        !state.volumeStretch.visible &&
        (state.hardwareBanner.visible ||
            state.activeCall != null ||
            state.clock.primary != null ||
            state.navigation != null ||
            state.activeLiveSystemActivity != null ||
            state.activeNotification != null)

    val compactSwipeThresholdPx = with(LocalDensity.current) { 42.dp.toPx() }
    val compactReleaseThresholdPx = with(LocalDensity.current) { 22.dp.toPx() }
    var compactSwipeOffsetPx by remember(
        state.isNotchExpanded,
        notchEdge,
        state.clock.primary?.key,
        state.navigation?.key,
        state.activeNotification?.id,
        state.activeLiveSystemActivity?.key,
        state.hardwareBanner.id,
    ) {
        mutableFloatStateOf(0f)
    }
    val animatedCompactSwipe by animateFloatAsState(
        targetValue = if (canHideCompact || canCycleCompactNotifications) compactSwipeOffsetPx else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "compact_swipe_axis",
    )

    Box(
        modifier = modifier
            .width(touchWidth)
            .height(touchHeight)
            .pointerInput(
                notchEdge,
                state.isNotchExpanded,
                canCycleCompactNotifications,
                canHideCompact,
                state.clock.primary?.key,
                state.navigation?.key,
                state.activeNotification?.id,
                state.activeLiveSystemActivity?.key,
                state.hardwareBanner.id,
            ) {
                var handledGesture = false
                var totalHorizDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        handledGesture = false
                        totalHorizDrag = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (handledGesture) return@detectHorizontalDragGestures
                        if (isSideEdge) {
                            totalHorizDrag += dragAmount
                            if (!state.isNotchExpanded) {
                                val pulledInward = if (notchEdge == NotchEdge.LEFT) {
                                    totalHorizDrag > 18f
                                } else {
                                    totalHorizDrag < -18f
                                }
                                val pushedOutward = if (notchEdge == NotchEdge.LEFT) {
                                    totalHorizDrag < -18f
                                } else {
                                    totalHorizDrag > 18f
                                }
                                if (pulledInward) {
                                    handledGesture = true
                                    change.consume()
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleExpand()
                                } else if (canHideCompact && pushedOutward) {
                                    handledGesture = true
                                    change.consume()
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (state.hardwareBanner.visible) onDismissHardwareBanner() else onHideCompactItem()
                                }
                            } else {
                                val pushedBack = if (notchEdge == NotchEdge.LEFT) {
                                    totalHorizDrag < -18f
                                } else {
                                    totalHorizDrag > 18f
                                }
                                if (pushedBack) {
                                    handledGesture = true
                                    change.consume()
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCollapse()
                                }
                            }
                            return@detectHorizontalDragGestures
                        }
                        if (!canHideCompact && !canCycleCompactNotifications) return@detectHorizontalDragGestures
                        change.consume()
                        compactSwipeOffsetPx = (compactSwipeOffsetPx + dragAmount)
                            .coerceIn(-compactSwipeThresholdPx * 1.6f, compactSwipeThresholdPx * 1.6f)
                        if (abs(compactSwipeOffsetPx) >= compactSwipeThresholdPx) {
                            handledGesture = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val delta = if (compactSwipeOffsetPx < 0f) 1 else -1
                            compactSwipeOffsetPx = 0f
                            if (canCycleCompactNotifications) {
                                onCycleNotification(delta)
                            } else if (state.hardwareBanner.visible) {
                                onDismissHardwareBanner()
                            } else {
                                onHideCompactItem()
                            }
                        }
                    },
                    onDragEnd = {
                        if (!isSideEdge) {
                            if (!handledGesture && abs(compactSwipeOffsetPx) >= compactReleaseThresholdPx) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val delta = if (compactSwipeOffsetPx < 0f) 1 else -1
                                compactSwipeOffsetPx = 0f
                                if (canCycleCompactNotifications) {
                                    onCycleNotification(delta)
                                } else if (state.hardwareBanner.visible) {
                                    onDismissHardwareBanner()
                                } else {
                                    onHideCompactItem()
                                }
                            } else {
                                compactSwipeOffsetPx = 0f
                            }
                        }
                    },
                    onDragCancel = {
                        if (!isSideEdge) compactSwipeOffsetPx = 0f
                    },
                )
            }
            .pointerInput(
                notchEdge,
                state.isNotchExpanded,
                canCycleCompactNotifications,
                canHideCompact,
                state.clock.primary?.key,
                state.navigation?.key,
                state.activeNotification?.id,
                state.activeLiveSystemActivity?.key,
                state.hardwareBanner.id,
            ) {
                var totalDrag = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDrag = 0f
                        triggered = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (triggered) return@detectVerticalDragGestures
                        if (isSideEdge && !state.isNotchExpanded && (canHideCompact || canCycleCompactNotifications)) {
                            change.consume()
                            compactSwipeOffsetPx = (compactSwipeOffsetPx + dragAmount)
                                .coerceIn(-compactSwipeThresholdPx * 1.6f, compactSwipeThresholdPx * 1.6f)
                            if (abs(compactSwipeOffsetPx) >= compactSwipeThresholdPx) {
                                triggered = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val delta = if (compactSwipeOffsetPx < 0f) 1 else -1
                                compactSwipeOffsetPx = 0f
                                if (canCycleCompactNotifications) {
                                    onCycleNotification(delta)
                                } else if (state.hardwareBanner.visible) {
                                    onDismissHardwareBanner()
                                } else {
                                    onHideCompactItem()
                                }
                            }
                            return@detectVerticalDragGestures
                        }
                        totalDrag += dragAmount
                        if (!state.isNotchExpanded && totalDrag > 18f) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleExpand()
                        } else if (!state.isNotchExpanded && canHideCompact && totalDrag < -18f) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (state.hardwareBanner.visible) onDismissHardwareBanner() else onHideCompactItem()
                        } else if (state.isNotchExpanded && totalDrag < -18f) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCollapse()
                        }
                    },
                    onDragEnd = {
                        if (isSideEdge && !state.isNotchExpanded) {
                            if (!triggered && abs(compactSwipeOffsetPx) >= compactReleaseThresholdPx) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val delta = if (compactSwipeOffsetPx < 0f) 1 else -1
                                compactSwipeOffsetPx = 0f
                                if (canCycleCompactNotifications) {
                                    onCycleNotification(delta)
                                } else if (state.hardwareBanner.visible) {
                                    onDismissHardwareBanner()
                                } else {
                                    onHideCompactItem()
                                }
                            } else {
                                compactSwipeOffsetPx = 0f
                            }
                        }
                    },
                    onDragCancel = {
                        if (isSideEdge) compactSwipeOffsetPx = 0f
                    },
                )
            }
            .clickable(
                enabled = !state.isNotchExpanded,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleExpand()
                },
            )
            .testTag("dynamic_notch_pill"),
        contentAlignment = when (notchEdge) {
            NotchEdge.TOP -> Alignment.TopCenter
            NotchEdge.BOTTOM -> Alignment.BottomCenter
            NotchEdge.LEFT -> Alignment.CenterStart
            NotchEdge.RIGHT -> Alignment.CenterEnd
        },
    ) {
        Box(
            modifier = Modifier
                .width(widthDp)
                .height(heightDp)
                .graphicsLayer {
                    if (isSideEdge) {
                        translationY = animatedCompactSwipe
                    } else {
                        translationX = animatedCompactSwipe
                    }
                }
                .clip(notchShape)
                .background(pillFill)
                .border(
                    width = borderWidth,
                    brush = borderBrush,
                    shape = notchShape,
                ),
        ) {
            AnimatedContent(
                targetState = state.isNotchExpanded,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(130))
                },
                label = "notch_content",
            ) { expanded ->
                if (expanded) {
                    ExpandedNotchContent(
                        state = state,
                        notchEdge = notchEdge,
                        cutoutWidthDp = cutoutWidthDp,
                        geminiBreath = geminiBreath,
                        onTogglePlayPause = onTogglePlayPause,
                        onNextTrack = onNextTrack,
                        onPreviousTrack = onPreviousTrack,
                        onSeekAudio = onSeekAudio,
                        onDismissNotification = onDismissNotification,
                        onRefreshWeather = onRefreshWeather,
                        onTurnOffFlashlight = onTurnOffFlashlight,
                        onOpenNavigation = onOpenNavigation,
                        onHideNavigation = onHideNavigation,
                        onTriggerNavigationAction = onTriggerNavigationAction,
                        onTriggerClockAction = onTriggerClockAction,
                        onOpenClockEntry = onOpenClockEntry,
                        onHideClockEntry = onHideClockEntry,
                        onStartReply = onStartReply,
                        onCancelReply = onCancelReply,
                        onSendReply = onSendReply,
                        onHideLiveActivity = onHideLiveActivity,
                        onOpenLiveActivity = onOpenLiveActivity,
                        onTriggerLiveActivityAction = onTriggerLiveActivityAction,
                        onOpenNotification = onOpenNotification,
                        onTriggerNotificationAction = onTriggerNotificationAction,
                        onSelectVolumeStream = onSelectVolumeStream,
                        onSetStreamVolume = onSetStreamVolume,
                        onOpenApp = onOpenApp,
                    )
                } else {
                    CompactNotchContent(
                        state = state,
                        cutoutWidthDp = cutoutWidthDp,
                        notchEdge = notchEdge,
                        geminiBreath = geminiBreath,
                        geminiPhaseRad = geminiPulsePhase,
                    )
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

@Composable
private fun LowBatteryGradientGlyph(
    levelPercent: Int,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.cd_low_battery)
    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        val w = size.width
        val h = size.height
        val capW = w * 0.11f
        val bodyW = w - capW - w * 0.06f
        val strokePx = (h * 0.14f).coerceAtLeast(1.5f)
        val radius = CornerRadius(h * 0.24f, h * 0.24f)

        drawRoundRect(
            brush = LowBatteryGradientBrush,
            topLeft = Offset(0f, strokePx / 2f),
            size = Size(bodyW, h - strokePx),
            cornerRadius = radius,
            style = Stroke(width = strokePx),
        )
        drawRoundRect(
            brush = LowBatteryGradientBrush,
            topLeft = Offset(bodyW + w * 0.04f, h * 0.28f),
            size = Size(capW, h * 0.44f),
            cornerRadius = CornerRadius(capW / 2f, capW / 2f),
        )
        val fillFrac = (levelPercent.coerceIn(5, 25) / 100f).coerceIn(0.14f, 0.34f)
        val innerPad = strokePx * 1.45f
        val innerW = ((bodyW - innerPad * 2f) * fillFrac).coerceAtLeast(strokePx * 1.4f)
        drawRoundRect(
            brush = LowBatteryGradientBrush,
            topLeft = Offset(innerPad, innerPad),
            size = Size(innerW, (h - innerPad * 2f).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(h * 0.12f, h * 0.12f),
        )
    }
}

@Composable
private fun CompactDownloadProgressRing(
    fraction: Float?,
    isIndeterminate: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.cd_download_progress)
    val spinTransition = rememberInfiniteTransition(label = "download_spin")
    val startAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "download_angle",
    )

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        val strokePx = (size.minDimension * 0.18f).coerceAtLeast(2f)
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)
        drawArc(
            color = Color.White.copy(alpha = 0.20f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        val sweep = if (isIndeterminate || fraction == null) 115f else (fraction * 360f).coerceIn(18f, 360f)
        val start = if (isIndeterminate || fraction == null) startAngle else -90f
        drawArc(
            color = GlacialCyan,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun GeminiSparkleIcon(
    pulse: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rOuter = (minOf(size.width, size.height) * 0.46f) * (0.86f + 0.14f * pulse)
        val rInner = rOuter * 0.28f
        val path = Path().apply {
            moveTo(cx, cy - rOuter)
            quadraticTo(cx + rInner, cy - rInner, cx + rOuter, cy)
            quadraticTo(cx + rInner, cy + rInner, cx, cy + rOuter)
            quadraticTo(cx - rInner, cy + rInner, cx - rOuter, cy)
            quadraticTo(cx - rInner, cy - rInner, cx, cy - rOuter)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(GeminiBlue, GeminiCyan, GeminiViolet),
            ),
        )
    }
}

@Composable
private fun AlbumArt(
    artwork: Bitmap?,
    size: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.75.dp, Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (artwork != null) {
            val image = remember(artwork) { artwork.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = NotchGray,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
private fun CompactPrivacyBadges(
    privacy: PrivacyIndicatorsState,
    isVertical: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        if (privacy.locationActive) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(PrivacyLocationBlue.copy(alpha = 0.24f))
                    .border(0.75.dp, PrivacyLocationBlue.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = stringResource(R.string.cd_privacy_location),
                    tint = PrivacyLocationBlue,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        if (privacy.cameraActive) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(PrivacyCameraGreen.copy(alpha = 0.24f))
                    .border(0.75.dp, PrivacyCameraGreen.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = stringResource(R.string.cd_privacy_camera),
                    tint = PrivacyCameraGreen,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        if (privacy.micActive) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(PrivacyMicYellow.copy(alpha = 0.24f))
                    .border(0.75.dp, PrivacyMicYellow.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.cd_privacy_mic),
                    tint = PrivacyMicYellow,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }

    if (isVertical) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            content()
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun CompactNotchContent(
    state: AexperienceUiState,
    cutoutWidthDp: Dp,
    notchEdge: NotchEdge,
    geminiBreath: Float,
    geminiPhaseRad: Float,
) {
    if (!state.hasLiveActivity) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CameraLensHousing(
                modifier = Modifier.size(width = cutoutWidthDp.coerceIn(18.dp, 28.dp), height = 18.dp),
            )
        }
        return
    }

    val animatedVolumeFraction by animateFloatAsState(
        targetValue = state.volume.fraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "notch_volume_bar",
    )

    when (notchEdge) {
        NotchEdge.LEFT,
        NotchEdge.RIGHT,
        -> {
            val textAngle = if (notchEdge == NotchEdge.LEFT) -90f else 90f
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    CompactPrimaryBadge(
                        state = state,
                        geminiBreath = geminiBreath,
                        isVerticalNotch = true,
                    )
                }
                CameraLensHousing(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .size(18.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    VerticalRotatedSlot(angleDegrees = textAngle) {
                        CompactDetailStatus(
                            state = state,
                            animatedVolumeFraction = animatedVolumeFraction,
                            geminiPhaseRad = geminiPhaseRad,
                        )
                    }
                }
            }
        }
        NotchEdge.TOP,
        NotchEdge.BOTTOM,
        -> {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    CompactPrimaryBadge(
                        state = state,
                        geminiBreath = geminiBreath,
                        isVerticalNotch = false,
                    )
                }
                CameraLensHousing(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = cutoutWidthDp.coerceIn(18.dp, 26.dp), height = 18.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    CompactDetailStatus(
                        state = state,
                        animatedVolumeFraction = animatedVolumeFraction,
                        geminiPhaseRad = geminiPhaseRad,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalRotatedSlot(
    angleDegrees: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.layout { measurable, constraints ->
            val swappedConstraints = constraints.copy(
                minWidth = constraints.minHeight,
                maxWidth = constraints.maxHeight,
                minHeight = constraints.minWidth,
                maxHeight = constraints.maxWidth,
            )
            val placeable = measurable.measure(swappedConstraints)
            layout(placeable.height, placeable.width) {
                placeable.placeWithLayer(
                    x = (placeable.height - placeable.width) / 2,
                    y = (placeable.width - placeable.height) / 2,
                ) {
                    rotationZ = angleDegrees
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun CompactPrimaryBadge(
    state: AexperienceUiState,
    geminiBreath: Float,
    isVerticalNotch: Boolean = false,
) {
    val primaryClock = state.clock.primary
    val activeCall = state.activeCall
    val activeNav = state.navigation
    val activeLive = state.activeLiveSystemActivity
    val banner = state.hardwareBanner
    val activeNotif = state.activeNotification

    when {
                state.gemini.isActive -> {
                    GeminiSparkleIcon(
                        pulse = geminiBreath,
                        modifier = Modifier.size(17.dp),
                    )
                }
                state.volumeStretch.visible -> {
                    if (isVerticalNotch) {
                        Icon(
                            imageVector = volumeStreamIcon(
                                kind = state.volume.activeStream,
                                isMuted = state.volume.currentStep == 0,
                                isLow = state.volume.fraction < 0.5f,
                            ),
                            contentDescription = stringResource(R.string.cd_volume_top_indicator),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = volumeStreamIcon(
                                    kind = state.volume.activeStream,
                                    isMuted = state.volume.currentStep == 0,
                                    isLow = state.volume.fraction < 0.5f,
                                ),
                                contentDescription = stringResource(R.string.cd_volume_top_indicator),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = state.volume.activeStream.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                banner.visible -> {
                    Icon(
                        imageVector = if (banner.kind == HardwareBannerKind.CHARGING) {
                            Icons.Rounded.Bolt
                        } else {
                            Icons.Rounded.Headphones
                        },
                        contentDescription = stringResource(
                            if (banner.kind == HardwareBannerKind.CHARGING) {
                                R.string.cd_charging_alert
                            } else {
                                R.string.cd_bluetooth_alert
                            },
                        ),
                        tint = if (banner.kind == HardwareBannerKind.CHARGING) EmeraldLive else GlacialCyan,
                        modifier = Modifier.size(15.dp),
                    )
                }
                activeCall != null -> {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        tint = EmeraldLive,
                        modifier = Modifier.size(15.dp),
                    )
                }
                primaryClock != null -> {
                    if (state.music.isPlaying) {
                        AlbumArt(artwork = state.music.artwork, size = 20.dp, corner = 6.dp)
                    } else {
                        Icon(
                            imageVector = clockEntryIcon(primaryClock.type),
                            contentDescription = null,
                            tint = if (primaryClock.isRunning) AmberAlert else Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                activeNav != null -> {
                    val navTint = if (activeNav.direction == NavigationTurnDirection.ARRIVE) {
                        EmeraldLive
                    } else {
                        GlacialCyan
                    }
                    Icon(
                        imageVector = navigationTurnIcon(activeNav.direction),
                        contentDescription = stringResource(R.string.cd_navigation_turn),
                        tint = navTint,
                        modifier = Modifier.size(16.dp),
                    )
                }
                activeLive != null -> {
                    when (activeLive.kind) {
                        LiveSystemActivityKind.DOWNLOAD -> {
                            CompactDownloadProgressRing(
                                fraction = activeLive.progressFraction,
                                isIndeterminate = activeLive.isIndeterminate,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        LiveSystemActivityKind.SCREEN_RECORD -> {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = stringResource(R.string.cd_screen_recording),
                                tint = RecordCrimson,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        LiveSystemActivityKind.HOTSPOT -> {
                            Icon(
                                imageVector = Icons.Rounded.WifiTethering,
                                contentDescription = stringResource(R.string.cd_hotspot_active),
                                tint = EmeraldLive,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                state.music.isPlaying -> {
                    AlbumArt(artwork = state.music.artwork, size = 20.dp, corner = 6.dp)
                }
                activeNotif != null -> {
                    Icon(
                        imageVector = if (activeNotif.kind == NotchNotificationKind.CALL) {
                            Icons.Rounded.Call
                        } else {
                            Icons.Rounded.NotificationsActive
                        },
                        contentDescription = null,
                        tint = if (activeNotif.kind == NotchNotificationKind.CALL) EmeraldLive else AmberAlert,
                        modifier = Modifier.size(14.dp),
                    )
                }
                state.flashlight.isOn -> {
                    Icon(
                        imageVector = Icons.Rounded.FlashlightOn,
                        contentDescription = stringResource(R.string.cd_flashlight_on),
                        tint = AmberAlert,
                        modifier = Modifier.size(15.dp),
                    )
                }
                state.isLowBattery -> {
                    LowBatteryGradientGlyph(
                        levelPercent = state.battery.levelPercent,
                        modifier = Modifier.size(width = 20.dp, height = 11.dp),
                    )
                }
                state.privacy.anyActive -> {
                    CompactPrivacyBadges(
                        privacy = state.privacy,
                        isVertical = isVerticalNotch,
                    )
                }
    }
}

@Composable
private fun CompactDetailStatus(
    state: AexperienceUiState,
    animatedVolumeFraction: Float,
    geminiPhaseRad: Float,
) {
    val primaryClock = state.clock.primary
    val activeCall = state.activeCall
    val activeNav = state.navigation
    val activeLive = state.activeLiveSystemActivity
    val banner = state.hardwareBanner
    val activeNotif = state.activeNotification

    when {
                state.gemini.isActive -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val colorShift = 0.5f + 0.5f * cos(geminiPhaseRad)
                        val pulseColor = if (state.gemini.phase == GeminiPhase.LISTENING) {
                            GeminiCyan
                        } else {
                            GeminiViolet.copy(alpha = 0.85f + 0.15f * colorShift)
                        }
                        AudioSpectrumBars(color = pulseColor, active = true)
                        Text(
                            text = state.gemini.statusLabel.ifBlank { "Gemini" },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
                state.volumeStretch.visible -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.24f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedVolumeFraction.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White),
                            )
                        }
                        Text(
                            text = "${state.volume.percent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
                banner.visible -> {
                    val accent = if (banner.kind == HardwareBannerKind.CHARGING) EmeraldLive else GlacialCyan
                    val textLabel = if (banner.kind == HardwareBannerKind.CHARGING) {
                        banner.subtitle
                    } else if (banner.batteryPercent != null) {
                        "${banner.title} ${banner.batteryPercent}%"
                    } else {
                        banner.title
                    }
                    Text(
                        text = textLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                activeCall != null -> {
                    val callDuration = activeCall.formatCallDuration(state.clock.nowEpochMs)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.flashlight.isOn) {
                            CompactTorchBadge()
                        }
                        if (state.privacy.anyActive) {
                            CompactPrivacyBadges(privacy = state.privacy)
                        }
                        Text(
                            text = callDuration ?: activeCall.sender,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldLive,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                primaryClock != null -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.flashlight.isOn) {
                            CompactTorchBadge()
                        }
                        if (state.privacy.anyActive) {
                            CompactPrivacyBadges(privacy = state.privacy)
                        }
                        Text(
                            text = state.clock.formatEntry(primaryClock),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (primaryClock.isRunning) AmberAlert else NotchGray,
                            maxLines = 1,
                        )
                    }
                }
                activeNav != null -> {
                    val navColor = if (activeNav.direction == NavigationTurnDirection.ARRIVE) {
                        EmeraldLive
                    } else {
                        GlacialCyan
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.flashlight.isOn) {
                            CompactTorchBadge()
                        }
                        Text(
                            text = activeNav.distanceText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = navColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                activeLive != null -> {
                    val rightText = when (activeLive.kind) {
                        LiveSystemActivityKind.SCREEN_RECORD ->
                            activeLive.formatElapsed(state.clock.nowEpochMs) ?: "REC"
                        LiveSystemActivityKind.DOWNLOAD -> activeLive.subtitle
                        LiveSystemActivityKind.HOTSPOT -> activeLive.subtitle
                    }
                    val rightColor = when (activeLive.kind) {
                        LiveSystemActivityKind.DOWNLOAD -> GlacialCyan
                        LiveSystemActivityKind.SCREEN_RECORD -> RecordCrimson
                        LiveSystemActivityKind.HOTSPOT -> EmeraldLive
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (state.flashlight.isOn) {
                            CompactTorchBadge()
                        }
                        Text(
                            text = rightText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = rightColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                state.music.isPlaying -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (state.flashlight.isOn) {
                            CompactTorchBadge()
                        }
                        if (state.privacy.anyActive) {
                            CompactPrivacyBadges(privacy = state.privacy)
                        }
                        AudioSpectrumBars(color = Color.White, active = true)
                    }
                }
                activeNotif != null -> {
                    val queueSize = state.notifications.size
                    val currentPos = state.activeNotificationIndex + 1
                    AnimatedContent(
                        targetState = activeNotif.id,
                        transitionSpec = {
                            (slideInHorizontally(tween(180)) { it / 3 } + fadeIn(tween(160))) togetherWith
                                (slideOutHorizontally(tween(140)) { -it / 3 } + fadeOut(tween(120)))
                        },
                        label = "compact_notif_cycle",
                    ) { _ ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (state.flashlight.isOn) {
                                CompactTorchBadge()
                            }
                            if (state.privacy.anyActive) {
                                CompactPrivacyBadges(privacy = state.privacy)
                            }
                            Text(
                                text = activeNotif.sender,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAlert,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (queueSize > 1) {
                                Text(
                                    text = "$currentPos/$queueSize",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NotchGray,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                state.flashlight.isOn -> {
                    Text(
                        text = "Torch",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AmberAlert,
                        maxLines = 1,
                    )
                }
                state.isLowBattery -> {
                    Text(
                        text = "${state.battery.levelPercent}% Low",
                        style = MaterialTheme.typography.labelSmall.copy(
                            brush = LowBatteryGradientBrush,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                    )
                }
                state.privacy.anyActive -> {
                    val label = when {
                        state.privacy.cameraActive -> "Camera"
                        state.privacy.micActive -> "Mic"
                        else -> "Location"
                    }
                    val dotColor = when {
                        state.privacy.cameraActive -> PrivacyCameraGreen
                        state.privacy.micActive -> PrivacyMicYellow
                        else -> PrivacyLocationBlue
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = dotColor,
                        maxLines = 1,
                    )
                }
    }
}

@Composable
private fun CompactTorchBadge() {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(AmberAlert.copy(alpha = 0.22f))
            .border(0.75.dp, AmberAlert.copy(alpha = 0.75f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.FlashlightOn,
            contentDescription = stringResource(R.string.cd_flashlight_on),
            tint = AmberAlert,
            modifier = Modifier.size(11.dp),
        )
    }
}

private fun navigationTurnIcon(direction: NavigationTurnDirection): androidx.compose.ui.graphics.vector.ImageVector {
    return when (direction) {
        NavigationTurnDirection.STRAIGHT -> Icons.Rounded.Straight
        NavigationTurnDirection.LEFT -> Icons.Rounded.TurnLeft
        NavigationTurnDirection.RIGHT -> Icons.Rounded.TurnRight
        NavigationTurnDirection.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
        NavigationTurnDirection.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
        NavigationTurnDirection.SHARP_LEFT -> Icons.Rounded.TurnSharpLeft
        NavigationTurnDirection.SHARP_RIGHT -> Icons.Rounded.TurnSharpRight
        NavigationTurnDirection.UTURN -> Icons.Rounded.UTurnLeft
        NavigationTurnDirection.ROUNDABOUT -> Icons.Rounded.RoundaboutLeft
        NavigationTurnDirection.MERGE -> Icons.Rounded.Merge
        NavigationTurnDirection.ARRIVE -> Icons.Rounded.Flag
    }
}

private fun clockEntryIcon(type: ClockActivityType): androidx.compose.ui.graphics.vector.ImageVector {
    return when (type) {
        ClockActivityType.TIMER -> Icons.Rounded.HourglassBottom
        ClockActivityType.STOPWATCH -> Icons.Rounded.Timer
        ClockActivityType.ALARM -> Icons.Rounded.Alarm
    }
}

private fun volumeStreamIcon(
    kind: VolumeStreamKind,
    isMuted: Boolean = false,
    isLow: Boolean = false,
): androidx.compose.ui.graphics.vector.ImageVector {
    return when (kind) {
        VolumeStreamKind.MEDIA -> when {
            isMuted -> Icons.AutoMirrored.Rounded.VolumeMute
            isLow -> Icons.AutoMirrored.Rounded.VolumeDown
            else -> Icons.AutoMirrored.Rounded.VolumeUp
        }
        VolumeStreamKind.RING -> Icons.Rounded.Notifications
        VolumeStreamKind.NOTIFICATION -> Icons.Rounded.NotificationsActive
        VolumeStreamKind.ALARM -> Icons.Rounded.Alarm
        VolumeStreamKind.CALL -> Icons.Rounded.Call
    }
}

@Composable
private fun ExpandedNotchContent(
    state: AexperienceUiState,
    notchEdge: NotchEdge,
    cutoutWidthDp: Dp,
    geminiBreath: Float,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeekAudio: (Float) -> Unit,
    onDismissNotification: (Int) -> Unit,
    onRefreshWeather: () -> Unit,
    onTurnOffFlashlight: () -> Unit,
    onOpenNavigation: () -> Unit,
    onHideNavigation: () -> Unit,
    onTriggerNavigationAction: (Int) -> Unit,
    onTriggerClockAction: (String, Int) -> Unit,
    onOpenClockEntry: (String) -> Unit,
    onHideClockEntry: (String) -> Unit,
    onStartReply: (Int) -> Unit,
    onCancelReply: () -> Unit,
    onSendReply: (Int, String) -> Unit,
    onHideLiveActivity: (String) -> Unit,
    onOpenLiveActivity: (String) -> Unit,
    onTriggerLiveActivityAction: (String, Int) -> Unit,
    onOpenNotification: (Int) -> Unit,
    onTriggerNotificationAction: (Int, Int) -> Unit,
    onSelectVolumeStream: (VolumeStreamKind) -> Unit,
    onSetStreamVolume: (VolumeStreamKind, Float) -> Unit,
    onOpenApp: (() -> Unit)? = null,
) {
    val music = state.music
    val track = music.currentTrack
    val sideCutoutPad = (cutoutWidthDp + 10.dp).coerceIn(28.dp, 44.dp)
    val startPad = if (notchEdge == NotchEdge.LEFT) sideCutoutPad else 16.dp
    val endPad = if (notchEdge == NotchEdge.RIGHT) sideCutoutPad else 16.dp
    val topPad = if (notchEdge == NotchEdge.TOP) 30.dp else 12.dp
    val bottomPad = if (notchEdge == NotchEdge.BOTTOM) 30.dp else 12.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = startPad, end = endPad, top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.isVolumeMixerOpen || state.volumeStretch.visible) {
            ExpandedVolumeStreamsCard(
                state = state,
                onSelectStream = onSelectVolumeStream,
                onSetStreamVolume = onSetStreamVolume,
            )
        }
        if (state.gemini.isActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardFill(Color(0xFF11131A)))
                    .border(
                        width = 0.9.dp,
                        brush = Brush.horizontalGradient(listOf(GeminiBlue, GeminiViolet, GeminiCyan)),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GeminiSparkleIcon(pulse = geminiBreath, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (state.gemini.phase == GeminiPhase.LISTENING) {
                            "Gemini Listening"
                        } else {
                            "Gemini Responding"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
                AudioSpectrumBars(color = GeminiCyan, active = true)
            }
        }

        if (state.flashlight.isOn) {
            ExpandedFlashlightCard(onTurnOff = onTurnOffFlashlight)
        }

        state.navigation?.let { nav ->
            key("nav_${nav.key}") {
                SwipeToHideCard(onSwipeHide = onHideNavigation) {
                    ExpandedNavigationCard(
                        nav = nav,
                        onOpen = onOpenNavigation,
                        onTriggerAction = onTriggerNavigationAction,
                    )
                }
            }
        }

        if (state.isLowBattery) {
            ExpandedLowBatteryCard(levelPercent = state.battery.levelPercent)
        }

        if (state.privacy.anyActive) {
            ExpandedPrivacyRow(privacy = state.privacy)
        }

        // Integrated notifications & calls list with inline text reply
        val visibleNotifications = state.notifications.take(3)
        visibleNotifications.forEach { notif ->
            key("notif_${notif.id}") {
                SwipeToHideCard(
                    onSwipeHide = { onDismissNotification(notif.id) },
                ) {
                    ExpandedNotificationCard(
                        notif = notif,
                        nowEpochMs = state.clock.nowEpochMs,
                        isReplying = state.replyingNotificationId == notif.id,
                        onDismiss = { onDismissNotification(notif.id) },
                        onOpen = { onOpenNotification(notif.id) },
                        onTriggerAction = { idx -> onTriggerNotificationAction(notif.id, idx) },
                        onStartReply = { onStartReply(notif.id) },
                        onCancelReply = onCancelReply,
                        onSendReply = { text -> onSendReply(notif.id, text) },
                    )
                }
            }
        }

        // Live Downloads, Screen Recording & Mobile Hotspot cards
        state.liveActivities.take(2).forEach { liveAct ->
            key("live_${liveAct.key}") {
                SwipeToHideCard(
                    onSwipeHide = { onHideLiveActivity(liveAct.key) },
                ) {
                    ExpandedLiveActivityCard(
                        item = liveAct,
                        nowEpochMs = state.clock.nowEpochMs,
                        onOpen = { onOpenLiveActivity(liveAct.key) },
                        onTriggerAction = { idx -> onTriggerLiveActivityAction(liveAct.key, idx) },
                    )
                }
            }
        }

        // Integrated Google Clock (Stopwatch, Timer, Alarm) cards with live controls
        state.clock.entries.take(3).forEach { clockEntry ->
            key("clock_${clockEntry.key}") {
                SwipeToHideCard(
                    onSwipeHide = { onHideClockEntry(clockEntry.key) },
                ) {
                    ExpandedClockCard(
                        entry = clockEntry,
                        formattedTime = state.clock.formatEntry(clockEntry),
                        onTriggerAction = { idx -> onTriggerClockAction(clockEntry.key, idx) },
                        onOpenEntry = { onOpenClockEntry(clockEntry.key) },
                    )
                }
            }
        }

        // Media controls section (removed completely when no music is playing)
        if (track != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AlbumArt(
                    artwork = music.artwork,
                    size = 50.dp,
                    corner = 14.dp,
                    modifier = if (onOpenApp != null) Modifier.clickable { onOpenApp() } else Modifier,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NotchGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (music.isPlaying) {
                    AudioSpectrumBars(color = Color.White, active = true)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = formatMs(music.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = NotchGray,
                )
                NotchProgressBar(
                    fraction = music.progressFraction,
                    onSeek = onSeekAudio,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (music.durationMs > 0L) "-" + formatMs(music.durationMs - music.positionMs) else "--:--",
                    style = MaterialTheme.typography.labelSmall,
                    color = NotchGray,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(
                    onClick = onPreviousTrack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notch_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notch_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(
                    onClick = onNextTrack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notch_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }

        // Live Weather Strip directly below the media controls (can be unpinned)
        if (state.config.weatherPinned) {
            ExpandedWeatherRow(
                state = state,
                onRefreshWeather = onRefreshWeather,
            )
        }
    }
}

@Composable
private fun ExpandedFlashlightCard(
    onTurnOff: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill(Color(0xFF16130B)))
            .border(0.85.dp, AmberAlert.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(AmberAlert.copy(alpha = 0.22f))
                    .border(0.75.dp, AmberAlert.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FlashlightOn,
                    contentDescription = stringResource(R.string.cd_flashlight_on),
                    tint = AmberAlert,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = "Flashlight",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberAlert,
                )
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(AmberAlert.copy(alpha = 0.22f))
                .border(0.75.dp, AmberAlert.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                .clickable(onClick = onTurnOff)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("flashlight_off_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.FlashlightOff,
                contentDescription = stringResource(R.string.cd_flashlight_off),
                tint = AmberAlert,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Off",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun ExpandedNavigationCard(
    nav: NavigationNotchState,
    onOpen: () -> Unit,
    onTriggerAction: (Int) -> Unit,
) {
    val accent = if (nav.direction == NavigationTurnDirection.ARRIVE) EmeraldLive else GlacialCyan
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill(Color(0xFF10161D)))
            .border(0.85.dp, accent.copy(alpha = 0.45f), shape)
            .then(if (nav.canOpen) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.20f))
                    .border(0.75.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = navigationTurnIcon(nav.direction),
                    contentDescription = stringResource(R.string.cd_navigation_turn),
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = nav.distanceText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                    )
                    val meta = listOf(nav.etaText, nav.appName)
                        .filter { it.isNotBlank() && !it.equals(nav.distanceText, ignoreCase = true) }
                        .joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = NotchGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = nav.instruction,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (nav.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                nav.actions.take(2).forEach { action ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                            .clickable { onTriggerAction(action.index) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedLowBatteryCard(levelPercent: Int) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill(Color(0xFF14110B)))
            .border(0.9.dp, LowBatteryGradientBrush, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LowBatteryGradientGlyph(
            levelPercent = levelPercent,
            modifier = Modifier.size(width = 24.dp, height = 13.dp),
        )
        Text(
            text = "Low Battery",
            style = MaterialTheme.typography.labelLarge.copy(brush = LowBatteryGradientBrush),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.14f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((levelPercent / 100f).coerceIn(0.06f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(LowBatteryGradientBrush),
            )
        }
        Text(
            text = "$levelPercent%",
            style = MaterialTheme.typography.labelLarge.copy(
                brush = LowBatteryGradientBrush,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

@Composable
private fun ExpandedLiveActivityCard(
    item: LiveSystemActivityItem,
    nowEpochMs: Long,
    onOpen: () -> Unit,
    onTriggerAction: (Int) -> Unit,
) {
    val accent = when (item.kind) {
        LiveSystemActivityKind.DOWNLOAD -> GlacialCyan
        LiveSystemActivityKind.SCREEN_RECORD -> RecordCrimson
        LiveSystemActivityKind.HOTSPOT -> EmeraldLive
    }
    val shape = RoundedCornerShape(14.dp)
    val elapsedText = item.formatElapsed(nowEpochMs)
    val rightBadge = elapsedText ?: item.subtitle

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill(Color(0xFF141416)))
            .border(0.75.dp, accent.copy(alpha = 0.35f), shape)
            .then(if (item.canOpen) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                when (item.kind) {
                    LiveSystemActivityKind.DOWNLOAD -> {
                        CompactDownloadProgressRing(
                            fraction = item.progressFraction,
                            isIndeterminate = item.isIndeterminate,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    LiveSystemActivityKind.SCREEN_RECORD -> {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = stringResource(R.string.cd_screen_recording),
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    LiveSystemActivityKind.HOTSPOT -> {
                        Icon(
                            imageVector = Icons.Rounded.WifiTethering,
                            contentDescription = stringResource(R.string.cd_hotspot_active),
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = rightBadge,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
            )
        }

        if (item.kind == LiveSystemActivityKind.DOWNLOAD && item.progressFraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.progressFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(GlacialCyan),
                )
            }
        }

        if (item.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.actions.take(2).forEach { action ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                            .clickable { onTriggerAction(action.index) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedVolumeStreamsCard(
    state: AexperienceUiState,
    onSelectStream: (VolumeStreamKind) -> Unit,
    onSetStreamVolume: (VolumeStreamKind, Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardFill(Color(0xFF141416)))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        VolumeStreamKind.entries.forEach { kind ->
            val level = state.volume.levelFor(kind)
            val isSelected = state.volume.activeStream == kind
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .width(66.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                        .border(
                            width = 0.75.dp,
                            color = if (isSelected) Color.White.copy(alpha = 0.45f) else Color.Transparent,
                            shape = RoundedCornerShape(999.dp),
                        )
                        .clickable { onSelectStream(kind) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = volumeStreamIcon(kind, isMuted = level.currentStep == 0, isLow = level.fraction < 0.5f),
                        contentDescription = kind.label,
                        tint = if (isSelected) Color.White else NotchGray,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = kind.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) Color.White else NotchGray,
                        maxLines = 1,
                    )
                }

                NotchProgressBar(
                    fraction = level.fraction,
                    onSeek = { frac -> onSetStreamVolume(kind, frac) },
                    modifier = Modifier.weight(1f),
                )

                Text(
                    text = "${level.percent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) Color.White else NotchGray,
                    maxLines = 1,
                    modifier = Modifier.width(34.dp),
                )
            }
        }
    }
}

@Composable
private fun SwipeToHideCard(
    onSwipeHide: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val thresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    val animatedOffset by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "swipe_hide_offset",
    )
    val progress = (abs(animatedOffset) / thresholdPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = animatedOffset
                alpha = (1f - progress * 0.65f).coerceIn(0.25f, 1f)
            }
            .pointerInput(thresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDismissing = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (isDismissing) return@detectHorizontalDragGestures
                        change.consume()
                        dragOffsetPx += dragAmount
                    },
                    onDragEnd = {
                        if (!isDismissing && abs(dragOffsetPx) >= thresholdPx) {
                            isDismissing = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSwipeHide()
                        } else {
                            dragOffsetPx = 0f
                        }
                    },
                    onDragCancel = {
                        dragOffsetPx = 0f
                    },
                )
            },
    ) {
        content()
    }
}

@Composable
private fun ExpandedNotificationCard(
    notif: NotchNotificationItem,
    nowEpochMs: Long,
    isReplying: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onTriggerAction: (Int) -> Unit,
    onStartReply: () -> Unit,
    onCancelReply: () -> Unit,
    onSendReply: (String) -> Unit,
) {
    val isCall = notif.kind == NotchNotificationKind.CALL
    val accent = when (notif.kind) {
        NotchNotificationKind.CALL -> EmeraldLive
        NotchNotificationKind.MESSAGE -> AmberAlert
        NotchNotificationKind.SYSTEM -> Color.White
    }
    val callDuration = notif.formatCallDuration(nowEpochMs)
    val borderColor = when {
        isCall -> EmeraldLive.copy(alpha = 0.45f)
        isReplying -> AmberAlert.copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    var draftText by remember(notif.id, isReplying) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isReplying) {
        if (isReplying) {
            focusRequester.requestFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardFill(Color(0xFF141416)))
            .border(0.75.dp, borderColor, RoundedCornerShape(14.dp))
            .then(if (notif.canOpen && !isReplying) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(start = 10.dp, top = 7.dp, bottom = 7.dp, end = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isCall) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(EmeraldLive.copy(alpha = 0.20f))
                        .border(0.75.dp, EmeraldLive.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        tint = EmeraldLive,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = notif.sender,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val meta = when {
                        callDuration != null -> callDuration
                        notif.appName.isNotBlank() && notif.appName != notif.sender -> "${notif.appName} · ${notif.timeLabel}"
                        else -> notif.timeLabel
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (callDuration != null) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = accent.copy(alpha = if (isCall) 1f else 0.85f),
                        maxLines = 1,
                    )
                }
                Text(
                    text = notif.body,
                    style = MaterialTheme.typography.labelSmall,
                    color = NotchGray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_notification),
                    tint = NotchGray,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        if (isReplying) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardFill(Color(0xFF0A0A0C)))
                    .border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = "Type a reply...",
                            style = MaterialTheme.typography.bodySmall,
                            color = NotchGray,
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                        cursorBrush = SolidColor(Color.White),
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (draftText.isNotBlank()) {
                                    onSendReply(draftText)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("inline_reply_input"),
                    )
                }
                IconButton(
                    onClick = onCancelReply,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_cancel_reply),
                        tint = NotchGray,
                        modifier = Modifier.size(14.dp),
                    )
                }
                IconButton(
                    onClick = { if (draftText.isNotBlank()) onSendReply(draftText) },
                    enabled = draftText.isNotBlank(),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (draftText.isNotBlank()) AmberAlert else Color.White.copy(alpha = 0.12f))
                        .testTag("send_reply_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send_reply),
                        tint = if (draftText.isNotBlank()) Color.Black else NotchGray,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        } else if (notif.canReply || notif.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (notif.canReply) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(AmberAlert.copy(alpha = 0.18f))
                            .border(0.75.dp, AmberAlert.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                            .clickable(onClick = onStartReply)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("reply_notification_button"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = stringResource(R.string.cd_reply_notification),
                            tint = AmberAlert,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = notif.replyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                notif.actions.take(if (notif.canReply) 2 else 3).forEach { action ->
                    val lower = action.title.lowercase()
                    val actionBg = when {
                        isCall && (lower.contains("answer") || lower.contains("accept")) -> EmeraldLive.copy(alpha = 0.24f)
                        isCall && (lower.contains("decline") || lower.contains("hang") || lower.contains("end") || lower.contains("reject")) ->
                            RecordCrimson.copy(alpha = 0.24f)
                        else -> Color.White.copy(alpha = 0.10f)
                    }
                    val actionBorder = when {
                        isCall && (lower.contains("answer") || lower.contains("accept")) -> EmeraldLive.copy(alpha = 0.55f)
                        isCall && (lower.contains("decline") || lower.contains("hang") || lower.contains("end") || lower.contains("reject")) ->
                            RecordCrimson.copy(alpha = 0.55f)
                        else -> Color.White.copy(alpha = 0.18f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(actionBg)
                            .border(0.75.dp, actionBorder, RoundedCornerShape(999.dp))
                            .clickable { onTriggerAction(action.index) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedClockCard(
    entry: ClockEntry,
    formattedTime: String,
    onTriggerAction: (Int) -> Unit,
    onOpenEntry: () -> Unit,
) {
    val accent = if (entry.isRunning) AmberAlert else NotchGray
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardFill(Color(0xFF141416)))
            .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .then(if (entry.canOpen) Modifier.clickable(onClick = onOpenEntry) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = clockEntryIcon(entry.type),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!entry.isRunning) {
                    Text(
                        text = "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = NotchGray,
                    )
                }
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                )
            }
        }

        if (entry.actions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                entry.actions.take(3).forEach { action ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                            .clickable { onTriggerAction(action.index) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedPrivacyRow(privacy: PrivacyIndicatorsState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (privacy.locationActive) {
            PrivacyStatusChip(
                icon = Icons.Rounded.LocationOn,
                label = "Location",
                color = PrivacyLocationBlue,
            )
        }
        if (privacy.cameraActive) {
            PrivacyStatusChip(
                icon = Icons.Rounded.PhotoCamera,
                label = "Camera",
                color = PrivacyCameraGreen,
            )
        }
        if (privacy.micActive) {
            PrivacyStatusChip(
                icon = Icons.Rounded.Mic,
                label = "Microphone",
                color = PrivacyMicYellow,
            )
        }
    }
}

@Composable
private fun PrivacyStatusChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.18f))
            .border(0.75.dp, color.copy(alpha = 0.55f), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExpandedWeatherRow(
    state: AexperienceUiState,
    onRefreshWeather: () -> Unit,
) {
    val weather = state.weather
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val shape = RoundedCornerShape(14.dp)
    val icon = when (weather.condition) {
        WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
        WeatherCondition.PARTLY_CLOUDY,
        WeatherCondition.CLOUDY,
        WeatherCondition.FOG,
        WeatherCondition.UNKNOWN,
        -> Icons.Rounded.Cloud
        WeatherCondition.DRIZZLE -> Icons.Rounded.Grain
        WeatherCondition.RAIN -> Icons.Rounded.WaterDrop
        WeatherCondition.SNOW -> Icons.Rounded.AcUnit
        WeatherCondition.THUNDER -> Icons.Rounded.Thunderstorm
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill(Color(0xFF141416)))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onRefreshWeather)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("notch_weather_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = weather.conditionText,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = weather.temperatureText,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
            Text(
                text = if (weather.isLoading && weather.updatedAtMs == 0L) "Loading weather..." else weather.conditionText,
                style = MaterialTheme.typography.labelMedium,
                color = NotchGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (weather.locationName.isNotBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = weather.locationName,
                style = MaterialTheme.typography.labelSmall,
                color = NotchGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Unpin: the weather stops showing in the notch and is no longer fetched.
        IconButton(
            onClick = { AexperienceController.getInstance(appContext).setWeatherPinned(false) },
            modifier = Modifier
                .padding(start = 4.dp)
                .size(24.dp)
                .testTag("notch_weather_unpin"),
        ) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Unpin weather",
                tint = NotchGray,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun NotchProgressBar(
    fraction: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableStateOf(1f) }
    Box(
        modifier = modifier
            .height(24.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset -> onSeek((offset.x / widthPx).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    onSeek((change.position.x / widthPx).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(cardFill(Color(0xFF3A3A3C))),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White),
        )
    }
}

@Composable
private fun CameraLensHousing(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.cd_camera_cutout)
    Box(
        modifier = modifier.semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = (minOf(size.width, size.height) / 2f) * 0.72f
            drawCircle(
                color = Color(0xFF0A0D14),
                radius = radius,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2B59FF).copy(alpha = 0.55f),
                        Color(0xFF091224),
                        Color.Black,
                    ),
                    center = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f),
                    radius = radius * 0.85f,
                ),
                radius = radius * 0.62f,
                center = center,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.48f),
                radius = radius * 0.16f,
                center = Offset(center.x - radius * 0.24f, center.y - radius * 0.24f),
            )
        }
    }
}

@Composable
private fun AudioSpectrumBars(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "spectrum")
    val p1 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar1",
    )
    val p2 by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar2",
    )
    val p3 by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(290, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar3",
    )

    Row(
        modifier = modifier.height(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val levels = if (active) listOf(p1, p2, p3) else listOf(0.3f, 0.5f, 0.4f)
        levels.forEach { level ->
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height((3f + level * 8f).roundToInt().dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color),
            )
        }
    }
}
