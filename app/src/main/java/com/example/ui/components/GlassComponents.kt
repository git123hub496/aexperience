package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassTintDark
import com.example.ui.theme.ObsidianVoid

@Composable
fun AuroraGlassBackdrop(
    isAudioPlaying: Boolean,
    volumeFraction: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid),
    )
}

@Composable
fun BlurredGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tintAlpha: Float = 0.56f,
    frostedAlpha: Float = 0.08f,
    accentGlow: Color = GlacialCyan,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = Color.White.copy(alpha = 0.25f)),
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(GlassTintDark.copy(alpha = tintAlpha))
            .then(clickModifier),
    ) {
        // Blurred internal frosted light refraction layer so foreground content stays sharp
        val mistBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier
                .matchParentSize()
                .blur(radius = 28.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        } else {
            Modifier.matchParentSize()
        }

        Box(
            modifier = mistBlur.background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = frostedAlpha + 0.04f),
                        Color.White.copy(alpha = 0.03f),
                        Color.White.copy(alpha = frostedAlpha * 0.3f),
                    ),
                ),
            ),
        )

        // Specular top sheen + crisp frosted glass rim
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            GlassBorderBright,
                            GlassBorderSoft,
                            Color.White.copy(alpha = 0.06f),
                        ),
                    ),
                    shape = shape,
                ),
        )

        Box(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun BlurredGlassPill(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 999.dp,
    accentColor: Color = GlacialCyan,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.45f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    }

    val fillBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.28f),
                GlassTintDark.copy(alpha = 0.56f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                GlassTintDark.copy(alpha = 0.42f),
            ),
        )
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = Color.White.copy(alpha = 0.28f)),
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
    ) {
        Box(
            modifier = Modifier
                .background(fillBrush)
                .padding(contentPadding),
            content = content,
        )
    }
}
