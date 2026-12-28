package com.edureminder.quicktube.feature.player

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.common.LrcParser
import com.edureminder.quicktube.core.common.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Synced `.lrc` lyrics sheet with sidecar auto-load, file picker, auto-scroll, and tap-to-seek. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsSheet(
    mediaUri: String?,
    positionMs: Long,
    accent: Color,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lines by remember(mediaUri) { mutableStateOf<List<LyricLine>>(emptyList()) }
    var sourceLabel by remember(mediaUri) { mutableStateOf<String?>(null) }

    // Automatically check for a sidecar .lrc file next to local audio files.
    LaunchedEffect(mediaUri) {
        val loaded = withContext(Dispatchers.IO) {
            val uri = mediaUri?.takeIf { it.startsWith("file:") } ?: return@withContext null
            val path = runCatching { Uri.parse(uri).path }.getOrNull() ?: return@withContext null
            val audioFile = File(path)
            val sidecar = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (sidecar.exists() && sidecar.length() <= 512_000L) {
                runCatching { sidecar.name to LrcParser.parse(sidecar.readText(Charsets.UTF_8)) }.getOrNull()
            } else null
        }
        if (loaded != null && loaded.second.isNotEmpty()) {
            sourceLabel = loaded.first
            lines = loaded.second
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > 512_000) emptyList()
                        else LrcParser.parse(bytes.toString(Charsets.UTF_8))
                    }.orEmpty()
                }.getOrDefault(emptyList())
            }
            if (parsed.isEmpty()) {
                Toast.makeText(context, "No synced timestamps found in this file", Toast.LENGTH_SHORT).show()
            } else {
                lines = parsed
                sourceLabel = "Loaded .lrc file"
            }
        }
    }

    val activeIndex = remember(lines, positionMs) { LrcParser.findActiveIndex(lines, positionMs) }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && activeIndex < lines.size) {
            runCatching { listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0)) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF17171A),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.75f).padding(horizontal = 20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Lyrics", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    sourceLabel?.let {
                        Text(it, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                TextButton(onClick = { picker.launch(arrayOf("text/*", "application/octet-stream")) }) {
                    Text(if (lines.isEmpty()) "Load .lrc" else "Change .lrc", color = accent.lighten())
                }
            }
            Spacer(Modifier.height(8.dp))
            if (lines.isEmpty()) {
                Text(
                    "Place a matching .lrc file next to this song, or tap \"Load .lrc\" to open synced lyrics from your device. Tap any lyric line to seek.",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 16.dp),
                )
            } else {
                LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                    itemsIndexed(lines, key = { i, l -> "$i:${l.timeMs}" }) { i, line ->
                        val active = i == activeIndex
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { onSeek(line.timeMs) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                Format.duration(line.timeMs / 1000),
                                color = if (active) accent.lighten() else Color.White.copy(alpha = 0.35f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                            Text(
                                line.text,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.55f),
                                style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}
