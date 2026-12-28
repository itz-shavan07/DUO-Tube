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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Built-in equalizer & bass boost bottom sheet wired to the active Media3 audio session. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EqualizerSheet(audioSessionId: Int, onDismiss: () -> Unit) {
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

    var enabled by remember(eq) { mutableStateOf(eq?.enabled ?: false) }
    var selectedPreset by remember(eq) { mutableIntStateOf(runCatching { eq?.currentPreset?.toInt() ?: -1 }.getOrDefault(-1)) }
    val bandCount = remember(eq) { runCatching { eq?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0).coerceAtMost(8) }
    val minLevel = remember(eq) { runCatching { eq?.bandLevelRange?.getOrNull(0)?.toFloat() ?: -1500f }.getOrDefault(-1500f) }
    val maxLevel = remember(eq) { runCatching { eq?.bandLevelRange?.getOrNull(1)?.toFloat() ?: 1500f }.getOrDefault(1500f) }
    val bandLevels = remember(eq) {
        mutableStateListOf<Float>().apply {
            repeat(bandCount) { idx ->
                add(runCatching { eq?.getBandLevel(idx.toShort())?.toFloat() ?: 0f }.getOrDefault(0f))
            }
        }
    }
    var bassStrength by remember(bass) {
        mutableFloatStateOf(runCatching { bass?.roundedStrength?.toFloat() ?: 0f }.getOrDefault(0f))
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
                    Switch(
                        checked = enabled,
                        onCheckedChange = { on ->
                            enabled = on
                            runCatching { eq.enabled = on }
                            runCatching { bass?.enabled = on }
                        },
                    )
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
                        valueRange = 0f..1000f,
                    )
                }
            }
        }
    }
}
