package com.edureminder.quicktube.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edureminder.quicktube.core.designsystem.res.Res
import com.edureminder.quicktube.core.designsystem.res.jakarta_400
import com.edureminder.quicktube.core.designsystem.res.jakarta_500
import com.edureminder.quicktube.core.designsystem.res.jakarta_600
import com.edureminder.quicktube.core.designsystem.res.jakarta_700
import com.edureminder.quicktube.core.designsystem.res.jakarta_800
import com.edureminder.quicktube.core.model.AnimationIntensity
import com.edureminder.quicktube.core.model.CornerStyle
import com.edureminder.quicktube.core.model.DockStyle
import com.edureminder.quicktube.core.model.GlassStyle
import com.edureminder.quicktube.core.model.IconStylePreference
import com.edureminder.quicktube.core.model.ThemeAccent

/** Accent colours: (dark-theme primary, light-theme primary, gradient partner). */
private data class AccentSpec(val dark: Color, val light: Color, val partner: Color)

private val accents = mapOf(
    ThemeAccent.MINT to AccentSpec(Color(0xFF1DD8B8), Color(0xFF00A38A), Color(0xFF6C8CFF)),
    ThemeAccent.OCEAN to AccentSpec(Color(0xFF5AA9FF), Color(0xFF1B6FE0), Color(0xFF39D5E8)),
    ThemeAccent.VIOLET to AccentSpec(Color(0xFFAE94FF), Color(0xFF6E48E8), Color(0xFFFF7AC6)),
    ThemeAccent.SUNSET to AccentSpec(Color(0xFFFF9257), Color(0xFFE5541B), Color(0xFFFF5C8A)),
    ThemeAccent.ROSE to AccentSpec(Color(0xFFFF7AA8), Color(0xFFD02A68), Color(0xFFB98CFF)),
    ThemeAccent.LIME to AccentSpec(Color(0xFFB3EE4A), Color(0xFF4F8A00), Color(0xFF2FD3A7)),
    ThemeAccent.GOLD to AccentSpec(Color(0xFFFFCB52), Color(0xFFB07A00), Color(0xFFFF8A3D)),
    ThemeAccent.MIDNIGHT to AccentSpec(Color(0xFF47C5FF), Color(0xFF0B6BD6), Color(0xFF7B61FF)),
    ThemeAccent.CRIMSON to AccentSpec(Color(0xFFFF5263), Color(0xFFD91F38), Color(0xFFFF8F6B)),
    ThemeAccent.AURORA to AccentSpec(Color(0xFF34E89E), Color(0xFF0F9D76), Color(0xFF6366F1)),
    ThemeAccent.SAKURA to AccentSpec(Color(0xFFFF98C6), Color(0xFFD84182), Color(0xFFFFB284)),
    ThemeAccent.TITANIUM to AccentSpec(Color(0xFFD6E0EE), Color(0xFF425266), Color(0xFF8AA4C8)),
)

fun accentPreview(accent: ThemeAccent): Pair<Color, Color> = accents.getValue(accent).let { it.dark to it.partner }

object QtColors {
    val Coral = Color(0xFFFF6B6B)
    val Success = Color(0xFF2FCB7A)
    val Warning = Color(0xFFFFB547)
}

private fun onColor(c: Color) = if (c.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White

private fun darkScheme(a: AccentSpec, amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color.Black else Color(0xFF090C11)
    val p = a.dark
    return darkColorScheme(
        primary = p,
        onPrimary = onColor(p),
        primaryContainer = p.copy(alpha = 0.16f).compositeOver(bg),
        onPrimaryContainer = p.copy(alpha = 0.94f).compositeOver(Color.White),
        secondary = a.partner,
        onSecondary = onColor(a.partner),
        secondaryContainer = a.partner.copy(alpha = 0.16f).compositeOver(bg),
        onSecondaryContainer = Color.White,
        tertiary = QtColors.Warning,
        background = bg,
        onBackground = Color(0xFFF1F5F9),
        surface = bg,
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = if (amoled) Color(0xFF13161B) else Color(0xFF1A212C),
        onSurfaceVariant = Color(0xFF96A3B3),
        surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF07090D),
        surfaceContainerLow = if (amoled) Color(0xFF0B0D11) else Color(0xFF11161F),
        surfaceContainer = if (amoled) Color(0xFF111419) else Color(0xFF161D28),
        surfaceContainerHigh = if (amoled) Color(0xFF171A20) else Color(0xFF1E2633),
        surfaceContainerHighest = if (amoled) Color(0xFF20242C) else Color(0xFF263040),
        outline = Color(0xFF3E4959),
        outlineVariant = Color(0xFF252E3B),
        error = QtColors.Coral,
        scrim = Color.Black,
    )
}

private fun lightScheme(a: AccentSpec): ColorScheme {
    val bg = Color(0xFFF4F6FA)
    val p = a.light
    return lightColorScheme(
        primary = p,
        onPrimary = onColor(p),
        primaryContainer = p.copy(alpha = 0.12f).compositeOver(Color.White),
        onPrimaryContainer = p.copy(alpha = 1f).compositeOver(Color.Black).copy(alpha = 1f),
        secondary = a.partner,
        onSecondary = onColor(a.partner),
        secondaryContainer = a.partner.copy(alpha = 0.12f).compositeOver(Color.White),
        tertiary = Color(0xFFE09400),
        background = bg,
        onBackground = Color(0xFF0F172A),
        surface = bg,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE7ECF2),
        onSurfaceVariant = Color(0xFF5A6675),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFECEFF4),
        surfaceContainerHigh = Color(0xFFE4E9F0),
        surfaceContainerHighest = Color(0xFFDCE2EB),
        outline = Color(0xFFC2CBD6),
        outlineVariant = Color(0xFFDDE3EC),
        error = Color(0xFFD93F3F),
    )
}

/** Plus Jakarta Sans, the app's typeface (bundled as a Compose resource, so it's the same on Android and desktop). */
val Jakarta: FontFamily
    @Composable get() = FontFamily(
        Font(Res.font.jakarta_400, FontWeight.Normal),
        Font(Res.font.jakarta_500, FontWeight.Medium),
        Font(Res.font.jakarta_600, FontWeight.SemiBold),
        Font(Res.font.jakarta_700, FontWeight.Bold),
        Font(Res.font.jakarta_800, FontWeight.ExtraBold),
    )

private fun typographyOf(family: FontFamily) = Typography().let { t ->
    fun TextStyle.j(weight: FontWeight? = null, ls: Float? = null) =
        copy(fontFamily = family, fontWeight = weight ?: fontWeight, letterSpacing = ls?.sp ?: letterSpacing)
    Typography(
        displayLarge = t.displayLarge.j(FontWeight.ExtraBold, -1f),
        displayMedium = t.displayMedium.j(FontWeight.ExtraBold, -0.8f),
        displaySmall = t.displaySmall.j(FontWeight.Bold, -0.5f),
        headlineLarge = t.headlineLarge.j(FontWeight.Bold, -0.5f),
        headlineMedium = t.headlineMedium.j(FontWeight.Bold, -0.4f),
        headlineSmall = t.headlineSmall.j(FontWeight.Bold, -0.3f),
        titleLarge = t.titleLarge.j(FontWeight.Bold, -0.2f),
        titleMedium = t.titleMedium.j(FontWeight.SemiBold, -0.1f),
        titleSmall = t.titleSmall.j(FontWeight.SemiBold, 0f),
        bodyLarge = t.bodyLarge.j(FontWeight.Normal, 0f),
        bodyMedium = t.bodyMedium.j(FontWeight.Normal, 0f),
        bodySmall = t.bodySmall.j(FontWeight.Normal, 0.1f),
        labelLarge = t.labelLarge.j(FontWeight.SemiBold, 0.1f),
        labelMedium = t.labelMedium.j(FontWeight.SemiBold, 0.2f),
        labelSmall = t.labelSmall.j(FontWeight.SemiBold, 0.2f),
    )
}

private fun shapesOf(corner: CornerStyle): Shapes = when (corner) {
    CornerStyle.ROUNDED -> Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )
    CornerStyle.BALANCED -> Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(26.dp),
    )
    CornerStyle.COMPACT -> Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(18.dp),
    )
}

@Immutable
data class QtExtras(
    val isDark: Boolean,
    val amoled: Boolean,
    val brand: Brush,
    val brandStart: Color,
    val brandEnd: Color,
    val glassStyle: GlassStyle = GlassStyle.LIQUID,
    val cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    val dockStyle: DockStyle = DockStyle.FLOATING_PILL,
    val iconStyle: IconStylePreference = IconStylePreference.GLASS_WELL,
    val ambientGlow: Boolean = true,
    val animationIntensity: AnimationIntensity = AnimationIntensity.NORMAL,
) {
    val cardRadius: Dp
        get() = when (cornerStyle) {
            CornerStyle.ROUNDED -> 26.dp
            CornerStyle.BALANCED -> 20.dp
            CornerStyle.COMPACT -> 14.dp
        }
    val innerRadius: Dp
        get() = when (cornerStyle) {
            CornerStyle.ROUNDED -> 18.dp
            CornerStyle.BALANCED -> 14.dp
            CornerStyle.COMPACT -> 10.dp
        }
    val isGlass: Boolean get() = glassStyle != GlassStyle.PURE
}

val LocalQtExtras = staticCompositionLocalOf {
    QtExtras(
        isDark = true,
        amoled = false,
        brand = Brush.linearGradient(listOf(Color.Cyan, Color.Blue)),
        brandStart = Color.Cyan,
        brandEnd = Color.Blue,
    )
}

val BrandTitle: TextStyle
    @Composable get() = TextStyle(fontFamily = Jakarta, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.6).sp)

@Composable
fun QuickTubeTheme(
    darkTheme: Boolean,
    accent: ThemeAccent = ThemeAccent.MINT,
    amoled: Boolean = false,
    dynamicColor: Boolean = false,
    glassStyle: GlassStyle = GlassStyle.LIQUID,
    cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    dockStyle: DockStyle = DockStyle.FLOATING_PILL,
    iconStyle: IconStylePreference = IconStylePreference.GLASS_WELL,
    ambientGlow: Boolean = true,
    animationIntensity: AnimationIntensity = AnimationIntensity.NORMAL,
    content: @Composable () -> Unit,
) {
    val spec = accents.getValue(accent)
    val wallpaper = if (dynamicColor) wallpaperColorScheme(darkTheme) else null
    val scheme = when {
        wallpaper != null -> if (darkTheme && amoled) wallpaper.copy(background = Color.Black, surface = Color.Black) else wallpaper
        darkTheme -> darkScheme(spec, amoled)
        else -> lightScheme(spec)
    }
    val start = scheme.primary
    val end = if (wallpaper != null) scheme.tertiary else spec.partner
    val family = Jakarta
    val typography = remember(family) { typographyOf(family) }
    val appShapes = remember(cornerStyle) { shapesOf(cornerStyle) }
    // Soft, accent-tinted ripple instead of the default grey splash.
    val ripple = RippleConfiguration(
        color = scheme.primary,
        rippleAlpha = RippleAlpha(draggedAlpha = 0.16f, focusedAlpha = 0.12f, hoveredAlpha = 0.08f, pressedAlpha = 0.14f),
    )
    CompositionLocalProvider(
        LocalQtExtras provides QtExtras(
            isDark = darkTheme,
            amoled = amoled,
            brand = Brush.linearGradient(listOf(start, end)),
            brandStart = start,
            brandEnd = end,
            glassStyle = glassStyle,
            cornerStyle = cornerStyle,
            dockStyle = dockStyle,
            iconStyle = iconStyle,
            ambientGlow = ambientGlow,
            animationIntensity = animationIntensity,
        ),
        LocalRippleConfiguration provides ripple,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = appShapes) {
            // Default text/icon colour for everything not inside a Surface: without this, plain Text()
            // falls back to black, which is unreadable in dark mode.
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

/** The system's wallpaper-based colours (Android 12+), or null where there are none (older Android, desktop). */
@Composable
internal expect fun wallpaperColorScheme(dark: Boolean): ColorScheme?

/** True where the system offers wallpaper-based colours (Settings → Appearance shows the switch only there). */
expect val supportsWallpaperColors: Boolean
