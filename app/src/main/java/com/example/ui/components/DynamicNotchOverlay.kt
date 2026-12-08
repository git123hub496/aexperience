package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.example.R
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.GlassTintDark
import com.example.ui.theme.NotchPureBlack
import com.example.ui.theme.SapphirePulse
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AexperienceUiState
import com.example.viewmodel.NotchNotificationKind
import kotlin.math.roundToInt

data class CameraCutoutMetrics(
    val centerXDp: Dp,
    val topDp: Dp,
    val widthDp: Dp,
    val heightDp: Dp,
    val hasHardwareCutout: Boolean,
)

@Composable
fun rememberCameraCutoutMetrics(screenWidthDp: Dp): CameraCutoutMetrics {
    val view = LocalView.current
    val density = LocalDensity.current
    var metrics by remember(screenWidthDp) {
        mutableStateOf(
            CameraCutoutMetrics(
                centerXDp = screenWidthDp / 2f,
                topDp = 10.dp,
                widthDp = 24.dp,
                heightDp = 24.dp,
                hasHardwareCutout = false,
            ),
        )
    }

    LaunchedEffect(view, screenWidthDp) {
        val insets = ViewCompat.getRootWindowInsets(view)
        val cutout = insets?.displayCutout
        val topRect = cutout?.boundingRects?.minByOrNull { it.top }
        if (topRect != null && topRect.width() > 0 && topRect.height() > 0) {
            with(density) {
                val rectLeft = topRect.left.toDp()
                val rectRight = topRect.right.toDp()
                val rectTop = topRect.top.toDp()
                val rectHeight = topRect.height().toDp()
                metrics = CameraCutoutMetrics(
                    centerXDp = (rectLeft + rectRight) / 2f,
                    topDp = rectTop.coerceAtLeast(4.dp),
                    widthDp = (rectRight - rectLeft).coerceAtLeast(20.dp),
                    heightDp = rectHeight.coerceAtLeast(22.dp),
                    hasHardwareCutout = true,
                )
            }
        } else {
            metrics = CameraCutoutMetrics(
                centerXDp = screenWidthDp / 2f,
                topDp = 10.dp,
                widthDp = 24.dp,
                heightDp = 24.dp,
                hasHardwareCutout = false,
            )
        }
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
): NotchTargetDimensions {
    val config = state.config
    val idleWidth = if (hasHardwareCutout) {
        (cutoutWidthDp + 16.dp + config.notchExtraWidthDp.dp).coerceIn(42.dp, 120.dp)
    } else {
        (58.dp + config.notchExtraWidthDp.dp).coerceIn(42.dp, 120.dp)
    }
    val idleHeight = if (hasHardwareCutout) {
        (cutoutHeightDp + 4.dp).coerceIn(24.dp, 34.dp)
    } else {
        26.dp
    }

    val liveBase = if (state.music.isPlaying) 214.dp else 158.dp
    val liveWidth = (liveBase + config.notchExtraWidthDp.dp).coerceIn(136.dp, (maxScreenWidthDp - 32.dp).coerceAtLeast(136.dp))
    val liveHeight = maxOf(30.dp, idleHeight + 4.dp)

    val expandedWidth = (maxScreenWidthDp - 28.dp).coerceIn(248.dp, 340.dp)
    val expandedHeight = if (state.activeNotification != null) 236.dp else 190.dp

    return when {
        state.isNotchExpanded -> NotchTargetDimensions(expandedWidth, expandedHeight, 28.dp)
        state.hasLiveActivity -> NotchTargetDimensions(liveWidth, liveHeight, 999.dp)
        else -> NotchTargetDimensions(idleWidth, idleHeight, 999.dp)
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
    onToggleTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val cutout = rememberCameraCutoutMetrics(screenWidth)
        val config = state.config
        val target = computeNotchDimensions(
            state = state,
            cutoutWidthDp = cutout.widthDp,
            cutoutHeightDp = cutout.heightDp,
            hasHardwareCutout = cutout.hasHardwareCutout,
            maxScreenWidthDp = screenWidth,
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

        val touchWidth = if (state.isNotchExpanded) animatedWidth else maxOf(animatedWidth, 124.dp)
        val desiredCenterX = cutout.centerXDp + config.notchOffsetXDp.dp
        val halfWidth = touchWidth / 2f
        val clampedLeftDp = (desiredCenterX - halfWidth).coerceIn(
            10.dp,
            (screenWidth - touchWidth - 10.dp).coerceAtLeast(10.dp),
        )
        val topOffsetDp = (cutout.topDp - 2.dp + config.notchOffsetYDp.dp).coerceAtLeast(4.dp)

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
                        IntOffset(clampedLeftDp.roundToPx(), topOffsetDp.roundToPx())
                    }
                },
        ) {
            CameraNotchPill(
                state = state,
                widthDp = animatedWidth,
                heightDp = animatedHeight,
                cornerDp = animatedCorner,
                cutoutWidthDp = cutout.widthDp,
                onToggleExpand = onToggleExpand,
                onCollapse = onCollapse,
                onTogglePlayPause = onTogglePlayPause,
                onNextTrack = onNextTrack,
                onPreviousTrack = onPreviousTrack,
                onSeekAudio = onSeekAudio,
                onDismissNotification = onDismissNotification,
                onToggleTimer = onToggleTimer,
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
    onToggleExpand: () -> Unit,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeekAudio: (Float) -> Unit,
    onDismissNotification: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onVolumeAdjust: ((Boolean) -> Unit)? = null,
    onOpenApp: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val notchShape = RoundedCornerShape(cornerDp)
    val trackAccent = Color(state.music.currentTrack.accentHex)
    val activeGlow = Color.White.copy(alpha = 0.35f)

    val glowAlpha by animateFloatAsState(
        targetValue = if (state.hasLiveActivity || state.isNotchExpanded) 0.58f else 0.22f,
        animationSpec = tween(320),
        label = "notch_rim_glow",
    )

    val touchWidth = if (state.isNotchExpanded) widthDp else maxOf(widthDp, 124.dp)
    val touchHeight = if (state.isNotchExpanded) heightDp else maxOf(heightDp, 64.dp)

    // Generous transparent tap & swipe zone extending below status bar edge while keeping the black pill compact
    Box(
        modifier = modifier
            .width(touchWidth)
            .height(touchHeight)
            .pointerInput(state.isNotchExpanded) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        totalDrag += dragAmount
                        if (!state.isNotchExpanded && totalDrag > 18f) {
                            totalDrag = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleExpand()
                        } else if (state.isNotchExpanded && totalDrag < -18f) {
                            totalDrag = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCollapse()
                        }
                    },
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleExpand()
                },
            )
            .testTag("dynamic_notch_pill"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .width(widthDp)
                .height(heightDp)
                .clip(notchShape)
                .background(NotchPureBlack)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            activeGlow.copy(alpha = glowAlpha),
                            Color.White.copy(alpha = 0.14f),
                            activeGlow.copy(alpha = glowAlpha * 0.6f),
                        ),
                    ),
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
                    trackAccent = trackAccent,
                    onCollapse = onCollapse,
                    onTogglePlayPause = onTogglePlayPause,
                    onNextTrack = onNextTrack,
                    onPreviousTrack = onPreviousTrack,
                    onSeekAudio = onSeekAudio,
                    onDismissNotification = onDismissNotification,
                    onToggleTimer = onToggleTimer,
                    onVolumeAdjust = onVolumeAdjust,
                    onOpenApp = onOpenApp,
                )
            } else {
                CompactNotchContent(
                    state = state,
                    trackAccent = trackAccent,
                    cutoutWidthDp = cutoutWidthDp,
                )
            }
        }
        }
    }
}

private val NotchGray = Color(0xFF8E8E93)

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

@Composable
private fun AlbumArt(
    artwork: android.graphics.Bitmap?,
    size: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF2C2C2E)),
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
private fun CompactNotchContent(
    state: AexperienceUiState,
    trackAccent: Color,
    cutoutWidthDp: Dp,
) {
    if (!state.hasLiveActivity) {
        // Idle: plain black pill hugging just the camera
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

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left of the camera
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            when {
                state.volumeStretch.visible -> {
                    Icon(
                        imageVector = when {
                            state.volume.currentStep == 0 -> Icons.AutoMirrored.Rounded.VolumeMute
                            state.volume.fraction < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
                state.music.isPlaying -> {
                    AlbumArt(artwork = state.music.artwork, size = 20.dp, corner = 6.dp)
                }
                state.activeNotification != null -> {
                    val notif = state.activeNotification!!
                    Icon(
                        imageVector = if (notif.kind == NotchNotificationKind.CALL) {
                            Icons.Rounded.Call
                        } else {
                            Icons.Rounded.NotificationsActive
                        },
                        contentDescription = null,
                        tint = if (notif.kind == NotchNotificationKind.CALL) EmeraldLive else AmberAlert,
                        modifier = Modifier.size(14.dp),
                    )
                }
                state.timer.isRunning -> {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        CameraLensHousing(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(width = cutoutWidthDp.coerceIn(18.dp, 26.dp), height = 18.dp),
        )

        // Right of the camera
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            when {
                state.volumeStretch.visible -> {
                    Text(
                        text = "${state.volume.percent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                state.timer.isRunning -> {
                    Text(
                        text = state.timer.formatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                state.music.isPlaying -> {
                    AudioSpectrumBars(color = Color.White, active = true)
                }
                state.activeNotification != null -> {
                    Text(
                        text = state.activeNotification!!.sender,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAlert,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedNotchContent(
    state: AexperienceUiState,
    trackAccent: Color,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeekAudio: (Float) -> Unit,
    onDismissNotification: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onVolumeAdjust: ((Boolean) -> Unit)? = null,
    onOpenApp: (() -> Unit)? = null,
) {
    val music = state.music
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 18.dp, end = 18.dp, top = 30.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        state.activeNotification?.let { notif ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1C1C1E))
                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = notif.sender,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = notif.body,
                        style = MaterialTheme.typography.labelSmall,
                        color = NotchGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { onDismissNotification(notif.id) },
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
        }

        // Art, title, artist, live bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AlbumArt(
                artwork = music.artwork,
                size = 56.dp,
                corner = 14.dp,
                modifier = if (onOpenApp != null) Modifier.clickable { onOpenApp() } else Modifier,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = music.currentTrack.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = music.currentTrack.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NotchGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (music.isPlaying) {
                AudioSpectrumBars(color = NotchGray, active = true)
            }
        }

        // Progress bar with elapsed / remaining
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

        // Controls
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
                    modifier = Modifier.size(34.dp),
                )
            }
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("notch_play_pause_button"),
            ) {
                Icon(
                    imageVector = if (music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(42.dp),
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
                    modifier = Modifier.size(34.dp),
                )
            }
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
                .background(Color(0xFF3A3A3C)),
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
