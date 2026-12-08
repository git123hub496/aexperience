package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CrimsonMute
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.GlassTintDark
import com.example.ui.theme.NotchPureBlack
import com.example.ui.theme.SapphirePulse
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AexperienceUiState
import com.example.viewmodel.BezelVolumeButton
import com.example.viewmodel.LocatorTargetButton
import kotlin.math.roundToInt

@Composable
fun VolumeBezelStretchOverlay(
    state: AexperienceUiState,
    onBezelPress: (BezelVolumeButton) -> Unit,
    onBezelRelease: () -> Unit,
    enableEdgeTouchTriggers: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val stretchEvent = state.volumeStretch
    val config = state.config
    val isPowerStretch = stretchEvent.button == BezelVolumeButton.POWER
    val rightSide = if (isPowerStretch) config.powerBezelRightSide else config.volumeBezelRightSide

    val bulgeAnim = remember { Animatable(0f) }
    val borderTensionAnim = remember { Animatable(0f) }

    LaunchedEffect(stretchEvent.pulseSeq, stretchEvent.isPressed, stretchEvent.visible) {
        if (stretchEvent.visible) {
            val peak = if (stretchEvent.isPressed) 1.18f else 0.72f
            bulgeAnim.animateTo(
                targetValue = peak,
                animationSpec = spring(
                    dampingRatio = 0.48f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            if (!stretchEvent.isPressed) {
                bulgeAnim.animateTo(
                    targetValue = 0.42f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow,
                    ),
                )
            }
        } else {
            bulgeAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    LaunchedEffect(stretchEvent.pulseSeq, stretchEvent.visible) {
        if (stretchEvent.visible) {
            borderTensionAnim.snapTo(1f)
            borderTensionAnim.animateTo(
                targetValue = 0.25f,
                animationSpec = spring(
                    dampingRatio = 0.55f,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        } else {
            borderTensionAnim.animateTo(0f, tween(260))
        }
    }

    val animatedVolumeFraction by animateFloatAsState(
        targetValue = state.volume.fraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "volume_pill_fill",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val centerGroupY = heightPx * config.volumeBezelVerticalFraction
        val buttonOffsetPx = with(density) { 36.dp.toPx() }
        val upButtonY = (centerGroupY - buttonOffsetPx).coerceIn(heightPx * 0.10f, heightPx * 0.82f)
        val downButtonY = (centerGroupY + buttonOffsetPx).coerceIn(heightPx * 0.14f, heightPx * 0.88f)
        val powerButtonY = (heightPx * config.powerBezelVerticalFraction).coerceIn(heightPx * 0.10f, heightPx * 0.86f)

        val activeButtonY = when (stretchEvent.button) {
            BezelVolumeButton.UP -> upButtonY
            BezelVolumeButton.DOWN -> downButtonY
            BezelVolumeButton.POWER -> powerButtonY
        }

        // Full-screen black hardware bezel + elastic border stretch canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val stretchStrength = bulgeAnim.value * config.bezelStretchIntensity
            val borderFlex = borderTensionAnim.value * config.bezelStretchIntensity

            val baseInset = 4.dp.toPx() + (borderFlex * 4.5.dp.toPx())
            val oppositeInset = 4.dp.toPx() + (borderFlex * 2.dp.toPx())
            val topBottomInset = 4.dp.toPx() + (borderFlex * 4.dp.toPx())
            val cornerR = (34.dp.toPx() + borderFlex * 6.dp.toPx()).coerceAtMost(w * 0.18f)

            val leftX = if (rightSide) oppositeInset else baseInset
            val rightX = if (rightSide) w - baseInset else w - oppositeInset
            val topY = topBottomInset
            val bottomY = h - topBottomInset

            val bulgeDepth = (stretchStrength * 26.dp.toPx()).coerceIn(0f, 52.dp.toPx())
            val spread = 82.dp.toPx() + (stretchStrength * 16.dp.toPx())

            val innerPath = Path().apply {
                // Start at top-left after corner radius
                moveTo(leftX + cornerR, topY)
                // Top edge slight inward bow during press
                val topBow = borderFlex * 5.dp.toPx()
                quadraticTo(w * 0.5f, topY + topBow, rightX - cornerR, topY)
                // Top-right corner
                quadraticTo(rightX, topY, rightX, topY + cornerR)

                if (rightSide && bulgeDepth > 0.5f) {
                    val bTop = (activeButtonY - spread).coerceAtLeast(topY + cornerR)
                    val bBottom = (activeButtonY + spread).coerceAtMost(bottomY - cornerR)
                    val midY = (bTop + bBottom) * 0.5f
                    lineTo(rightX, bTop)
                    cubicTo(
                        rightX,
                        bTop + (midY - bTop) * 0.48f,
                        rightX - bulgeDepth,
                        midY - (midY - bTop) * 0.42f,
                        rightX - bulgeDepth,
                        midY,
                    )
                    cubicTo(
                        rightX - bulgeDepth,
                        midY + (bBottom - midY) * 0.42f,
                        rightX,
                        bBottom - (bBottom - midY) * 0.48f,
                        rightX,
                        bBottom,
                    )
                }

                lineTo(rightX, bottomY - cornerR)
                // Bottom-right corner
                quadraticTo(rightX, bottomY, rightX - cornerR, bottomY)
                // Bottom edge slight inward bow
                quadraticTo(w * 0.5f, bottomY - borderFlex * 4.dp.toPx(), leftX + cornerR, bottomY)
                // Bottom-left corner
                quadraticTo(leftX, bottomY, leftX, bottomY - cornerR)

                if (!rightSide && bulgeDepth > 0.5f) {
                    val bBottom = (activeButtonY + spread).coerceAtMost(bottomY - cornerR)
                    val bTop = (activeButtonY - spread).coerceAtLeast(topY + cornerR)
                    val midY = (bTop + bBottom) * 0.5f
                    lineTo(leftX, bBottom)
                    cubicTo(
                        leftX,
                        bBottom - (bBottom - midY) * 0.48f,
                        leftX + bulgeDepth,
                        midY + (bBottom - midY) * 0.42f,
                        leftX + bulgeDepth,
                        midY,
                    )
                    cubicTo(
                        leftX + bulgeDepth,
                        midY - (midY - bTop) * 0.42f,
                        leftX,
                        bTop + (midY - bTop) * 0.48f,
                        leftX,
                        bTop,
                    )
                }

                lineTo(leftX, topY + cornerR)
                quadraticTo(leftX, topY, leftX + cornerR, topY)
                close()
            }

            // Outer frame filled with EvenOdd so the black bezel stretches organically inward
            val bezelFrame = Path().apply {
                fillType = PathFillType.EvenOdd
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
                addPath(innerPath)
            }

            drawPath(
                path = bezelFrame,
                color = NotchPureBlack,
            )

            // Frosted luminous edge rim along the stretched border
            val rimAlpha = (0.24f + stretchStrength * 0.55f).coerceIn(0.24f, 0.92f)
            val rimBrush = Brush.radialGradient(
                colors = listOf(
                    GlacialCyan.copy(alpha = rimAlpha),
                    SapphirePulse.copy(alpha = rimAlpha * 0.6f),
                    Color.White.copy(alpha = 0.14f),
                ),
                center = Offset(
                    x = if (rightSide) rightX - bulgeDepth else leftX + bulgeDepth,
                    y = activeButtonY,
                ),
                radius = spread * 2.4f,
            )

            drawPath(
                path = innerPath,
                brush = rimBrush,
                style = Stroke(width = (1.3.dp.toPx() + stretchStrength * 1.4.dp.toPx())),
            )

            // Hardware volume + power button tick indicators on the configured bezel edges
            val volumeTickX = if (config.volumeBezelRightSide) w - 3.dp.toPx() else 3.dp.toPx()
            val powerTickX = if (config.powerBezelRightSide) w - 3.dp.toPx() else 3.dp.toPx()
            val upActive = stretchEvent.visible && stretchEvent.button == BezelVolumeButton.UP
            val downActive = stretchEvent.visible && stretchEvent.button == BezelVolumeButton.DOWN
            val powerActive = stretchEvent.visible && stretchEvent.button == BezelVolumeButton.POWER

            drawLine(
                color = if (upActive) GlacialCyan else Color.White.copy(alpha = 0.42f),
                start = Offset(volumeTickX, upButtonY - 16.dp.toPx()),
                end = Offset(volumeTickX, upButtonY + 16.dp.toPx()),
                strokeWidth = if (upActive) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = if (downActive) GlacialCyan else Color.White.copy(alpha = 0.42f),
                start = Offset(volumeTickX, downButtonY - 16.dp.toPx()),
                end = Offset(volumeTickX, downButtonY + 16.dp.toPx()),
                strokeWidth = if (downActive) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = if (powerActive) ElectricViolet else Color.White.copy(alpha = 0.28f),
                start = Offset(powerTickX, powerButtonY - 12.dp.toPx()),
                end = Offset(powerTickX, powerButtonY + 12.dp.toPx()),
                strokeWidth = if (powerActive) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Tactile bezel touch zones positioned directly on the Volume Up and Volume Down edge ticks
        if (enableEdgeTouchTriggers) {
            val volumeEdgeAlign = if (config.volumeBezelRightSide) Alignment.TopEnd else Alignment.TopStart
            val upDesc = stringResource(R.string.cd_volume_up)
            val downDesc = stringResource(R.string.cd_volume_down)

            Box(
                modifier = Modifier
                    .align(volumeEdgeAlign)
                    .offset {
                        IntOffset(
                            x = 0,
                            y = (upButtonY - with(density) { 26.dp.toPx() }).roundToInt(),
                        )
                    }
                    .size(width = 48.dp, height = 52.dp)
                    .semantics { contentDescription = upDesc }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onBezelPress(BezelVolumeButton.UP)
                                tryAwaitRelease()
                                onBezelRelease()
                            },
                        )
                    }
                    .testTag("bezel_volume_up_trigger"),
            )

            Box(
                modifier = Modifier
                    .align(volumeEdgeAlign)
                    .offset {
                        IntOffset(
                            x = 0,
                            y = (downButtonY - with(density) { 26.dp.toPx() }).roundToInt(),
                        )
                    }
                    .size(width = 48.dp, height = 52.dp)
                    .semantics { contentDescription = downDesc }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onBezelPress(BezelVolumeButton.DOWN)
                                tryAwaitRelease()
                                onBezelRelease()
                            },
                        )
                    }
                    .testTag("bezel_volume_down_trigger"),
            )
        }

        // Blurred Transparent Glass Volume HUD capsule anchored right next to the stretched bezel
        val hudVisible = stretchEvent.visible && !isPowerStretch
        val hudHalfHeightPx = with(density) { 86.dp.toPx() }
        val hudTopPx = (centerGroupY - hudHalfHeightPx).coerceIn(
            with(density) { 84.dp.toPx() },
            (heightPx - hudHalfHeightPx * 2f - with(density) { 36.dp.toPx() }).coerceAtLeast(100f),
        )
        val horizontalOffsetPx = with(density) {
            val base = 26.dp.toPx() + (bulgeAnim.value * 16.dp.toPx())
            if (config.volumeBezelRightSide) -base else base
        }

        Box(
            modifier = Modifier
                .align(if (config.volumeBezelRightSide) Alignment.TopEnd else Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = horizontalOffsetPx.roundToInt(),
                        y = hudTopPx.roundToInt(),
                    )
                },
        ) {
            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn(tween(160)) + scaleIn(
                    initialScale = 0.84f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ),
                exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.88f),
            ) {
                BlurredGlassVolumeHud(
                    volumePercent = state.volume.percent,
                    volumeFraction = animatedVolumeFraction,
                    isMuted = state.volume.currentStep == 0,
                )
            }
        }
    }
}

@Composable
private fun BlurredGlassVolumeHud(
    volumePercent: Int,
    volumeFraction: Float,
    isMuted: Boolean,
) {
    val hudShape = RoundedCornerShape(28.dp)
    val accentColor = if (isMuted) CrimsonMute else GlacialCyan

    Box(
        modifier = Modifier
            .width(66.dp)
            .height(172.dp)
            .clip(hudShape)
            .background(GlassTintDark.copy(alpha = 0.42f))
            .testTag("volume_glass_hud"),
    ) {
        val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier
                .matchParentSize()
                .blur(26.dp, BlurredEdgeTreatment.Rectangle)
        } else {
            Modifier.matchParentSize()
        }

        Box(
            modifier = blurModifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.20f),
                        accentColor.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.08f),
                    ),
                ),
            ),
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.52f),
                            accentColor.copy(alpha = 0.35f),
                            Color.White.copy(alpha = 0.14f),
                        ),
                    ),
                    shape = hudShape,
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$volumePercent%",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
            )

            // Vertical frosted liquid level bar
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .weight(1f)
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(volumeFraction.coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    accentColor,
                                ),
                            ),
                        ),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        isMuted -> Icons.AutoMirrored.Rounded.VolumeMute
                        volumeFraction < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = null,
                    tint = if (isMuted) CrimsonMute else TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun VolumeBezelLocatorOverlay(
    state: AexperienceUiState,
    onSelectTarget: (LocatorTargetButton) -> Unit,
    onAutoDetect: () -> Unit,
    onSnapToTouch: (rightSide: Boolean, verticalFraction: Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = state.config
    val isPowerTarget = state.locatorTarget == LocatorTargetButton.POWER
    val activeRight = if (isPowerTarget) config.powerBezelRightSide else config.volumeBezelRightSide
    val activeFraction = if (isPowerTarget) config.powerBezelVerticalFraction else config.volumeBezelVerticalFraction
    val activeAccent = if (isPowerTarget) ElectricViolet else GlacialCyan

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .pointerInput(state.locatorTarget) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    onSnapToTouch(
                        down.position.x >= w * 0.5f,
                        (down.position.y / h).coerceIn(0.14f, 0.84f),
                    )
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            onSnapToTouch(
                                change.position.x >= w * 0.5f,
                                (change.position.y / h).coerceIn(0.14f, 0.84f),
                            )
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .testTag("volume_locator_overlay"),
    ) {
        val density = LocalDensity.current
        val volumeY = with(density) { (maxHeight * config.volumeBezelVerticalFraction).toPx() }
        val powerY = with(density) { (maxHeight * config.powerBezelVerticalFraction).toPx() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val volumeX = if (config.volumeBezelRightSide) w - 10.dp.toPx() else 10.dp.toPx()
            val powerX = if (config.powerBezelRightSide) w - 10.dp.toPx() else 10.dp.toPx()

            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(10.dp.toPx(), h * 0.14f),
                end = Offset(10.dp.toPx(), h * 0.84f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(w - 10.dp.toPx(), h * 0.14f),
                end = Offset(w - 10.dp.toPx(), h * 0.84f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Volume marker
            drawCircle(
                color = GlacialCyan.copy(alpha = if (!isPowerTarget) 1f else 0.45f),
                radius = if (!isPowerTarget) 10.dp.toPx() else 6.dp.toPx(),
                center = Offset(volumeX, volumeY),
            )
            // Power marker
            drawCircle(
                color = ElectricViolet.copy(alpha = if (isPowerTarget) 1f else 0.45f),
                radius = if (isPowerTarget) 10.dp.toPx() else 6.dp.toPx(),
                center = Offset(powerX, powerY),
            )
        }

        BlurredGlassCard(
            accentGlow = activeAccent,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = config.detectedDeviceLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlurredGlassPill(
                        selected = !isPowerTarget,
                        accentColor = GlacialCyan,
                        onClick = { onSelectTarget(LocatorTargetButton.VOLUME) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("Volume", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                    BlurredGlassPill(
                        selected = isPowerTarget,
                        accentColor = ElectricViolet,
                        onClick = { onSelectTarget(LocatorTargetButton.POWER) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("Power", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }

                Text(
                    text = stringResource(R.string.locate_volume_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )

                Text(
                    text = "${if (isPowerTarget) "Power" else "Volume"}: ${if (activeRight) "Right" else "Left"} edge at ${(activeFraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = activeAccent,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BlurredGlassPill(
                        accentColor = GlacialCyan,
                        onClick = onAutoDetect,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_auto_detect),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                    BlurredGlassPill(
                        selected = true,
                        accentColor = activeAccent,
                        onClick = onDone,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("locate_volume_done_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_done),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }
    }
}
