package com.edureminder.quicktube.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.model.IconStylePreference

/** Visual style preset for [QtIconButton] across toolbars, headers, players, and dense lists. */
enum class QtIconStyle { AUTO, GLASS, TINTED, FILLED, PLAIN }

/** Unified circular icon button with Liquid Glass well, specular rim, and spring press motion. */
@Composable
fun QtIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = Color.Transparent,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
    style: QtIconStyle = QtIconStyle.AUTO,
) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val resolved = when (style) {
        QtIconStyle.AUTO -> when {
            container != Color.Transparent -> QtIconStyle.PLAIN
            ex.isGlass && ex.iconStyle == IconStylePreference.GLASS_WELL && size >= 38.dp -> QtIconStyle.GLASS
            else -> QtIconStyle.PLAIN
        }
        else -> style
    }
    val surfaceModifier = when {
        resolved == QtIconStyle.FILLED -> Modifier
            .clip(CircleShape)
            .background(ex.brand, CircleShape)
            .border(0.9.dp, Color.White.copy(alpha = if (ex.isDark) 0.28f else 0.55f), CircleShape)
        resolved == QtIconStyle.TINTED -> Modifier.liquidGlass(
            shape = CircleShape,
            intensity = QtGlassIntensity.ELEVATED,
            tint = if (tint == cs.onSurface) ex.brandStart else tint,
            borderWidth = 0.9.dp,
        )
        resolved == QtIconStyle.GLASS -> Modifier.liquidGlass(
            shape = CircleShape,
            intensity = QtGlassIntensity.REGULAR,
            borderWidth = 0.85.dp,
        )
        container != Color.Transparent -> Modifier
            .clip(CircleShape)
            .background(container, CircleShape)
            .then(
                if (ex.isGlass) Modifier.border(0.75.dp, Color.White.copy(alpha = if (ex.isDark) 0.16f else 0.45f), CircleShape)
                else Modifier,
            )
        else -> Modifier.clip(CircleShape)
    }
    val resolvedTint = when {
        !enabled -> tint.copy(alpha = 0.38f)
        resolved == QtIconStyle.FILLED -> cs.onPrimary
        else -> tint
    }
    Box(
        modifier
            .size(size)
            .then(surfaceModifier)
            .pressable(enabled = enabled, scaleDown = 0.88f, bounded = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = resolvedTint, modifier = Modifier.size(iconSize))
    }
}

/** Screen header used across secondary screens: frosted acrylic backdrop, back, title, actions. */
@Composable
fun QtTopBar(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val bgModifier = if (ex.isGlass) {
        Modifier.background(
            Brush.verticalGradient(
                listOf(
                    cs.surfaceContainerLow.copy(alpha = if (ex.isDark) 0.86f else 0.92f),
                    cs.surfaceContainerLow.copy(alpha = if (ex.isDark) 0.72f else 0.82f),
                ),
            ),
        )
    } else {
        Modifier.background(cs.background)
    }
    Column(Modifier.fillMaxWidth().then(bgModifier)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding()
                .heightIn(min = 64.dp).padding(start = if (onBack != null) 12.dp else 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                QtIconButton(QtIcons.ArrowBack, "Back", onBack, size = 40.dp, iconSize = 20.dp)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), content = actions)
        }
        Box(
            Modifier.fillMaxWidth().height(1.dp).background(
                if (ex.isGlass) {
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (ex.isDark) 0.16f else 0.60f),
                            ex.brandStart.copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                    )
                } else {
                    Brush.horizontalGradient(listOf(cs.outlineVariant.copy(alpha = 0.4f), cs.outlineVariant.copy(alpha = 0.4f)))
                },
            ),
        )
    }
}

/** Primary call to action: luminous liquid gradient pill with press motion. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    secondary: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val content = when {
        !enabled -> cs.onSurfaceVariant
        secondary -> cs.onSurface
        else -> cs.onPrimary
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .then(
                when {
                    !enabled -> Modifier.clip(shape).background(cs.surfaceContainerHigh)
                    secondary -> Modifier.liquidGlass(shape = shape, intensity = QtGlassIntensity.ELEVATED)
                    else -> Modifier
                        .clip(shape)
                        .background(ex.brand, shape)
                        .border(1.dp, Color.White.copy(alpha = if (ex.isDark) 0.28f else 0.45f), shape)
                },
            )
            .pressable(enabled = enabled, scaleDown = 0.95f, haptic = true, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun Badge(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.liquidGlass(shape = shape, intensity = QtGlassIntensity.REGULAR, tint = color, borderWidth = 0.85.dp)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** Rounded square with a luminous frosted gradient fill, rim ring, and coloured glyph. */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary, size: Dp = 40.dp) {
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(size * 0.31f)
    Box(
        modifier.size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = if (ex.isDark) 0.28f else 0.22f), tint.copy(alpha = 0.10f)),
                ),
            )
            .border(
                0.85.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = if (ex.isDark) 0.30f else 0.70f), tint.copy(alpha = 0.24f))),
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.54f)) }
}

/** Kept for older call sites; prefer [IconTile]. */
@Composable
fun IconCircle(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) =
    IconTile(icon, modifier, tint)

/** Grouped Liquid Glass container for lists of rows (settings-style cards). */
@Composable
fun QtCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(ex.cardRadius)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).liquidGlass(shape = shape, intensity = QtGlassIntensity.REGULAR),
    ) { content() }
}

/** Selectable pill used for filters (library, search results, YouTube topics). */
@Composable
fun QtChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .height(36.dp)
            .then(
                if (selected) Modifier
                    .clip(shape)
                    .background(ex.brand, shape)
                    .border(0.9.dp, Color.White.copy(alpha = if (ex.isDark) 0.32f else 0.50f), shape)
                else Modifier.liquidGlass(shape = shape, intensity = QtGlassIntensity.REGULAR, borderWidth = 0.85.dp),
            )
            .pressable(scaleDown = 0.94f, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp), tint = if (selected) cs.onPrimary else cs.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) cs.onPrimary else cs.onSurface)
    }
}

@Composable
fun VSpace(h: Int) = Spacer(Modifier.height(h.dp))

@Composable
fun HSpace(w: Int) = Spacer(Modifier.width(w.dp))

/**
 * Space at the bottom that scrolling content must clear: on tab screens the floating bottom bar (plus mini player)
 * they scroll *behind*, and never less than the phone's navigation bar; on other screens the navigation bar (0 when
 * the mini player's space already covers it). Edge-to-edge lists add it as bottom content padding so their last item
 * stays reachable and visible.
 */
val LocalBottomBarHeight = androidx.compose.runtime.compositionLocalOf { 0.dp }

/**
 * Set to true by a tab screen that shows its own bar in place of the floating tab bar (e.g. selection actions).
 * The screen must set it back to false when it leaves that mode or the composition.
 */
val LocalBottomBarHidden = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableState<Boolean>> {
    androidx.compose.runtime.mutableStateOf(false)
}
