package com.edureminder.quicktube.feature.settings

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.QtChip
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.accentPreview
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.AnimationIntensity
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.CornerStyle
import com.edureminder.quicktube.core.model.DockStyle
import com.edureminder.quicktube.core.model.GlassStyle
import com.edureminder.quicktube.core.model.IconStylePreference
import com.edureminder.quicktube.core.model.ThemeAccent
import com.edureminder.quicktube.core.model.ThemeMode
import com.edureminder.quicktube.core.ui.readableWidth
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { QtTopBar("Appearance Studio", onBack, subtitle = "${s.accent.label} · ${s.glassStyle.label}") },
        ) { pad ->
            Column(
                Modifier.fillMaxSize().readableWidth().padding(pad)
                    .verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 28.dp),
            ) {
                LiveAppearancePreview(s)

                GroupLabel("Theme mode")
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModeTile("Dark", ThemeMode.DARK, s.themeMode == ThemeMode.DARK && !s.amoled, Modifier.weight(1f)) {
                        vm.update { it.copy(themeMode = ThemeMode.DARK, amoled = false) }
                    }
                    ModeTile("OLED", ThemeMode.DARK, s.themeMode == ThemeMode.DARK && s.amoled, Modifier.weight(1f), pureBlack = true) {
                        vm.update { it.copy(themeMode = ThemeMode.DARK, amoled = true) }
                    }
                    ModeTile("Light", ThemeMode.LIGHT, s.themeMode == ThemeMode.LIGHT, Modifier.weight(1f)) {
                        vm.update { it.copy(themeMode = ThemeMode.LIGHT) }
                    }
                    ModeTile("System", ThemeMode.SYSTEM, s.themeMode == ThemeMode.SYSTEM, Modifier.weight(1f)) {
                        vm.update { it.copy(themeMode = ThemeMode.SYSTEM) }
                    }
                }

                GroupLabel("Studio accent palettes (${ThemeAccent.entries.size})")
                QtCard {
                    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ThemeAccent.entries.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { a ->
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        Swatch(a, selected = s.accent == a && !s.dynamicColor) {
                                            vm.update { it.copy(accent = a, dynamicColor = false) }
                                        }
                                    }
                                }
                                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                GroupLabel("Liquid Glass environment")
                QtCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassStyle.entries.forEach { gs ->
                                Box(Modifier.weight(1f)) {
                                    StudioOptionChip(
                                        label = gs.label,
                                        selected = s.glassStyle == gs,
                                        onClick = { vm.update { it.copy(glassStyle = gs) } },
                                    )
                                }
                            }
                        }
                        Text("Corner roundness", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CornerStyle.entries.forEach { cs ->
                                Box(Modifier.weight(1f)) {
                                    StudioOptionChip(
                                        label = cs.label,
                                        selected = s.cornerStyle == cs,
                                        onClick = { vm.update { it.copy(cornerStyle = cs) } },
                                    )
                                }
                            }
                        }
                        Text("Bottom dock & icon buttons", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DockStyle.entries.forEach { ds ->
                                Box(Modifier.weight(1f)) {
                                    StudioOptionChip(
                                        label = ds.label,
                                        selected = s.dockStyle == ds,
                                        onClick = { vm.update { it.copy(dockStyle = ds) } },
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconStylePreference.entries.forEach { ic ->
                                Box(Modifier.weight(1f)) {
                                    StudioOptionChip(
                                        label = ic.label,
                                        selected = s.iconStyle == ic,
                                        onClick = { vm.update { it.copy(iconStyle = ic) } },
                                    )
                                }
                            }
                        }
                        Text("Micro-animations & motion", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimationIntensity.entries.forEach { ai ->
                                Box(Modifier.weight(1f)) {
                                    StudioOptionChip(
                                        label = if (ai == AnimationIntensity.REDUCED) "Reduced" else ai.label,
                                        selected = s.animationIntensity == ai,
                                        onClick = { vm.update { it.copy(animationIntensity = ai) } },
                                    )
                                }
                            }
                        }
                    }
                }

                GroupLabel("Surface & system options")
                QtCard {
                    SwitchRow(
                        "Living ambient glow",
                        "Soft radial color-mesh behind frosted glass cards & dock",
                        s.ambientGlow,
                        QtIcons.BlurOn,
                    ) { v -> vm.update { it.copy(ambientGlow = v) } }
                    RowDivider()
                    SwitchRow(
                        "Pure black AMOLED",
                        "True #000000 dark canvas for OLED displays",
                        s.amoled,
                        QtIcons.DarkMode,
                    ) { v -> vm.update { it.copy(amoled = v) } }
                    if (Build.VERSION.SDK_INT >= 31) {
                        RowDivider()
                        SwitchRow(
                            "Wallpaper colours",
                            "Extract Dynamic Color palette from phone wallpaper",
                            s.dynamicColor,
                            QtIcons.Palette,
                        ) { v -> vm.update { it.copy(dynamicColor = v) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAppearancePreview(s: AppSettings) {
    val ex = LocalQtExtras.current
    val cs = MaterialTheme.colorScheme
    val (a, b) = accentPreview(s.accent)
    val corner = when (s.cornerStyle) {
        CornerStyle.ROUNDED -> 22.dp
        CornerStyle.BALANCED -> 16.dp
        CornerStyle.COMPACT -> 10.dp
    }
    GlassCard(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        intensity = QtGlassIntensity.ELEVATED,
        tint = ex.brandStart,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Live Studio Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${s.glassStyle.label} · ${s.cornerStyle.label} · ${s.dockStyle.label}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                Badge("iOS Glass", color = ex.brandStart)
            }
            Box(
                Modifier.fillMaxWidth().height(118.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(
                        if (s.ambientGlow && s.glassStyle != GlassStyle.PURE) {
                            Brush.linearGradient(listOf(a.copy(alpha = if (ex.isDark) 0.28f else 0.18f), cs.surfaceContainer, b.copy(alpha = if (ex.isDark) 0.22f else 0.16f)))
                        } else {
                            Brush.linearGradient(listOf(cs.surfaceContainer, cs.surfaceContainerLow))
                        },
                    )
                    .border(1.dp, Color.White.copy(alpha = if (ex.isDark) 0.18f else 0.72f), RoundedCornerShape(corner))
                    .padding(12.dp),
            ) {
                Row(Modifier.align(Alignment.TopStart).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(corner * 0.6f)).background(ex.brand), contentAlignment = Alignment.Center) {
                        Icon(QtIcons.Play, null, tint = cs.onPrimary, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(0.65f).height(9.dp).clip(RoundedCornerShape(50)).background(cs.onSurface.copy(alpha = 0.75f)))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth(0.42f).height(7.dp).clip(RoundedCornerShape(50)).background(cs.onSurfaceVariant.copy(alpha = 0.45f)))
                    }
                    Box(
                        Modifier.size(30.dp)
                            .then(
                                if (s.iconStyle == IconStylePreference.GLASS_WELL && s.glassStyle != GlassStyle.PURE) {
                                    Modifier.liquidGlass(CircleShape, QtGlassIntensity.ELEVATED)
                                } else Modifier.clip(CircleShape),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(QtIcons.Download, null, tint = ex.brandStart, modifier = Modifier.size(15.dp))
                    }
                }

                // Mini floating dock preview at bottom of preview phone.
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth(if (s.dockStyle == DockStyle.SLIM_DOCK) 0.74f else 0.88f)
                        .height(if (s.dockStyle == DockStyle.SLIM_DOCK) 24.dp else 28.dp)
                        .shadow(8.dp, RoundedCornerShape(50))
                        .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.PROMINENT)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(if (s.dockStyle == DockStyle.SLIM_DOCK) 22.dp else 44.dp).height(16.dp).clip(RoundedCornerShape(50)).background(ex.brand))
                        repeat(4) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.42f)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioOptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.fillMaxWidth().height(38.dp)
            .then(
                if (selected) Modifier.clip(shape).background(ex.brand, shape).border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                else Modifier.liquidGlass(shape, QtGlassIntensity.SUBTLE),
            )
            .pressable(scaleDown = 0.94f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) cs.onPrimary else cs.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeTile(
    label: String,
    mode: ThemeMode,
    selected: Boolean,
    modifier: Modifier,
    pureBlack: Boolean = false,
    onClick: () -> Unit,
) {
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "b")
    Column(modifier.pressable(scaleDown = 0.95f, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.78f).clip(RoundedCornerShape(20.dp))
                .border(if (selected) 2.5.dp else 1.dp, border, RoundedCornerShape(20.dp)),
        ) {
            val (bg, card) = when {
                pureBlack -> Color.Black to Color(0xFF14161B)
                mode == ThemeMode.LIGHT -> Color(0xFFF7F8FA) to Color(0xFFE5E9EE)
                else -> Color(0xFF0C0F14) to Color(0xFF1D232B)
            }
            Box(Modifier.fillMaxSize().background(if (mode == ThemeMode.SYSTEM) Brush.linearGradient(0.5f to Color(0xFFF7F8FA), 0.5f to bg) else Brush.linearGradient(listOf(bg, bg))))
            Column(Modifier.padding(10.dp)) {
                Box(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).background(card.copy(alpha = 0.9f)))
                Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.7f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(card))
                Box(Modifier.padding(top = 4.dp).fillMaxWidth(0.5f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(card))
            }
            Box(
                Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 8.dp),
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun Swatch(accent: ThemeAccent, selected: Boolean, onClick: () -> Unit) {
    val (a, b) = accentPreview(accent)
    Column(Modifier.width(68.dp).pressable(scaleDown = 0.9f, haptic = true, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(50.dp).clip(CircleShape)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f), CircleShape)
                .padding(if (selected) 4.dp else 0.dp).clip(CircleShape).background(Brush.linearGradient(listOf(a, b))),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(QtIcons.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(accent.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
    }
}
