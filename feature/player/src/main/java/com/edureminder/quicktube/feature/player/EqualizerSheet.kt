package com.edureminder.quicktube.feature.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.EqualizerSettings
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Built-in equalizer & bass boost bottom sheet with persistent DataStore settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EqualizerSheet(audioSessionId: Int, onDismiss: () -> Unit) {
    val settingsRepo = koinInject<SettingsRepository>()
    val appSettings by settingsRepo.settings.collectAsStateWithLifecycle(AppSettings())
    val saved = appSettings.equalizerSettings
    val scope = rememberCoroutineScope()

    val eq = remember(audioSessionId) {
        if (audioSessionId > 0) runCatching { Equalizer(0, audioSessionId) }.getOrNull() else null
    }
    val bass = remember(audioSessionId) {
        if (audioSessionId > 0) runCatching { BassBoost(0, audioSessionId) }.getOrNull() else null
    }
    DisposableEffect(eq, bass) {
        onDispose {
            runCatching { eq?.release() }
            runCatching { bass?.release() }
        }
    }

    val bandCount = remember(eq) { runCatching { eq?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0).coerceAtMost(8) }
    val minLevel = remember(eq) { runCatching { eq?.bandLevelRange?.getOrNull(0)?.toFloat() ?: -1500f }.getOrDefault(-1500f) }
    val maxLevel = remember(eq) { runCatching { eq?.bandLevelRange?.getOrNull(1)?.toFloat() ?: 1500f }.getOrDefault(1500f) }
    var enabled by remember(eq) { mutableStateOf(saved.enabled) }
    var selectedPreset by remember(eq) { mutableIntStateOf(saved.presetIndex) }
    val bandLevels = remember(eq) {
        mutableStateListOf<Float>().apply {
            repeat(bandCount) { idx ->
                val initial = saved.bandLevels.getOrNull(idx)?.toFloat()
                    ?: runCatching { eq?.getBandLevel(idx.toShort())?.toFloat() ?: 0f }.getOrDefault(0f)
                add(initial.coerceIn(minLevel, maxLevel))
            }
        }
    }
    var bassStrength by remember(bass) { mutableFloatStateOf(saved.bassStrength.toFloat().coerceIn(0f, 1000f)) }

    // Apply persisted values once the audio effect handles are ready.
    LaunchedEffect(eq, bass, saved) {
        enabled = saved.enabled
        selectedPreset = saved.presetIndex
        bassStrength = saved.bassStrength.toFloat().coerceIn(0f, 1000f)
        if (eq != null) {
            runCatching {
                eq.enabled = saved.enabled
                val presetCount = eq.numberOfPresets.toInt()
                if (saved.presetIndex in 0 until presetCount) {
                    eq.usePreset(saved.presetIndex.toShort())
                }
                for (b in 0 until bandCount) {
                    val level = saved.bandLevels.getOrNull(b)
                        ?: runCatching { eq.getBandLevel(b.toShort()).toInt() }.getOrDefault(0)
                    val clamped = level.toFloat().coerceIn(minLevel, maxLevel)
                    bandLevels[b] = clamped
                    if (saved.presetIndex !in 0 until presetCount && saved.bandLevels.size > b) {
                        eq.setBandLevel(b.toShort(), clamped.toInt().toShort())
                    }
                }
            }
        }
        if (bass != null) {
            runCatching {
                bass.enabled = saved.enabled
                bass.setStrength(saved.bassStrength.coerceIn(0, 1000).toShort())
            }
        }
    }

    fun persist(
        newEnabled: Boolean = enabled,
        newPreset: Int = selectedPreset,
        newBands: List<Int> = bandLevels.map { it.toInt() },
        newBass: Int = bassStrength.toInt(),
    ) {
        scope.launch {
            settingsRepo.update {
                it.copy(
                    equalizerSettings = EqualizerSettings(
                        enabled = newEnabled,
                        presetIndex = newPreset,
                        bandLevels = newBands,
                        bassStrength = newBass.coerceIn(0, 1000),
                    ),
                )
            }
        }
    }

    val presets = remember(eq) {
        val n = runCatching { eq?.numberOfPresets?.toInt() ?: 0 }.getOrDefault(0)
        (0 until n).mapNotNull { i -> runCatching { eq?.getPresetName(i.toShort()) }.getOrNull() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF17171A),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Equalizer", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (eq != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            enabled = false
                            selectedPreset = -1
                            bassStrength = 0f
                            for (b in 0 until bandCount) {
                                bandLevels[b] = 0f
                                runCatching { eq.setBandLevel(b.toShort(), 0) }
                            }
                            runCatching { eq.enabled = false }
                            runCatching { bass?.enabled = false; bass?.setStrength(0) }
                            persist(newEnabled = false, newPreset = -1, newBands = List(bandCount) { 0 }, newBass = 0)
                        }) { Text("Reset") }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { on ->
                                enabled = on
                                runCatching { eq.enabled = on }
                                runCatching { bass?.enabled = on }
                                persist(newEnabled = on)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (eq == null || bandCount == 0) {
                Text(
                    "Start playing a track to adjust the audio equalizer on this device.",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                if (presets.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(presets) { index, name ->
                            FilterChip(
                                selected = selectedPreset == index,
                                onClick = {
                                    enabled = true
                                    selectedPreset = index
                                    runCatching {
                                        eq.enabled = true
                                        eq.usePreset(index.toShort())
                                        for (b in 0 until bandCount) {
                                            bandLevels[b] = eq.getBandLevel(b.toShort()).toFloat()
                                        }
                                    }
                                    persist(newEnabled = true, newPreset = index, newBands = bandLevels.map { it.toInt() })
                                },
                                label = { Text(name) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                for (b in 0 until bandCount) {
                    val hz = runCatching { eq.getCenterFreq(b.toShort()) / 1000 }.getOrDefault(0)
                    val label = if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz"
                    val db = (bandLevels[b] / 100f).toInt()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                        Text(if (db > 0) "+$db dB" else "$db dB", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = bandLevels[b],
                        onValueChange = { v ->
                            bandLevels[b] = v
                            selectedPreset = -1
                            enabled = true
                            runCatching {
                                eq.enabled = true
                                eq.setBandLevel(b.toShort(), v.toInt().toShort())
                            }
                        },
                        onValueChangeFinished = { persist(newEnabled = true, newPreset = -1, newBands = bandLevels.map { it.toInt() }) },
                        valueRange = minLevel..maxLevel,
                    )
                }
                if (bass != null && runCatching { bass.strengthSupported }.getOrDefault(false)) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Bass boost", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                        Text("${(bassStrength / 10f).toInt()}%", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = bassStrength,
                        onValueChange = { v ->
                            bassStrength = v
                            enabled = true
                            runCatching {
                                bass.enabled = true
                                bass.setStrength(v.toInt().toShort())
                            }
                        },
                        onValueChangeFinished = { persist(newEnabled = true, newBass = bassStrength.toInt()) },
                        valueRange = 0f..1000f,
                    )
                }
            }
        }
    }
}
