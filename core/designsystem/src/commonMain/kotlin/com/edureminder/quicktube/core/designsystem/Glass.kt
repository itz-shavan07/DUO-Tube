package com.edureminder.quicktube.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.model.GlassStyle

enum class QtGlassIntensity { SUBTLE, REGULAR, ELEVATED, PROMINENT }

/**
 * iOS-inspired Liquid Glass surface: translucent frosted acrylic fill paired with a
 * directional specular hairline rim border. Automatically falls back to crisp solid surfaces
 * when the user picks [GlassStyle.PURE] in Appearance Studio.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    intensity: QtGlassIntensity = QtGlassIntensity.REGULAR,
    tint: Color? = null,
    style: GlassStyle? = null,
    borderWidth: Dp = 1.dp,
): Modifier = composed {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val resolvedStyle = style ?: ex.glassStyle
    val dark = ex.isDark

    if (resolvedStyle == GlassStyle.PURE) {
        val fill = when (intensity) {
            QtGlassIntensity.SUBTLE -> cs.surfaceContainerLowest
            QtGlassIntensity.REGULAR -> cs.surfaceContainerLow
            QtGlassIntensity.ELEVATED -> cs.surfaceContainer
            QtGlassIntensity.PROMINENT -> cs.surfaceContainerHigh
        }
        return@composed this
            .clip(shape)
            .background(fill, shape)
            .border(borderWidth, cs.outlineVariant.copy(alpha = 0.65f), shape)
    }

    val crystalBoost = if (resolvedStyle == GlassStyle.CRYSTAL) 1.25f else 1f
    val topAlpha = when (intensity) {
        QtGlassIntensity.SUBTLE -> if (dark) 0.14f else 0.78f
        QtGlassIntensity.REGULAR -> if (dark) 0.22f else 0.86f
        QtGlassIntensity.ELEVATED -> if (dark) 0.30f else 0.92f
        QtGlassIntensity.PROMINENT -> if (dark) 0.42f else 0.96f
    }
    val bottomAlpha = when (intensity) {
        QtGlassIntensity.SUBTLE -> if (dark) 0.06f else 0.56f
        QtGlassIntensity.REGULAR -> if (dark) 0.10f else 0.64f
        QtGlassIntensity.ELEVATED -> if (dark) 0.16f else 0.74f
        QtGlassIntensity.PROMINENT -> if (dark) 0.26f else 0.84f
    }

    val tintWash = (tint ?: ex.brandStart)
    val baseStart = if (dark) {
        Color.White.copy(alpha = (0.09f * crystalBoost).coerceAtMost(0.16f))
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val baseMid = cs.surfaceContainerHigh.copy(alpha = (topAlpha * (if (dark) 0.82f else 0.86f)))
    val baseEnd = cs.surfaceContainerLow.copy(alpha = bottomAlpha)

    val fillBrush = if (tint != null) {
        Brush.linearGradient(
            colors = listOf(
                tintWash.copy(alpha = if (dark) 0.20f else 0.14f),
                baseMid,
                tintWash.copy(alpha = if (dark) 0.10f else 0.06f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                if (dark) cs.surfaceContainerHighest.copy(alpha = topAlpha) else baseStart,
                baseMid,
                baseEnd,
            ),
        )
    }

    val rimTop = if (dark) {
        Color.White.copy(alpha = (0.28f * crystalBoost).coerceAtMost(0.45f))
    } else {
        Color.White.copy(alpha = 0.95f)
    }
    val rimMid = (tint ?: ex.brandStart).copy(alpha = if (dark) 0.18f else 0.22f)
    val rimBottom = if (dark) {
        Color.White.copy(alpha = 0.07f)
    } else {
        cs.outlineVariant.copy(alpha = 0.45f)
    }

    val rimBrush = Brush.linearGradient(
        colors = listOf(rimTop, rimMid, rimBottom),
    )

    this
        .clip(shape)
        .background(fillBrush, shape)
        .drawBehind {
            if (dark && tint == null) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (resolvedStyle == GlassStyle.CRYSTAL) 0.08f else 0.05f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f,
                    ),
                )
            }
        }
        .border(borderWidth, rimBrush, shape)
}

/**
 * Living ambient radial color-mesh backdrop placed behind primary app shells so frosted
 * Liquid Glass cards, floating docks, and pills refract subtle color warmth and depth.
 */
@Composable
fun QtGlassBackdrop(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val primaryGlow = tint ?: ex.brandStart
    val secondaryGlow = ex.brandEnd
    val showMesh = ex.ambientGlow && ex.glassStyle != GlassStyle.PURE

    Box(modifier.fillMaxSize().background(cs.background)) {
        if (showMesh) {
            val strength = when {
                ex.amoled -> 0.14f
                ex.isDark -> 0.22f
                else -> 0.18f
            }
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = strength), Color.Transparent),
                        center = Offset(w * 0.12f, h * 0.08f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.12f, h * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow.copy(alpha = strength * 0.85f), Color.Transparent),
                        center = Offset(w * 0.90f, h * 0.24f),
                        radius = w * 0.64f,
                    ),
                    radius = w * 0.64f,
                    center = Offset(w * 0.90f, h * 0.24f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = strength * 0.50f), Color.Transparent),
                        center = Offset(w * 0.50f, h * 0.88f),
                        radius = w * 0.76f,
                    ),
                    radius = w * 0.76f,
                    center = Offset(w * 0.50f, h * 0.88f),
                )
            }
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp? = null,
    intensity: QtGlassIntensity = QtGlassIntensity.REGULAR,
    tint: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(radius ?: ex.cardRadius)
    Column(
        modifier = modifier.liquidGlass(shape = shape, intensity = intensity, tint = tint),
        content = content,
    )
}

@Composable
fun GlassPillContainer(
    modifier: Modifier = Modifier,
    intensity: QtGlassIntensity = QtGlassIntensity.ELEVATED,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.liquidGlass(shape = RoundedCornerShape(50), intensity = intensity, tint = tint),
        content = content,
    )
}
