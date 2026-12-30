package com.edureminder.quicktube.feature.player

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.compose.PlayerSurface
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.common.LrcParser
import com.edureminder.quicktube.core.common.LyricLine
import com.edureminder.quicktube.core.data.MediaRepository
import com.edureminder.quicktube.core.data.SavedVideosRepository
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtChip
import com.edureminder.quicktube.core.designsystem.QtEqualizerBars
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.designsystem.qtIsReducedMotion
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.media.OnlineAudio
import com.edureminder.quicktube.core.media.PlayItem
import com.edureminder.quicktube.core.media.PlayerController
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.model.SavedVideo
import com.edureminder.quicktube.core.ui.DuoBrandedLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * Resso-style vertical swipe Music Player:
 * - VerticalPager (reusing a single Media3 ExoPlayer instance — safe for 4GB–6GB RAM devices).
 * - Dynamic frosted-glass gradient backdrop extracted from album artwork.
 * - Top-center `Song | MV` pill toggle switching audio ↔ music video at the exact same timestamp.
 * - Inline auto-scrolling synced `.lrc` lyrics panel with tap-to-seek and Quote Card sheet access.
 * - Prominent `Up Next` preview pill opening the reorderable queue sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlayerScreen(onBack: () -> Unit) {
    val controller = koinInject<PlayerController>()
    val sheet = koinInject<DownloadSheetController>()
    val mediaRepo = koinInject<MediaRepository>()
    val savedRepo = koinInject<SavedVideosRepository>()
    val state by controller.state.collectAsStateWithLifecycle()
    val player by controller.player.collectAsStateWithLifecycle()
    val sleepAt by controller.sleep.collectAsStateWithLifecycle()
    val current = state.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)
    LaunchedEffect(current == null) { if (current == null) onBack() }
    if (current == null) return

    val accent = rememberArtworkColor(current.artwork)
    val base by animateColorAsState(accent, tween(700), label = "accent")
    var queueOpen by remember { mutableStateOf(false) }
    var saveOpen by remember { mutableStateOf(false) }
    var eqOpen by remember { mutableStateOf(false) }
    var lyricsSheetOpen by remember { mutableStateOf(false) }
    var inlineLyrics by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var creditsOpen by remember { mutableStateOf(false) }
    var mode by remember(current.id) {
        mutableStateOf(if (current.isVideo && !state.audioOnly) MusicPlaybackMode.MV else MusicPlaybackMode.SONG)
    }
    var switchingMode by remember { mutableStateOf(false) }
    com.edureminder.quicktube.core.playerui.BindVolumeStreamEffect()
    com.edureminder.quicktube.core.playerui.KeepScreenOnWhilePlaying(mode == MusicPlaybackMode.MV && state.isPlaying && controller.prefs.keepScreenOn)

    val page = current.historyKey
    val likedFlow = remember(page) { if (page != null) savedRepo.isSaved(page) else flowOf(false) }
    val isLiked by likedFlow.collectAsStateWithLifecycle(false)

    // Sidecar .lrc lyrics loaded off the UI thread for the inline lyrics panel.
    var lrcLines by remember(current.uri) { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lrcSource by remember(current.uri) { mutableStateOf<String?>(null) }
    LaunchedEffect(current.uri) {
        val loaded = withContext(Dispatchers.IO) { loadLocalLrcLines(current.uri) }
        lrcSource = loaded?.first
        lrcLines = loaded?.second.orEmpty()
    }

    val queueItems = state.queue.ifEmpty { listOf(current) }
    val safeIndex = state.index.coerceIn(0, (queueItems.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeIndex, pageCount = { queueItems.size })

    // Keep pager aligned when the player advances automatically (or via Next/Prev/Queue).
    LaunchedEffect(safeIndex, queueItems.size) {
        if (pagerState.currentPage != safeIndex && !pagerState.isScrollInProgress) {
            runCatching { pagerState.animateScrollToPage(safeIndex) }
        }
    }
    // Advance playback when the user swipes vertically to a new track.
    LaunchedEffect(pagerState.settledPage, queueItems.size) {
        val target = pagerState.settledPage
        if (target != state.index && target in queueItems.indices && state.queue.size > 1) {
            mode = MusicPlaybackMode.SONG
            controller.skipTo(target)
        }
    }

    fun switchMode(target: MusicPlaybackMode) {
        if (switchingMode || target == mode) return
        val pageUrl = current.historyKey
        if (pageUrl == null) {
            Toast.makeText(ctx, "Music Video switch is available for streaming tracks", Toast.LENGTH_SHORT).show()
            return
        }
        val pos = controller.currentPositionMs.coerceAtLeast(state.positionMs)
        if (target == MusicPlaybackMode.SONG) {
            switchingMode = true
            val audioItem = OnlineAudio.item(pageUrl, current.title, current.artist, current.artwork)
            controller.replaceCurrentItem(audioItem, positionMs = pos, audioOnly = true)
            mode = MusicPlaybackMode.SONG
            switchingMode = false
        } else {
            switchingMode = true
            scope.launch {
                val details = runCatching { mediaRepo.details(pageUrl) }.getOrNull()
                val mvStream = details?.let(::resolveMvStream)
                if (mvStream != null) {
                    val mvItem = PlayItem(
                        id = current.id, // keep "music:" prefix so AppNavHost stays inside MusicPlayerScreen
                        uri = mvStream.first,
                        title = current.title,
                        artist = current.artist,
                        artwork = current.artwork,
                        isVideo = true,
                        audioUri = mvStream.second,
                        startPositionMs = pos,
                        historyKey = pageUrl,
                    )
                    controller.replaceCurrentItem(mvItem, positionMs = pos, audioOnly = false)
                    mode = MusicPlaybackMode.MV
                    inlineLyrics = false
                } else {
                    Toast.makeText(ctx, "No Music Video stream available for this track", Toast.LENGTH_SHORT).show()
                }
                switchingMode = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0E))) {
        // Dynamic frosted artwork backdrop
        AsyncImage(
            current.artwork,
            null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (Build.VERSION.SDK_INT >= 31) 0.78f else 0.34f
                    scaleX = 1.32f
                    scaleY = 1.32f
                }
                .blur(90.dp),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to base.copy(alpha = 0.56f),
                    0.50f to base.copy(alpha = 0.30f),
                    1f to Color.Black.copy(alpha = 0.94f),
                ),
            ),
        )

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
        ) {
            // Top bar with Song / MV pill toggle & Background audio icon
            TopBar(
                mode = mode,
                switchingMode = switchingMode,
                onBack = onBack,
                onSelectMode = ::switchMode,
                onBackgroundAudio = {
                    if (mode == MusicPlaybackMode.MV) switchMode(MusicPlaybackMode.SONG)
                    controller.setAudioOnly(true)
                    Toast.makeText(ctx, "Background audio mode active — safe to minimize", Toast.LENGTH_SHORT).show()
                },
                onMore = { menuOpen = true },
            )

            // Resso-style vertical swipe area reusing a single player instance
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { pageIdx ->
                    val item = queueItems[pageIdx]
                    val isCurrent = pageIdx == safeIndex
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when {
                            isCurrent && mode == MusicPlaybackMode.MV && !state.audioOnly -> {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .shadow(20.dp, RoundedCornerShape(22.dp))
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color.Black)
                                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PlayerSurface(player = player, modifier = Modifier.fillMaxSize())
                                    if (state.isBuffering || switchingMode) {
                                        DuoBrandedLoader(compact = true, modifier = Modifier.align(Alignment.Center))
                                    }
                                }
                            }
                            isCurrent && inlineLyrics -> {
                                InlineLyricsPanel(
                                    lines = lrcLines,
                                    sourceLabel = lrcSource,
                                    positionMs = state.positionMs,
                                    accent = base,
                                    onSeek = controller::seekTo,
                                    onOpenFullSheet = { lyricsSheetOpen = true },
                                    onClose = { inlineLyrics = false },
                                )
                            }
                            else -> {
                                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    val side = minOf(maxWidth * 0.88f, maxHeight * 0.84f, 340.dp)
                                    VinylArtworkCard(
                                        item = item,
                                        playing = isCurrent && state.isPlaying,
                                        buffering = isCurrent && (state.isBuffering || switchingMode),
                                        modifier = Modifier.size(side),
                                        onTap = { if (isCurrent) controller.togglePlay() else controller.skipTo(pageIdx) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Track info + Like button
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        current.title,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        current.artist.ifBlank { "DUO Tube Music" },
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                RoundButton(
                    icon = if (isLiked) QtIcons.Favorite else QtIcons.FavoriteBorder,
                    label = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) Color(0xFFFF4D7D) else Color.White,
                    onClick = {
                        if (page != null) {
                            scope.launch {
                                if (isLiked) savedRepo.remove(listOf(page))
                                else {
                                    savedRepo.save(SavedVideo(page, current.title, current.artwork, current.artist, state.durationMs / 1000L))
                                    Toast.makeText(ctx, "Saved to Liked Music", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                )
            }

            // Compact inline lyrics preview strip (tap to open interactive synced panel)
            if (mode == MusicPlaybackMode.SONG && !inlineLyrics) {
                val activeIdx = remember(lrcLines, state.positionMs) { LrcParser.findActiveIndex(lrcLines, state.positionMs) }
                val previewText = when {
                    activeIdx in lrcLines.indices -> lrcLines[activeIdx].text
                    lrcLines.isNotEmpty() -> lrcLines.first().text
                    else -> "Tap for synced lyrics · load .lrc"
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .liquidGlass(RoundedCornerShape(14.dp), QtGlassIntensity.SUBTLE)
                        .pressable(scaleDown = 0.985f, onClick = { inlineLyrics = true })
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(QtIcons.Lyrics, null, tint = base.lighten(), modifier = Modifier.size(16.dp))
                    Text(
                        previewText,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            SeekBar(state.positionMs, state.durationMs, state.bufferedMs, onSeek = controller::seekTo)
            Spacer(Modifier.height(10.dp))
            Controls(
                playing = state.isPlaying,
                buffering = state.isBuffering || switchingMode,
                shuffle = state.shuffle,
                repeat = state.repeatMode,
                accent = base,
                onPlay = controller::togglePlay,
                onNext = controller::next,
                onPrevious = controller::previous,
                onShuffle = { controller.setShuffle(!state.shuffle) },
                onRepeat = {
                    controller.setRepeat(
                        when (state.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        },
                    )
                },
            )
            state.error?.let {
                Text(it, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }

            // Bottom quick bar: Lyrics, Prominent Up Next preview, Download, Share
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundButton(
                    icon = QtIcons.Lyrics,
                    label = "Lyrics",
                    size = 40,
                    tint = if (inlineLyrics) base.lighten() else Color.White,
                    onClick = { if (mode == MusicPlaybackMode.SONG) inlineLyrics = !inlineLyrics else lyricsSheetOpen = true },
                )
                Row(
                    Modifier
                        .weight(1f)
                        .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED, tint = base)
                        .pressable(scaleDown = 0.96f, onClick = { queueOpen = true })
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val next = state.queue.getOrNull(state.index + 1)
                    if (next?.artwork != null) {
                        AsyncImage(
                            next.artwork,
                            null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)),
                        )
                    } else {
                        Icon(QtIcons.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        if (next != null) "Up next · ${next.title}" else "Up next (${state.queue.size})",
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                if (page != null) {
                    RoundButton(QtIcons.Download, "Download", { sheet.open(page) }, size = 40)
                    RoundButton(QtIcons.Share, "Share", {
                        runCatching {
                            ctx.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain")
                                        .putExtra(Intent.EXTRA_TEXT, "${current.title} — ${current.artist}\n$page"),
                                    "Share track",
                                ),
                            )
                        }
                    }, size = 40)
                }
            }
        }
    }

    if (eqOpen) EqualizerSheet(controller.audioSessionId) { eqOpen = false }
    if (lyricsSheetOpen) LyricsSheet(
        mediaUri = current.uri,
        positionMs = state.positionMs,
        accent = base,
        trackTitle = current.title,
        trackArtist = current.artist,
        onSeek = controller::seekTo,
        onDismiss = { lyricsSheetOpen = false },
    )
    if (saveOpen && page != null) {
        com.edureminder.quicktube.core.playerui.SaveToPlaylistSheet(
            MediaItem(url = page, title = current.title, thumbnail = current.artwork, uploader = current.artist),
            isMusic = true,
        ) { saveOpen = false }
    }

    if (menuOpen) ModalBottomSheet(
        onDismissRequest = { menuOpen = false },
        containerColor = Color(0xFF17171A),
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                current.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Text(
                "Swipe up/down to switch tracks · Speed ${state.speed}x · Sleep ${formatSleepLabel(sleepAt)}",
                color = Color.White.copy(alpha = 0.65f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text("Playback speed", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(musicSpeedOptions) { spd ->
                    QtChip("${spd}x", state.speed == spd, { controller.setSpeed(spd) })
                }
            }
            Spacer(Modifier.height(6.dp))
            TrackMenuRow(QtIcons.Lyrics, "Full lyrics & quote card") { menuOpen = false; lyricsSheetOpen = true }
            TrackMenuRow(QtIcons.Equalizer, "Equalizer & audio effects") { menuOpen = false; eqOpen = true }
            if (page != null) {
                TrackMenuRow(QtIcons.PlaylistAdd, "Save to playlist") { menuOpen = false; saveOpen = true }
                TrackMenuRow(QtIcons.Download, "Download audio / video") { menuOpen = false; sheet.open(page) }
            }
            TrackMenuRow(QtIcons.Info, "Song credits") { menuOpen = false; creditsOpen = true }
            TrackMenuRow(QtIcons.Timer, "Sleep timer · 15 min") {
                controller.setSleep(System.currentTimeMillis() + 15 * 60_000L)
                Toast.makeText(ctx, "Sleep timer set for 15 minutes", Toast.LENGTH_SHORT).show()
                menuOpen = false
            }
            TrackMenuRow(QtIcons.Timer, "Sleep timer · 30 min") {
                controller.setSleep(System.currentTimeMillis() + 30 * 60_000L)
                Toast.makeText(ctx, "Sleep timer set for 30 minutes", Toast.LENGTH_SHORT).show()
                menuOpen = false
            }
            TrackMenuRow(QtIcons.Timer, "Sleep timer · End of track") {
                controller.setSleep(PlayerController.SLEEP_END_OF_ITEM)
                Toast.makeText(ctx, "Playback will pause after this track", Toast.LENGTH_SHORT).show()
                menuOpen = false
            }
            if (sleepAt != PlayerController.SLEEP_OFF) {
                TrackMenuRow(QtIcons.Close, "Turn off sleep timer") {
                    controller.setSleep(PlayerController.SLEEP_OFF)
                    Toast.makeText(ctx, "Sleep timer cleared", Toast.LENGTH_SHORT).show()
                    menuOpen = false
                }
            }
        }
    }

    if (creditsOpen) AlertDialog(
        onDismissRequest = { creditsOpen = false },
        title = { Text("Song credits") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Title: ${current.title}")
                Text("Artist / Channel: ${current.artist.ifBlank { "Unknown" }}")
                if (state.durationMs > 0) Text("Duration: ${Format.duration(state.durationMs / 1000)}")
                Text("Mode: ${if (mode == MusicPlaybackMode.MV) "Music Video" else "Audio-only"}")
                Text("Source: ${if (page != null) "Online stream" else "On-device library"}")
            }
        },
        confirmButton = { TextButton(onClick = { creditsOpen = false }) { Text("Close") } },
    )

    if (queueOpen) ModalBottomSheet(
        onDismissRequest = { queueOpen = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        containerColor = Color(0xFF17171A),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Up next (${state.queue.size})", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (state.index < state.queue.lastIndex) {
                TextButton(onClick = controller::clearUpcoming) { Text("Clear upcoming", color = accent.lighten()) }
            }
        }
        val list = rememberLazyListState(initialFirstVisibleItemIndex = state.index.coerceAtLeast(0))
        LazyColumn(state = list, modifier = Modifier.fillMaxHeight(0.7f)) {
            itemsIndexed(state.queue, key = { i, it -> "$i:${it.id}" }) { i, item ->
                QueueRow(
                    item = item,
                    playing = i == state.index,
                    accent = base,
                    canMoveUp = i > 0,
                    canMoveDown = i < state.queue.lastIndex,
                    onMoveUp = { controller.moveInQueue(i, i - 1) },
                    onMoveDown = { controller.moveInQueue(i, i + 1) },
                    onRemove = { controller.removeFromQueue(i) },
                    onClick = { controller.skipTo(i) },
                )
            }
        }
    }
}

@Composable
private fun TopBar(
    mode: MusicPlaybackMode,
    switchingMode: Boolean,
    onBack: () -> Unit,
    onSelectMode: (MusicPlaybackMode) -> Unit,
    onBackgroundAudio: () -> Unit,
    onMore: () -> Unit,
) {
    val ex = LocalQtExtras.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(QtIcons.ExpandMore, "Minimize to mini player", onBack, size = 40)
        Spacer(Modifier.weight(1f))
        // Clean pill-shaped Song | MV toggle
        Row(
            Modifier
                .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(MusicPlaybackMode.SONG to "Song", MusicPlaybackMode.MV to "MV").forEach { (m, label) ->
                val selected = mode == m
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) ex.brand else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                        .pressable(scaleDown = 0.94f, haptic = true) { if (!switchingMode) onSelectMode(m) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        RoundButton(QtIcons.Headphones, "Background audio mode", onBackgroundAudio, size = 40)
        Spacer(Modifier.width(6.dp))
        RoundButton(QtIcons.MoreVert, "More", onMore, size = 40)
    }
}

@Composable
private fun InlineLyricsPanel(
    lines: List<LyricLine>,
    sourceLabel: String?,
    positionMs: Long,
    accent: Color,
    onSeek: (Long) -> Unit,
    onOpenFullSheet: () -> Unit,
    onClose: () -> Unit,
) {
    val activeIdx = remember(lines, positionMs) { LrcParser.findActiveIndex(lines, positionMs) }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lines.size) {
            runCatching { listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
            .liquidGlass(RoundedCornerShape(24.dp), QtGlassIntensity.ELEVATED)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Synced lyrics", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                sourceLabel?.let { Text(it, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall) }
            }
            TextButton(onClick = onOpenFullSheet) { Text("Load .lrc / Quote", color = accent.lighten()) }
            TextButton(onClick = onClose) { Text("Cover", color = Color.White.copy(alpha = 0.8f)) }
        }
        Spacer(Modifier.height(6.dp))
        if (lines.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(QtIcons.Lyrics, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(44.dp))
                Text(
                    "Lyrics not available yet",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    "Place a matching .lrc file beside this song or tap Load .lrc to sync lyrics with tap-to-seek.",
                    color = Color.White.copy(alpha = 0.68f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp),
                )
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                itemsIndexed(lines, key = { i, l -> "$i:${l.timeMs}" }) { i, line ->
                    val isActive = i == activeIdx
                    val scale by animateFloatAsState(if (isActive) 1.03f else 0.98f, tween(180), label = "lyricScale")
                    Text(
                        line.text,
                        color = if (isActive) Color.White else Color.White.copy(alpha = 0.48f),
                        style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSeek(line.timeMs) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VinylArtworkCard(
    item: PlayItem,
    playing: Boolean,
    buffering: Boolean,
    modifier: Modifier,
    onTap: () -> Unit,
) {
    val reduced = qtIsReducedMotion()
    val scale by animateFloatAsState(if (playing) 1f else 0.90f, spring(dampingRatio = 0.65f, stiffness = 320f), label = "artScale")
    val spin = if (playing && !reduced) {
        rememberInfiniteTransition(label = "vinylSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
            label = "vinylAngle",
        ).value
    } else 0f

    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(24.dp, RoundedCornerShape(32.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xFF1F1F26))
            .border(1.2.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(32.dp))
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            item.artwork,
            transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(220)) },
            label = "cover",
        ) { art ->
            AsyncImage(
                art,
                null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    if (playing && !reduced) {
                        rotationZ = kotlin.math.sin(Math.toRadians(spin.toDouble())).toFloat() * 1.6f
                    }
                },
            )
        }
        if (playing && !buffering) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                QtEqualizerBars(playing = true, color = Color.White, barCount = 3, height = 14.dp)
            }
        }
        if (buffering) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)), contentAlignment = Alignment.Center) {
                DuoBrandedLoader(compact = true)
            }
        }
    }
}

@Composable
private fun TrackMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit, size: Int = 44, tint: Color = Color.White) {
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.85.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .pressable(scaleDown = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size((size * 0.52f).dp)) }
}

@Composable
private fun SeekBar(position: Long, duration: Long, buffered: Long, onSeek: (Long) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    var width by remember { mutableFloatStateOf(1f) }
    val track by animateDpAsState(if (dragging != null) 12.dp else 6.dp, label = "track")
    val fraction = dragging ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Column {
        Box(
            Modifier.fillMaxWidth().height(28.dp).onSizeChanged { width = it.width.toFloat() }
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = (it.x / width).coerceIn(0f, 1f) },
                        onDragEnd = { dragging?.let { f -> onSeek((f * duration).toLong()) }; dragging = null },
                        onDragCancel = { dragging = null },
                    ) { change, _ -> dragging = (change.position.x / width).coerceIn(0f, 1f) }
                }
                .pointerInput(duration) { detectTapGestures { onSeek(((it.x / width).coerceIn(0f, 1f) * duration).toLong()) } },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(track).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))) {
                if (duration > 0) Box(Modifier.fillMaxWidth((buffered.toFloat() / duration).coerceIn(0f, 1f)).fillMaxHeight().background(Color.White.copy(alpha = 0.18f)))
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(Color.White))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(
                Format.duration(((dragging?.times(duration))?.toLong() ?: position) / 1000),
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (duration > 0) Format.duration(duration / 1000) else "--:--",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun Controls(
    playing: Boolean,
    buffering: Boolean,
    shuffle: Boolean,
    repeat: Int,
    accent: Color,
    onPlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        ToggleIcon(QtIcons.Shuffle, "Shuffle", shuffle, onShuffle)
        Icon(
            QtIcons.SkipPrevious,
            "Previous",
            tint = Color.White,
            modifier = Modifier.size(52.dp).clip(CircleShape).pressable(scaleDown = 0.85f, onClick = onPrevious).padding(8.dp),
        )
        val corner by animateDpAsState(if (playing) 24.dp else 38.dp, spring(dampingRatio = 0.6f), label = "corner")
        Box(
            Modifier.size(76.dp).shadow(12.dp, RoundedCornerShape(corner)).clip(RoundedCornerShape(corner)).background(Color.White)
                .pressable(scaleDown = 0.9f, onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            if (buffering && !playing) {
                DuoBrandedLoader(compact = true)
            } else {
                Icon(
                    if (playing) QtIcons.Pause else QtIcons.Play,
                    if (playing) "Pause" else "Play",
                    tint = Color(0xFF111114),
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Icon(
            QtIcons.SkipNext,
            "Next",
            tint = Color.White,
            modifier = Modifier.size(52.dp).clip(CircleShape).pressable(scaleDown = 0.85f, onClick = onNext).padding(8.dp),
        )
        ToggleIcon(if (repeat == Player.REPEAT_MODE_ONE) QtIcons.RepeatOne else QtIcons.Repeat, "Repeat", repeat != Player.REPEAT_MODE_OFF, onRepeat)
    }
}

@Composable
private fun ToggleIcon(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).pressable(scaleDown = 0.85f, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (on) Color.White else Color.White.copy(alpha = 0.5f), modifier = Modifier.size(24.dp))
        if (on) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(4.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun QueueRow(
    item: PlayItem,
    playing: Boolean,
    accent: Color,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(if (playing) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .pressable(scaleDown = 0.98f, role = null, onClick = onClick).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(item.artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF26262B)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                item.title,
                color = if (playing) accent.lighten() else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (playing) FontWeight.Bold else FontWeight.Medium,
            )
            if (item.artist.isNotBlank()) Text(item.artist, color = Color.White.copy(alpha = 0.6f), maxLines = 1, style = MaterialTheme.typography.bodySmall)
        }
        if (playing) {
            Icon(QtIcons.Equalizer, "Playing", tint = accent.lighten(), modifier = Modifier.size(20.dp).padding(end = 4.dp))
        }
        if (canMoveUp) {
            Icon(
                QtIcons.ExpandMore,
                "Move up",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(32.dp).clip(CircleShape).graphicsLayer { rotationZ = 180f }
                    .pressable(scaleDown = 0.85f, onClick = onMoveUp).padding(6.dp),
            )
        }
        if (canMoveDown) {
            Icon(
                QtIcons.ExpandMore,
                "Move down",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(32.dp).clip(CircleShape)
                    .pressable(scaleDown = 0.85f, onClick = onMoveDown).padding(6.dp),
            )
        }
        Icon(
            QtIcons.Close,
            "Remove from queue",
            tint = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size(32.dp).clip(CircleShape)
                .pressable(scaleDown = 0.85f, onClick = onRemove).padding(7.dp),
        )
    }
}

@Composable
private fun rememberArtworkColor(url: String?): Color {
    val context = LocalContext.current
    var color by remember(url) { mutableStateOf(Color(0xFF3A3A44)) }
    LaunchedEffect(url) {
        if (url == null) return@LaunchedEffect
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                coil3.SingletonImageLoader.get(context)
                    .execute(ImageRequest.Builder(context).data(url).size(64).allowHardware(false).build())
                    .image?.toBitmap()
            }.getOrNull()
        } ?: return@LaunchedEffect
        color = withContext(Dispatchers.Default) { dominant(bitmap) }
    }
    return color
}

private fun dominant(b: Bitmap): Color {
    var best = 0f; var pick = 0
    var r = 0L; var g = 0L; var bl = 0L; var n = 0
    val hsv = FloatArray(3)
    val step = maxOf(1, minOf(b.width, b.height) / 24)
    for (y in 0 until b.height step step) for (x in 0 until b.width step step) {
        val p = b.getPixel(x, y)
        android.graphics.Color.colorToHSV(p, hsv)
        val score = hsv[1] * (1f - kotlin.math.abs(hsv[2] - 0.6f))
        if (score > best) { best = score; pick = p }
        r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; bl += p and 0xFF; n++
    }
    val c = if (best > 0.25f) pick else android.graphics.Color.rgb((r / n).toInt(), (g / n).toInt(), (bl / n).toInt())
    android.graphics.Color.colorToHSV(c, hsv)
    hsv[2] = hsv[2].coerceIn(0.35f, 0.7f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

internal fun Color.lighten() = Color(red + (1 - red) * 0.45f, green + (1 - green) * 0.45f, blue + (1 - blue) * 0.45f)
