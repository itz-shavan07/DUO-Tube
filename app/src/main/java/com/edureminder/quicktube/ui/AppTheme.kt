package com.edureminder.quicktube.ui

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.edureminder.quicktube.core.designsystem.QuickTubeTheme
import com.edureminder.quicktube.core.model.AnimationIntensity
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.ThemeMode

@Composable
fun AppSettings.isDark(): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** The app theme as configured in Settings → Appearance, honoring OS Reduced Motion. */
@Composable
fun AppTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val osReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val effectiveIntensity = if (osReducedMotion) AnimationIntensity.REDUCED else settings.animationIntensity
    QuickTubeTheme(
        darkTheme = settings.isDark(),
        accent = settings.accent,
        amoled = settings.amoled,
        dynamicColor = settings.dynamicColor,
        glassStyle = settings.glassStyle,
        cornerStyle = settings.cornerStyle,
        dockStyle = settings.dockStyle,
        iconStyle = settings.iconStyle,
        ambientGlow = settings.ambientGlow,
        animationIntensity = effectiveIntensity,
        content = content,
    )
}
