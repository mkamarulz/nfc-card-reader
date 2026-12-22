package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PhonelinkErase
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class RadarVisualState {
    SCANNING,
    WRITING,
    INACTIVE
}

@Composable
fun NfcRadarAnimation(
    state: RadarVisualState,
    modifier: Modifier = Modifier,
    size: Dp = 232.dp
) {
    val activeColor = when (state) {
        RadarVisualState.SCANNING -> MaterialTheme.colorScheme.secondary
        RadarVisualState.WRITING -> MaterialTheme.colorScheme.primary
        RadarVisualState.INACTIVE -> MaterialTheme.colorScheme.outline
    }
    val secondaryColor = when (state) {
        RadarVisualState.SCANNING -> MaterialTheme.colorScheme.primary
        RadarVisualState.WRITING -> MaterialTheme.colorScheme.tertiary
        RadarVisualState.INACTIVE -> MaterialTheme.colorScheme.outlineVariant
    }
    val coreBg = MaterialTheme.colorScheme.surfaceContainerHigh

    val infiniteTransition = rememberInfiniteTransition(label = "nfc_radar")
    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave1"
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 733, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave2"
    )
    val wave3 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 1466, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave3"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val cdText = when (state) {
        RadarVisualState.SCANNING -> "NFC reader active, hold card near phone"
        RadarVisualState.WRITING -> "NFC writer armed, tap writable tag"
        RadarVisualState.INACTIVE -> "NFC reader inactive"
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cdText }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = this.size.minDimension / 2f
            val baseCoreRadius = maxRadius * 0.34f

            // Subtle atmospheric radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = if (state == RadarVisualState.INACTIVE) 0.08f else 0.22f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            // Animated expanding RF waves
            if (state != RadarVisualState.INACTIVE) {
                listOf(wave1, wave2, wave3).forEach { progress ->
                    val radius = baseCoreRadius + (maxRadius - baseCoreRadius) * progress
                    val alpha = (1f - progress).coerceIn(0f, 1f) * 0.55f
                    drawCircle(
                        color = activeColor.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx() * (1.2f - progress * 0.5f))
                    )
                }
            } else {
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = maxRadius * 0.62f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Inner instrument ring
            val coreRadius = if (state == RadarVisualState.INACTIVE) baseCoreRadius else baseCoreRadius * pulseScale
            drawCircle(
                color = coreBg,
                radius = coreRadius,
                center = center
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(activeColor, secondaryColor)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
        }

        Icon(
            imageVector = when (state) {
                RadarVisualState.SCANNING -> Icons.Rounded.Contactless
                RadarVisualState.WRITING -> Icons.Rounded.EditNote
                RadarVisualState.INACTIVE -> Icons.Rounded.PhonelinkErase
            },
            contentDescription = null,
            tint = activeColor,
            modifier = Modifier.size(44.dp)
        )
    }
}
