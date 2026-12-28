package com.edureminder.quicktube.feature.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.common.LrcParser
import com.edureminder.quicktube.core.common.LyricLine
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class QuotePalette(val name: String, val start: Color, val end: Color)

private val quotePalettes = listOf(
    QuotePalette("Midnight", Color(0xFF141E30), Color(0xFF243B55)),
    QuotePalette("Sunset", Color(0xFF42275A), Color(0xFF734B6D)),
    QuotePalette("Emerald", Color(0xFF0F2027), Color(0xFF2C5364)),
    QuotePalette("Rose", Color(0xFF3E1E2B), Color(0xFF8E244D)),
    QuotePalette("OLED", Color(0xFF08080A), Color(0xFF1E1E26)),
)

/** Synced `.lrc` lyrics sheet with sidecar auto-load, file picker, auto-scroll, tap-to-seek, and styled Lyric Quote Card sharing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsSheet(
    mediaUri: String?,
    positionMs: Long,
    accent: Color,
    trackTitle: String = "",
    trackArtist: String = "",
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lines by remember(mediaUri) { mutableStateOf<List<LyricLine>>(emptyList()) }
    var sourceLabel by remember(mediaUri) { mutableStateOf<String?>(null) }
    var quoteMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Int>() }
    var showQuotePreview by remember { mutableStateOf(false) }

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
                selected.clear()
                quoteMode = false
            }
        }
    }

    val activeIndex = remember(lines, positionMs) { LrcParser.findActiveIndex(lines, positionMs) }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, quoteMode) {
        if (!quoteMode && activeIndex >= 0 && activeIndex < lines.size) {
            runCatching { listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0)) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF17171A),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.78f).padding(horizontal = 20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (quoteMode) "Pick lyric quote (${selected.size}/4)" else "Lyrics",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    sourceLabel?.let {
                        Text(it, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (lines.isNotEmpty()) {
                    TextButton(onClick = {
                        quoteMode = !quoteMode
                        if (!quoteMode) selected.clear()
                    }) {
                        Text(if (quoteMode) "Done" else "Quote card", color = accent.lighten())
                    }
                }
                TextButton(onClick = { picker.launch(arrayOf("text/*", "application/octet-stream")) }) {
                    Text(if (lines.isEmpty()) "Load .lrc" else "Change", color = accent.lighten())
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
                        val picked = i in selected
                        val bg by animateColorAsState(
                            if (picked) accent.copy(alpha = 0.28f) else Color.Transparent,
                            label = "lyricPick",
                        )
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg)
                                .clickable {
                                    if (quoteMode) {
                                        if (picked) selected.remove(i)
                                        else if (selected.size < 4) selected.add(i)
                                        else Toast.makeText(context, "Select up to 4 lines", Toast.LENGTH_SHORT).show()
                                    } else {
                                        onSeek(line.timeMs)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                Format.duration(line.timeMs / 1000),
                                color = if (active || picked) accent.lighten() else Color.White.copy(alpha = 0.35f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                            Text(
                                line.text,
                                color = if (active || picked) Color.White else Color.White.copy(alpha = 0.55f),
                                style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                fontWeight = if (active || picked) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            if (quoteMode && picked) {
                                Icon(QtIcons.CheckCircle, null, tint = accent.lighten(), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (quoteMode && selected.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = { selected.clear() }, modifier = Modifier.weight(1f)) {
                            Text("Clear", color = Color.White)
                        }
                        Button(onClick = { showQuotePreview = true }, modifier = Modifier.weight(1f)) {
                            Icon(QtIcons.Share, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create card")
                        }
                    }
                }
            }
        }
    }

    if (showQuotePreview && selected.isNotEmpty()) {
        val quoteLines = selected.sorted().mapNotNull { lines.getOrNull(it)?.text }
        LyricQuoteCardDialog(
            quoteLines = quoteLines,
            trackTitle = trackTitle.ifBlank { "Now Playing" },
            trackArtist = trackArtist.ifBlank { "DUO Tube" },
            onDismiss = { showQuotePreview = false },
            onShareText = {
                val text = buildString {
                    append("\"")
                    append(quoteLines.joinToString("\n"))
                    append("\"\n— ")
                    append(trackTitle.ifBlank { "Music" })
                    if (trackArtist.isNotBlank()) append(" · $trackArtist")
                }
                runCatching {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                            "Share lyric quote",
                        ),
                    )
                }
            },
            onSaveAndShareImage = { palette ->
                scope.launch {
                    val uri = withContext(Dispatchers.IO) {
                        exportQuoteCard(context, quoteLines, trackTitle, trackArtist, palette)
                    }
                    if (uri == null) {
                        Toast.makeText(context, "Couldn't export quote card", Toast.LENGTH_SHORT).show()
                    } else {
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "Share quote card"))
                        }
                        showQuotePreview = false
                    }
                }
            },
        )
    }
}

@Composable
private fun LyricQuoteCardDialog(
    quoteLines: List<String>,
    trackTitle: String,
    trackArtist: String,
    onDismiss: () -> Unit,
    onShareText: () -> Unit,
    onSaveAndShareImage: (QuotePalette) -> Unit,
) {
    var paletteIndex by remember { mutableIntStateOf(0) }
    val palette = quotePalettes[paletteIndex]
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF16161B)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Lyric Quote Card", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(palette.start, palette.end)))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                    .padding(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("“", color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        quoteLines.joinToString("\n"),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(trackTitle, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(trackArtist, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(QtIcons.MusicNote, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(quotePalettes) { i, p ->
                    FilterChip(
                        selected = i == paletteIndex,
                        onClick = { paletteIndex = i },
                        label = { Text(p.name) },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onShareText, modifier = Modifier.weight(1f)) { Text("Text", color = Color.White) }
                Button(onClick = { onSaveAndShareImage(palette) }, modifier = Modifier.weight(1f)) { Text("Share card") }
            }
        }
    }
}

private fun exportQuoteCard(
    context: Context,
    quoteLines: List<String>,
    title: String,
    artist: String,
    palette: QuotePalette,
): Uri? = runCatching {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), palette.start.toArgb(), palette.end.toArgb(), Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val cardRect = RectF(72f, 200f, w - 72f, h - 200f)
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(40, 255, 255, 255) }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = android.graphics.Color.argb(80, 255, 255, 255)
    }
    canvas.drawRoundRect(cardRect, 56f, 56f, cardPaint)
    canvas.drawRoundRect(cardRect, 56f, 56f, borderPaint)

    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 62f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val quoteText = "“${quoteLines.joinToString("\n")}”"
    val layout = StaticLayout.Builder.obtain(quoteText, 0, quoteText.length, textPaint, (w - 260))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(14f, 1.15f)
        .build()
    canvas.save()
    canvas.translate(130f, 340f)
    layout.draw(canvas)
    canvas.restore()

    val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 42f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(title.ifBlank { "Now Playing" }.take(38), 130f, h - 320f, metaPaint)
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(190, 255, 255, 255)
        textSize = 34f
    }
    canvas.drawText(artist.ifBlank { "DUO Tube" }.take(44), 130f, h - 268f, subPaint)
    canvas.drawText("DUO Tube", w - 300f, h - 268f, subPaint)

    val name = "duo_quote_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DUO Tube")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
        context.contentResolver.openOutputStream(uri)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        uri
    } else {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "DUO Tube").apply { mkdirs() }
        val file = File(dir, name)
        file.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}.getOrNull()
