package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.NotchPureBlack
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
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

        // Full-screen black hardware bezel + elastic border stretch canvas (monochrome; volume indicator lives only in top notch)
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
                moveTo(leftX + cornerR, topY)
                val topBow = borderFlex * 5.dp.toPx()
                quadraticTo(w * 0.5f, topY + topBow, rightX - cornerR, topY)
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
                quadraticTo(rightX, bottomY, rightX - cornerR, bottomY)
                quadraticTo(w * 0.5f, bottomY - borderFlex * 4.dp.toPx(), leftX + cornerR, bottomY)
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

            val rimAlpha = (0.24f + stretchStrength * 0.55f).coerceIn(0.24f, 0.92f)
            val rimBrush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = rimAlpha),
                    Color.White.copy(alpha = rimAlpha * 0.6f),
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

            // Subtle hardware button edge ticks
            val volumeTickX = if (config.volumeBezelRightSide) w - 3.dp.toPx() else 3.dp.toPx()
            val powerTickX = if (config.powerBezelRightSide) w - 3.dp.toPx() else 3.dp.toPx()
            val upActive = stretchEvent.visible && stretchEvent.button == BezelVolumeButton.UP
            val downActive = stretchEvent.visible && stretchEvent.button == BezelVolumeButton.DOWN
            val powerActive = stretchEvent.visible && stretchEvent.button == BezelVolumeButton.POWER

            drawLine(
                color = if (upActive) Color.White else Color.White.copy(alpha = 0.42f),
                start = Offset(volumeTickX, upButtonY - 16.dp.toPx()),
                end = Offset(volumeTickX, upButtonY + 16.dp.toPx()),
                strokeWidth = if (upActive) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = if (downActive) Color.White else Color.White.copy(alpha = 0.42f),
                start = Offset(volumeTickX, downButtonY - 16.dp.toPx()),
                end = Offset(volumeTickX, downButtonY + 16.dp.toPx()),
                strokeWidth = if (downActive) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = if (powerActive) Color.White else Color.White.copy(alpha = 0.28f),
                start = Offset(powerTickX, powerButtonY - 12.dp.toPx()),
                end = Offset(powerTickX, powerButtonY + 12.dp.toPx()),
                strokeWidth = if (powerActive) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Tactile bezel hold-to-repeat touch zones positioned directly on the Volume Up and Volume Down edge ticks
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

            drawCircle(
                color = GlacialCyan.copy(alpha = if (!isPowerTarget) 1f else 0.45f),
                radius = if (!isPowerTarget) 10.dp.toPx() else 6.dp.toPx(),
                center = Offset(volumeX, volumeY),
            )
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
