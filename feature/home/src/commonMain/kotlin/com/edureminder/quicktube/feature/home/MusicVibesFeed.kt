package com.edureminder.quicktube.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.data.SavedVideosRepository
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.data.SubscriptionRepository
import com.edureminder.quicktube.core.data.YouTubeAccountRepository
import com.edureminder.quicktube.core.data.YouTubeAccountState
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtAnimatedDownloadIcon
import com.edureminder.quicktube.core.designsystem.QtAnimatedLikeIcon
import com.edureminder.quicktube.core.designsystem.QtAnimatedPlayPauseIcon
import com.edureminder.quicktube.core.designsystem.QtAnimatedSubscribePill
import com.edureminder.quicktube.core.designsystem.QtChip
import com.edureminder.quicktube.core.designsystem.QtEqualizerBars
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.designsystem.qtIsReducedMotion
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.model.SavedVideo
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.ErrorBox
import com.edureminder.quicktube.core.ui.Thumbnail
import com.edureminder.quicktube.core.ui.TilesSkeleton
import com.edureminder.quicktube.core.ui.rememberTextSharer
import com.edureminder.quicktube.core.ui.rememberToaster
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private data class VibesComment(val id: String, val author: String, val text: String, val likes: Int, val liked: Boolean = false)

/**
 * Resso-style full-viewport vertical swipe-to-play Music feed.
 * Pure KMP Compose; honors Data Saver Vibes and OS/app Reduced Motion settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VibesFeedView(
    tracks: List<MediaItem>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    feedTab: String,
    onSelectFeedTab: (String) -> Unit,
    actions: HomeActions,
    onDownload: (MediaItem) -> Unit,
    onDismissTrack: (String) -> Unit,
    onOpenServices: () -> Unit,
) {
    val settingsRepo = koinInject<SettingsRepository>()
    val savedRepo = koinInject<SavedVideosRepository>()
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(AppSettings())
    val toast = rememberToaster()
    val share = rememberTextSharer()
    val scope = rememberCoroutineScope()
    val bottomPad = LocalBottomBarHeight.current

    val likedUrls = remember { mutableStateMapOf<String, Boolean>() }
    val trackComments = remember { mutableStateMapOf<String, MutableList<VibesComment>>() }
    var activeTrackForMenu by remember { mutableStateOf<MediaItem?>(null) }
    var activeTrackForComments by remember { mutableStateOf<MediaItem?>(null) }
    var activeTrackForCredits by remember { mutableStateOf<MediaItem?>(null) }
    var sessionAutoplayEnabled by remember { mutableStateOf(false) }
    var playingPage by remember { mutableIntStateOf(-1) }

    when {
        loading && tracks.isEmpty() -> TilesSkeleton()
        error != null && tracks.isEmpty() -> ErrorBox(error, onRetry)
        tracks.isEmpty() -> EmptyBox(
            "No tracks yet",
            "Switch mood or pull to refresh Explore for more music.",
            Modifier.fillMaxSize(),
            QtIcons.MusicNote,
        )
        else -> {
            val pagerState = rememberPagerState(pageCount = { tracks.size })

            LaunchedEffect(pagerState.currentPage, sessionAutoplayEnabled, tracks.size) {
                if (sessionAutoplayEnabled && tracks.isNotEmpty() && pagerState.currentPage in tracks.indices) {
                    if (playingPage != pagerState.currentPage) {
                        playingPage = pagerState.currentPage
                        actions.playMusic(tracks, pagerState.currentPage)
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    val item = tracks[page]
                    val isLiked = likedUrls[item.url] == true
                    val isCurrentActive = playingPage == page && sessionAutoplayEnabled
                    val commentsForTrack = trackComments[item.url].orEmpty()
                    val floatingSnippet = commentsForTrack.firstOrNull()?.text
                        ?: "Tap to open lyrics & create a shareable quote card"

                    VibesTrackCard(
                        item = item,
                        liked = isLiked,
                        isPlaying = isCurrentActive,
                        dataSaver = settings.musicDataSaverVibes,
                        showFloatingComment = settings.musicFloatingComments,
                        floatingSnippet = floatingSnippet,
                        bottomPadding = bottomPad + 16.dp,
                        onTogglePlay = {
                            sessionAutoplayEnabled = true
                            playingPage = page
                            actions.playMusic(tracks, page)
                        },
                        onDoubleTapLike = {
                            if (likedUrls[item.url] != true) {
                                likedUrls[item.url] = true
                                scope.launch {
                                    savedRepo.save(SavedVideo(item.url, item.title, item.thumbnail, item.uploader, item.durationSec))
                                }
                            }
                        },
                        onToggleLike = {
                            val next = !(likedUrls[item.url] == true)
                            likedUrls[item.url] = next
                            scope.launch {
                                if (next) {
                                    savedRepo.save(SavedVideo(item.url, item.title, item.thumbnail, item.uploader, item.durationSec))
                                    toast.show("Saved to Liked Music", long = false)
                                } else {
                                    savedRepo.remove(listOf(item.url))
                                }
                            }
                        },
                        onComments = { activeTrackForComments = item },
                        onShareQuote = {
                            share(
                                item.title,
                                "Listening to \"${item.title}\" by ${item.uploader.ifBlank { "DUO Tube" }}\n${item.url}",
                            )
                        },
                        onDownload = { onDownload(item) },
                        onMore = { activeTrackForMenu = item },
                        onOpenArtist = { item.uploaderUrl?.let(actions.openChannel) ?: actions.openSearch(item.uploader) },
                        onOpenFullPlayer = {
                            sessionAutoplayEnabled = true
                            playingPage = page
                            actions.playMusic(tracks, page)
                        },
                    )
                }

                // Floating top feed tabs + Services trigger
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(listOf("For You", "Trending", "Moods")) { label ->
                            QtChip(label, feedTab == label, { onSelectFeedTab(label) })
                        }
                    }
                    Row(
                        Modifier.padding(start = 8.dp)
                            .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED)
                            .pressable(scaleDown = 0.92f, onClick = onOpenServices)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(QtIcons.Tune, "Audio & Services", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Audio", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Extended YT-Music style 3-dot Track Menu Sheet
    activeTrackForMenu?.let { item ->
        ModalBottomSheet(onDismissRequest = { activeTrackForMenu = null }) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumbnail(item.thumbnail, Modifier.size(48.dp), corner = 10)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.uploader, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                VibesMenuRow(QtIcons.PlaylistPlay, "Play next") {
                    actions.playMusic(listOf(item), 0)
                    toast.show("Playing next", long = false)
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.PlaylistAdd, "Save to playlist") {
                    actions.openPlaylists(true)
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Shuffle, "Start song mix") {
                    actions.playMusic(tracks.shuffled(), 0)
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Download, "Download audio") {
                    onDownload(item)
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Person, "Go to artist") {
                    item.uploaderUrl?.let(actions.openChannel) ?: actions.openSearch(item.uploader)
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Info, "View song credits") {
                    activeTrackForCredits = item
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Share, "Share") {
                    share(item.title, "${item.title} — ${item.uploader}\n${item.url}")
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Close, "Not interested") {
                    onDismissTrack(item.url)
                    toast.show("Removed from Vibes", long = false)
                    activeTrackForMenu = null
                }
                VibesMenuRow(QtIcons.Tune, "Audio & Connected Services") {
                    activeTrackForMenu = null
                    onOpenServices()
                }
            }
        }
    }

    // Track Comments Drawer (Top / Newest, likes, local posting)
    activeTrackForComments?.let { item ->
        var sortMode by remember { mutableStateOf("Top") }
        var draft by remember { mutableStateOf("") }
        val list = trackComments.getOrPut(item.url) { mutableStateListOf() }
        val shown = if (sortMode == "Top") list.sortedByDescending { it.likes } else list.reversed()
        ModalBottomSheet(onDismissRequest = { activeTrackForComments = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Track Notes (${list.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QtChip("Top", sortMode == "Top", { sortMode = "Top" })
                        QtChip("Newest", sortMode == "Newest", { sortMode = "Newest" })
                    }
                }
                Text(
                    "Personal listener notes & lyric thoughts saved locally on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
                if (shown.isEmpty()) {
                    Text(
                        "Be the first to drop a note on this track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth().height(260.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shown, key = { it.id }) { c ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.author, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(c.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                    val idx = list.indexOfFirst { it.id == c.id }
                                    if (idx >= 0) {
                                        val nextLiked = !c.liked
                                        list[idx] = c.copy(liked = nextLiked, likes = (c.likes + if (nextLiked) 1 else -1).coerceAtLeast(0))
                                    }
                                }) {
                                    QtAnimatedLikeIcon(liked = c.liked, iconSize = 18.dp)
                                    Text(c.likes.toString(), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Add a note or favorite line…") },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        enabled = draft.isNotBlank(),
                        onClick = {
                            list.add(VibesComment(id = "${System.currentTimeMillis()}_${list.size}", author = "You", text = draft.trim(), likes = 1, liked = true))
                            draft = ""
                        },
                    ) { Text("Post") }
                }
            }
        }
    }

    activeTrackForCredits?.let { item ->
        AlertDialog(
            onDismissRequest = { activeTrackForCredits = null },
            title = { Text("Song credits") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: ${item.title}")
                    Text("Artist: ${item.uploader.ifBlank { "Unknown" }}")
                    if (item.durationSec > 0) Text("Length: ${Format.duration(item.durationSec)}")
                    Text("Source: YouTube Music / On-device stream")
                }
            },
            confirmButton = { TextButton(onClick = { activeTrackForCredits = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun VibesTrackCard(
    item: MediaItem,
    liked: Boolean,
    isPlaying: Boolean,
    dataSaver: Boolean,
    showFloatingComment: Boolean,
    floatingSnippet: String,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onTogglePlay: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleLike: () -> Unit,
    onComments: () -> Unit,
    onShareQuote: () -> Unit,
    onDownload: () -> Unit,
    onMore: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenFullPlayer: () -> Unit,
) {
    val reduced = qtIsReducedMotion()
    var showHeartBurst by remember { mutableStateOf(false) }
    var showPlayFlash by remember { mutableStateOf(false) }
    val burstScale = remember { Animatable(0.4f) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            burstScale.snapTo(0.4f)
            burstScale.animateTo(1.25f, spring(dampingRatio = 0.55f, stiffness = 360f))
            delay(450L)
            showHeartBurst = false
        }
    }
    LaunchedEffect(showPlayFlash) {
        if (showPlayFlash) {
            delay(650L)
            showPlayFlash = false
        }
    }

    val breatheScale = if (!dataSaver && !reduced && isPlaying) {
        val t = rememberInfiniteTransition(label = "vibeBreathe")
        t.animateFloat(
            initialValue = 1.04f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Reverse),
            label = "vibeScale",
        ).value
    } else 1.02f

    Box(
        Modifier.fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .padding(bottom = bottomPadding)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF0A0A0E))
            .border(0.9.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
            .pointerInput(item.url) {
                detectTapGestures(
                    onTap = {
                        showPlayFlash = true
                        onTogglePlay()
                    },
                    onDoubleTap = {
                        showHeartBurst = true
                        onDoubleTapLike()
                    },
                )
            },
    ) {
        AsyncImage(
            model = item.thumbnail,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = breatheScale
                scaleY = breatheScale
            },
        )
        // Rich dark gradient scrim for lyric & text legibility
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.5f),
                    0.42f to Color.Black.copy(alpha = 0.18f),
                    0.75f to Color.Black.copy(alpha = 0.72f),
                    1f to Color.Black.copy(alpha = 0.94f),
                ),
            ),
        )

        // Centered artwork card (gives a refined Resso-style vinyl/canvas focal point)
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 42.dp).padding(bottom = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(216.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(1.2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(28.dp)),
            ) {
                Thumbnail(item.thumbnail, Modifier.fillMaxSize(), corner = 28)
                if (isPlaying) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        QtEqualizerBars(playing = true, color = Color.White, barCount = 3, height = 14.dp)
                    }
                }
            }
        }

        // Centered tap play/pause feedback
        AnimatedVisibility(
            visible = showPlayFlash,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 1.15f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                Modifier.size(68.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                QtAnimatedPlayPauseIcon(playing = isPlaying, tint = Color.White, iconSize = 34.dp)
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(
                QtIcons.Favorite,
                null,
                tint = Color(0xFFFF3B5C),
                modifier = Modifier.size(92.dp).graphicsLayer {
                    scaleX = burstScale.value
                    scaleY = burstScale.value
                },
            )
        }

        // Right-side floating action rail
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VibesRailButton(onClick = onToggleLike, label = if (liked) "Liked" else "Like") {
                QtAnimatedLikeIcon(liked = liked, inactiveTint = Color.White, iconSize = 26.dp)
            }
            VibesRailButton(onClick = onComments, label = "Notes") {
                Icon(QtIcons.Lyrics, "Notes", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            VibesRailButton(onClick = onShareQuote, label = "Quote") {
                Icon(QtIcons.Share, "Share quote", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            VibesRailButton(onClick = onDownload, label = "Save") {
                QtAnimatedDownloadIcon(downloading = false, completed = false, tint = Color.White, iconSize = 24.dp)
            }
            VibesRailButton(onClick = onMore, label = "More") {
                Icon(QtIcons.MoreVert, "More", tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }

        // Bottom-left track info + floating comment pill + lyrics CTA
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 78.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showFloatingComment) {
                Row(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                        .clickable { onComments() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(QtIcons.AutoAwesome, null, tint = Color(0xFFFFD166), modifier = Modifier.size(14.dp))
                    Text(
                        floatingSnippet,
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                item.title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clickable { onOpenArtist() },
            ) {
                Text(
                    item.uploader.ifBlank { "Artist" },
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.durationSec > 0) {
                    Text("· ${Format.duration(item.durationSec)}", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.9f))
                    .pressable(scaleDown = 0.94f, onClick = onOpenFullPlayer)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(if (isPlaying) QtIcons.Equalizer else QtIcons.Play, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Text(
                    if (isPlaying) "Open full player & lyrics" else "Play song",
                    color = Color.Black,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun VibesRailButton(onClick: () -> Unit, label: String, icon: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.pressable(scaleDown = 0.88f, onClick = onClick),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.44f))
                .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Text(label, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun VibesMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** YT Music style Library tab (Playlists, Liked music, History, Device files/Downloads). */
@Composable
internal fun MusicLibraryView(actions: HomeActions, songs: List<MediaItem>) {
    val ex = LocalQtExtras.current
    val savedRepo = koinInject<SavedVideosRepository>()
    val saved by remember(savedRepo) { savedRepo.saved }.collectAsStateWithLifecycle(emptyList())
    val musicSaved = remember(saved) { saved.filter { it.durationSec <= 600 } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + LocalBottomBarHeight.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryQuickTile("Playlists", QtIcons.PlaylistPlay, Modifier.weight(1f)) { actions.openPlaylists(true) }
                LibraryQuickTile("Downloads", QtIcons.DownloadDone, Modifier.weight(1f)) { actions.openLibrary() }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryQuickTile("History", QtIcons.History, Modifier.weight(1f)) { actions.openWatchHistory() }
                LibraryQuickTile("Shuffle all", QtIcons.Shuffle, Modifier.weight(1f)) {
                    if (songs.isNotEmpty()) actions.playMusic(songs.shuffled(), 0)
                }
            }
        }
        item {
            Text(
                "Liked & saved songs (${musicSaved.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (musicSaved.isEmpty()) {
            item {
                Text(
                    "Double-tap any song in Vibes or tap Like to keep it here for quick listening.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.SUBTLE).padding(16.dp),
                )
            }
        } else {
            items(musicSaved, key = { it.url }) { s ->
                val item = MediaItem(url = s.url, title = s.title, thumbnail = s.thumbnail, uploader = s.uploader, durationSec = s.durationSec)
                Row(
                    Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(14.dp), QtGlassIntensity.REGULAR)
                        .pressable(scaleDown = 0.98f) { actions.playMusic(listOf(item), 0) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumbnail(s.thumbnail, Modifier.size(48.dp), corner = 10)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(s.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.uploader, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Icon(QtIcons.Play, "Play", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun LibraryQuickTile(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ex = LocalQtExtras.current
    Row(
        modifier.liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED)
            .pressable(scaleDown = 0.95f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** YT Music style Activity view: new music releases and suggested artists to follow. */
@Composable
internal fun MusicActivityView(shelves: List<MusicShelf>, actions: HomeActions, onDownload: (MediaItem) -> Unit) {
    val subsRepo = koinInject<SubscriptionRepository>()
    val subs by remember(subsRepo) { subsRepo.subscriptions.map { l -> l.map { it.name.lowercase() }.toSet() } }.collectAsStateWithLifecycle(emptySet())
    val scope = rememberCoroutineScope()
    val artists = remember(shelves) { shelves.filter { it.style == ShelfStyle.ARTISTS }.flatMap { it.items }.distinctBy { it.url } }
    val releases = remember(shelves) { shelves.filter { it.style == ShelfStyle.SONGS }.flatMap { it.items }.distinctBy { it.url }.take(15) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + LocalBottomBarHeight.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (artists.isNotEmpty()) {
            item { Text("Suggested artists", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(artists.take(8), key = { "art_${it.url}" }) { artist ->
                val isSub = artist.title.lowercase() in subs
                Row(
                    Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(14.dp), QtGlassIntensity.REGULAR)
                        .pressable(scaleDown = 0.98f) { actions.openItem(artist) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumbnail(artist.thumbnail, Modifier.size(48.dp), corner = 24)
                    Text(artist.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    QtAnimatedSubscribePill(
                        subscribed = isSub,
                        onClick = {
                            scope.launch {
                                if (isSub) subsRepo.unsubscribe(artist.url) else subsRepo.subscribe(artist)
                            }
                        },
                    )
                }
            }
        }
        item { Text("New releases", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
        if (releases.isEmpty()) {
            item {
                Text(
                    "Open Explore to refresh new songs and playlists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(releases, key = { "rel_${it.url}" }) { item ->
                Row(
                    Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(14.dp), QtGlassIntensity.REGULAR)
                        .pressable(scaleDown = 0.98f) { actions.playMusic(releases, releases.indexOf(item)) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumbnail(item.thumbnail, Modifier.size(50.dp), corner = 10)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.uploader, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Icon(QtIcons.Download, "Download", tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onDownload(item) }.padding(6.dp))
                }
            }
        }
    }
}

/** Combined Audio Settings + Connected Music Services (YouTube Studio & Spotify hooks) sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MusicServicesAndAudioSheet(
    actions: HomeActions,
    onDismiss: () -> Unit,
) {
    val settingsRepo = koinInject<SettingsRepository>()
    val ytRepo = koinInject<YouTubeAccountRepository>()
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(AppSettings())
    val ytState by ytRepo.state.collectAsStateWithLifecycle(YouTubeAccountState())
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Audio & Connected Services", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Text("Audio quality", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("DATA_SAVER" to "Data Saver", "STANDARD" to "Standard", "HIGH" to "High").forEach { (key, label) ->
                    QtChip(label, settings.musicAudioQuality == key, {
                        scope.launch { settingsRepo.update { it.copy(musicAudioQuality = key) } }
                    })
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Data Saver Vibes", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("Use static artwork instead of animated canvas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(settings.musicDataSaverVibes, { on -> scope.launch { settingsRepo.update { it.copy(musicDataSaverVibes = on) } } })
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Floating comment pills", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("Show subtle listener notes inside Vibes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(settings.musicFloatingComments, { on -> scope.launch { settingsRepo.update { it.copy(musicFloatingComments = on) } } })
            }

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Connected Music Services", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

            // YouTube Account card
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        onDismiss()
                        actions.openYouTubeAccount?.invoke()
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(com.edureminder.quicktube.core.designsystem.icon.BrandIcons.YouTube, null, tint = Color(0xFFFF0033), modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text("YouTube Account", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (ytState.connected) "Connected as ${ytState.name.ifBlank { ytState.handle }}" else "Sign in for real YouTube feed & channel sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // YouTube Studio card (reuses signed-in Google/YouTube WebView session)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        onDismiss()
                        actions.openUrl("https://studio.youtube.com")
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(QtIcons.VideoLibrary, null, tint = Color(0xFFFF4E45), modifier = Modifier.size(26.dp))
                Column(Modifier.weight(1f)) {
                    Text("YouTube Studio", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (ytState.connected) "Opens with your signed-in YouTube session" else "Sign in inside YouTube Studio (no API key needed)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(QtIcons.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Spotify WebView connect card (no API key needed — mirrors YouTube Connect)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        onDismiss()
                        actions.openSpotifyAccount?.invoke() ?: actions.openUrl("https://open.spotify.com")
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(QtIcons.MusicNote, null, tint = Color(0xFF1DB954), modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text("Spotify", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (settings.spotifyAccountConnected) {
                            "Connected${settings.spotifyAccountName.takeIf { it.isNotBlank() }?.let { " as $it" }.orEmpty()} · tap to manage or open library"
                        } else {
                            "Sign in directly on-device — no API key required"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
