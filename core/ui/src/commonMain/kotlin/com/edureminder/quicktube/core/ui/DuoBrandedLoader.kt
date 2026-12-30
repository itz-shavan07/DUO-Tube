package com.edureminder.quicktube.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtEqualizerBars
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.qtIsReducedMotion

/**
 * Lightweight DUO Tube branded animated loader optimized for mid-range Android devices.
 * Uses only GPU-accelerated scale/alpha transforms and honors Reduced Motion preferences.
 */
@Composable
fun DuoBrandedLoader(
    label: String = "Loading…",
    modifier: Modifier = Modifier.fillMaxSize(),
    compact: Boolean = false,
) {
    val ex = LocalQtExtras.current
    val reduced = qtIsReducedMotion()
    val pulse: Float
    val haloScale: Float
    val haloAlpha: Float
    if (reduced) {
        pulse = 1f
        haloScale = 1.08f
        haloAlpha = 0.22f
    } else {
        val transition = rememberInfiniteTransition(label = "duoLoader")
        pulse = transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "duoPulse",
        ).value
        haloScale = transition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.38f,
            animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
            label = "duoHaloScale",
        ).value
        haloAlpha = transition.animateFloat(
            initialValue = 0.34f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
            label = "duoHaloAlpha",
        ).value
    }

    val coreSize: Dp = if (compact) 32.dp else 64.dp
    val corner = if (compact) 11.dp else 20.dp

    Column(
        modifier = if (compact) modifier else modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(coreSize * 1.45f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(coreSize)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = haloAlpha
                    }
                    .clip(CircleShape)
                    .background(ex.brandStart),
            )
            Box(
                Modifier
                    .size(coreSize)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
                    .clip(RoundedCornerShape(corner))
                    .background(ex.brand)
                    .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(corner)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    QtIcons.PlayCircle,
                    contentDescription = "DUO Tube loading",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(if (compact) 24.dp else 34.dp),
                )
            }
        }
        if (!compact) {
            QtEqualizerBars(
                playing = !reduced,
                color = ex.brandStart,
                barCount = 4,
                height = 14.dp,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (label.isNotBlank()) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
