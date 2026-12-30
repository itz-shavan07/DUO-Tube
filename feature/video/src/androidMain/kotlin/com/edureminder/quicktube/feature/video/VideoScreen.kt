package com.edureminder.quicktube.feature.video

import com.edureminder.quicktube.core.ui.readableWidth
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.fromHtml
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.common.LoadState
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.model.Comment
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.model.VideoDetails
import com.edureminder.quicktube.core.playerui.FullscreenEffect
import com.edureminder.quicktube.core.playerui.PlayerOption
import com.edureminder.quicktube.core.playerui.QualityMenu
import com.edureminder.quicktube.core.playerui.UpNext
import kotlinx.coroutines.launch
import com.edureminder.quicktube.core.playerui.AutoPipEffect
import com.edureminder.quicktube.core.playerui.LocalPipMode
import com.edureminder.quicktube.core.playerui.VideoPlayerBox
import com.edureminder.quicktube.core.ui.Avatar
import com.edureminder.quicktube.core.ui.ErrorBox
import com.edureminder.quicktube.core.ui.FooterLoading
import com.edureminder.quicktube.core.ui.LoadingBox
import com.edureminder.quicktube.core.ui.Thumbnail
import com.edureminder.quicktube.core.ui.VideoFeedCard
import com.edureminder.quicktube.core.designsystem.shimmer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import com.edureminder.quicktube.core.ui.MediaRow
import com.edureminder.quicktube.core.ui.OnNearEnd
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun VideoScreen(
    url: String,
    /** The tapped card's title and thumbnail, shown while the page loads. */
    previewTitle: String? = null,
    previewThumbnail: String? = null,
    onBack: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onChannel: (String) -> Unit,
    /** The player's picture-in-picture button: the video goes on in the floating window. */
    onPip: () -> Unit = {},
    /** Plays another video in place of this one (Next, autoplay). */
    onPlayNext: (MediaItem) -> Unit = onOpen,
) {
    val vm = koinViewModel<VideoViewModel>(key = url)
    LaunchedEffect(url) { vm.load(url) }
    val details by vm.details.collectAsStateWithLifecycle()
    val playback by vm.player.state.collectAsStateWithLifecycle()
    val sheet = koinInject<DownloadSheetController>()
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    val context = LocalContext.current

    FullscreenEffect(fullscreen && !LocalPipMode.current)
    BackHandler(fullscreen) { fullscreen = false }
    val saved by vm.savedFlow.collectAsStateWithLifecycle()
    val subscribed by vm.subscribedFlow.collectAsStateWithLifecycle()
    val reaction by vm.reaction.collectAsStateWithLifecycle()
    val notifPref by vm.notificationPref.collectAsStateWithLifecycle()
    var showChannelNotif by remember { mutableStateOf(false) }
    var recFilter by remember { mutableStateOf("All") }
    var overflowItem by remember { mutableStateOf<MediaItem?>(null) }
    var savePlaylistItem by remember { mutableStateOf<MediaItem?>(null) }
    var dismissedUrls by remember { mutableStateOf(setOf<String>()) }
    val savedRepo = koinInject<com.edureminder.quicktube.core.data.SavedVideosRepository>()
    // SponsorBlock: a short note each time a sponsor / intro / … part was skipped.
    LaunchedEffect(vm) { vm.skipped.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() } }
    if (details is LoadState.Success) AutoPipEffect(vm.player, playback)
    // Back shrinks the active video seamlessly into the floating Mini-Player instead of killing playback.
    fun leave(toPip: Boolean = false) {
        if (toPip) { onPip(); return }
        if (details is LoadState.Success && playback.current != null) {
            vm.minimizeToMini()
        }
        onBack()
    }
    BackHandler(!fullscreen) { leave() }
    if (LocalPipMode.current) {
        // The whole app is the picture-in-picture window: only the video.
        VideoPlayerBox(vm.player, playback, Modifier.fillMaxSize(), fullscreen = true, showPrevNext = false, overlayControls = false)
        return
    }
    // Rows this page adds to the player's options sheet.
    val settingsRepo = koinInject<com.edureminder.quicktube.core.data.SettingsRepository>()
    val appSettings by settingsRepo.settings.collectAsStateWithLifecycle(com.edureminder.quicktube.core.model.AppSettings())
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val currentQuality by vm.quality.collectAsStateWithLifecycle()
    val caption by vm.caption.collectAsStateWithLifecycle()
    val captionMenu = (details as? LoadState.Success)?.data?.subtitles?.takeIf { it.isNotEmpty() }?.let {
        com.edureminder.quicktube.core.playerui.CaptionMenu(it, caption, vm::setCaption)
    }
    // Playing a local playlist: its next video, always autoplayed; otherwise YouTube's first suggestion.
    val queued = remember(url) { com.edureminder.quicktube.core.navigation.VideoQueue.nextAfter(url) }
    val inQueue = remember(url) { com.edureminder.quicktube.core.navigation.VideoQueue.position(url) }
    val related = queued ?: (details as? LoadState.Success)?.data?.related.orEmpty().firstOrNull { it.kind == com.edureminder.quicktube.core.model.ItemKind.VIDEO && !it.isLive }
    val autoplayOn = if (inQueue != null) queued != null else appSettings.autoplayNext
    var savePlaylist by remember { mutableStateOf(false) }
    // YouTube's player extras: Quality, the autoplay switch, Next = the first suggestion (with "Up next" at the end).
    val qualityMenu = vm.qualities().takeIf { it.isNotEmpty() }?.let { q ->
        QualityMenu(if (currentQuality == "Auto") vm.autoLabel() else currentQuality, q) { vm.setQuality(it) }
    }
    val nextVideo: (() -> Unit)? = related?.let { r -> { onPlayNext(r) } }
    val upNext = related?.let { r -> UpNext(r.title, r.thumbnail) { onPlayNext(r) } }
    val onAutoplay: (Boolean) -> Unit = { v -> scope.launch { settingsRepo.update { it.copy(autoplayNext = v) } } }
    val castVideoUrl = (details as? LoadState.Success)?.data?.item?.url ?: url
    val castVideoTitle = (details as? LoadState.Success)?.data?.item?.title ?: previewTitle
    val playerOptions = listOf(
        PlayerOption(if (saved) QtIcons.Bookmark else QtIcons.BookmarkBorder, if (saved) "Saved to Watch later" else "Watch later", saved) {
            vm.toggleSaved()
            Toast.makeText(context, if (saved) "Removed from Watch later" else "Saved to Watch later", Toast.LENGTH_SHORT).show()
        },
        PlayerOption(QtIcons.PlaylistAdd, "Save to playlist") { savePlaylist = true },
        if (playback.audioOnly) PlayerOption(QtIcons.Videocam, "Play as video") {
            vm.returnToVideo()
        } else PlayerOption(QtIcons.Headphones, "Play Audio (background)") {
            vm.playInBackground()
            Toast.makeText(context, "Playing audio in background", Toast.LENGTH_SHORT).show()
        },
    )

    var showFullscreenRelated by remember { mutableStateOf(false) }
    val fullscreenRelated = (details as? LoadState.Success)?.data?.related.orEmpty()
    if (fullscreen) {
        BackHandler(showFullscreenRelated) { showFullscreenRelated = false }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            VideoPlayerBox(
                vm.player,
                playback,
                Modifier.fillMaxSize(),
                fullscreen = true,
                onToggleFullscreen = { showFullscreenRelated = false; fullscreen = false },
                onCollapse = { leave(toPip = true) },
                showPrevNext = false,
                onRetry = vm::retry,
                options = playerOptions,
                onPip = { leave(toPip = true) },
                quality = qualityMenu,
                autoplay = autoplayOn,
                onAutoplayChange = onAutoplay,
                onNext = nextVideo,
                upNext = upNext,
                captions = captionMenu,
                onSwipeUp = if (fullscreenRelated.isNotEmpty()) { { showFullscreenRelated = true } } else null,
                castUrl = castVideoUrl,
                castTitle = castVideoTitle,
                castStreamUrl = playback.current?.uri,
            )
            AnimatedVisibility(
                visible = showFullscreenRelated && fullscreenRelated.isNotEmpty(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            ) {
                var dragDown by remember { mutableStateOf(0f) }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f), Color.Black.copy(alpha = 0.96f))))
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragDown > 80f) showFullscreenRelated = false
                                    dragDown = 0f
                                },
                                onDragCancel = { dragDown = 0f },
                                onVerticalDrag = { _, delta -> if (delta > 0f) dragDown += delta },
                            )
                        }
                        .navigationBarsPadding()
                        .padding(top = 24.dp, bottom = 14.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("More videos", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showFullscreenRelated = false }) {
                            Text("Close", color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(fullscreenRelated, key = { it.url }) { r ->
                            Column(
                                Modifier
                                    .width(204.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showFullscreenRelated = false
                                        onPlayNext(r)
                                    },
                            ) {
                                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                                    Thumbnail(r.thumbnail, Modifier.fillMaxSize(), corner = 12)
                                    if (r.durationSec > 0) {
                                        Text(
                                            Format.duration(r.durationSec),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Black.copy(alpha = 0.78f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    r.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                Text(
                                    r.uploader,
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        // Tablets and phones in landscape: the player keeps the page's width and leaves room for the title below.
        Box(Modifier.fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
        Box(Modifier.readableWidth(960.dp).heightIn(max = 540.dp).aspectRatio(16f / 9f).background(Color.Black)) {
            if (details is LoadState.Success) {
                VideoPlayerBox(vm.player, playback, Modifier.fillMaxSize(), onToggleFullscreen = { fullscreen = true },
                    onCollapse = { leave(toPip = true) }, showPrevNext = false, onRetry = vm::retry, options = playerOptions, onPip = { leave(toPip = true) },
                    quality = qualityMenu, autoplay = autoplayOn, onAutoplayChange = onAutoplay, onNext = nextVideo, upNext = upNext, captions = captionMenu,
                    castUrl = castVideoUrl, castTitle = castVideoTitle, castStreamUrl = playback.current?.uri)
            } else if (details is LoadState.Loading) PlayerLoading(previewThumbnail)
            IconButton(onClick = { leave() }, modifier = Modifier.align(Alignment.TopStart)) {
                if (details !is LoadState.Success) Icon(QtIcons.ArrowBack, "Back", tint = Color.White)
            }
        }
        }
        when (val d = details) {
            is LoadState.Loading -> VideoPageSkeleton(previewTitle, Modifier.fillMaxWidth().weight(1f))
            is LoadState.Error -> ErrorBox(d.message, vm::retry, Modifier.fillMaxWidth().weight(1f))
            is LoadState.Success -> {
                val v = d.data
                val comments by vm.comments.collectAsStateWithLifecycle()
                val ex = com.edureminder.quicktube.core.designsystem.LocalQtExtras.current
                LazyColumn(Modifier.weight(1f).readableWidth(960.dp), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    if (inQueue != null) item {
                        Row(
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(QtIcons.PlaylistPlay, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            Text("${com.edureminder.quicktube.core.navigation.VideoQueue.name} · ${inQueue.first} / ${inQueue.second}" +
                                if (queued == null) " · last video" else "",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    // Title + stats + "...more" description trigger
                    item {
                        Column(
                            Modifier.fillMaxWidth().clickable { showAbout = true }.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(v.item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(
                                    Format.views(v.item.viewCount, v.item.isLive),
                                    v.uploadDate.orEmpty(),
                                    "...more",
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    // Channel row with animated Subscribe pill + Notification Bell sheet trigger
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                Modifier.weight(1f).clickable { v.item.uploaderUrl?.let(onChannel) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(v.item.uploaderAvatar, 36)
                                Column(Modifier.padding(horizontal = 10.dp)) {
                                    Text(v.item.uploader, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (v.subscriberCount >= 0) {
                                        Text("${Format.count(v.subscriberCount)} subscribers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            com.edureminder.quicktube.core.designsystem.QtAnimatedSubscribePill(
                                subscribed = subscribed,
                                onClick = {
                                    if (subscribed) showChannelNotif = true
                                    else {
                                        vm.toggleSubscribe()
                                        Toast.makeText(context, "Subscribed to ${v.item.uploader}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        }
                    }
                    // Horizontal scrollable YouTube action chip bar
                    item {
                        val likeCountLabel = if (v.likeCount >= 0) Format.count(v.likeCount + if (reaction == 1) 1 else 0) else "Like"
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                Row(
                                    Modifier
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (reaction != 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        Modifier.clip(RoundedCornerShape(50)).clickable { vm.toggleLike() }.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        com.edureminder.quicktube.core.designsystem.QtAnimatedLikeIcon(
                                            liked = reaction == 1,
                                            likedIcon = QtIcons.ThumbUp,
                                            unlikedIcon = QtIcons.ThumbUp,
                                            activeTint = MaterialTheme.colorScheme.primary,
                                            inactiveTint = MaterialTheme.colorScheme.onSurface,
                                            iconSize = 18.dp,
                                        )
                                        Text(likeCountLabel, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 2.dp))
                                    }
                                    Box(Modifier.width(1.dp).height(18.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)))
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50)).clickable { vm.toggleDislike() }.padding(horizontal = 12.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "Dislike",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (reaction == -1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            item {
                                com.edureminder.quicktube.core.designsystem.QtChip(
                                    text = "Popup",
                                    selected = false,
                                    icon = QtIcons.PictureInPicture,
                                    onClick = { leave(toPip = true) },
                                )
                            }
                            item {
                                com.edureminder.quicktube.core.designsystem.QtChip(
                                    text = if (playback.audioOnly) "Play as video" else "Play Audio",
                                    selected = playback.audioOnly,
                                    icon = if (playback.audioOnly) QtIcons.Videocam else QtIcons.Headphones,
                                    onClick = {
                                        if (playback.audioOnly) {
                                            vm.returnToVideo()
                                            Toast.makeText(context, "Switched back to video", Toast.LENGTH_SHORT).show()
                                        } else {
                                            vm.playInBackground()
                                            Toast.makeText(context, "Playing audio in background", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                            }
                            item {
                                com.edureminder.quicktube.core.designsystem.QtChip(
                                    text = "Share",
                                    selected = false,
                                    icon = QtIcons.Share,
                                    onClick = {
                                        context.startActivity(
                                            Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, v.item.url), "Share"),
                                        )
                                    },
                                )
                            }
                            if (!v.item.isLive) {
                                item {
                                    com.edureminder.quicktube.core.designsystem.QtChip(
                                        text = "Download",
                                        selected = true,
                                        icon = QtIcons.Download,
                                        onClick = { sheet.open(v.item.url, v.item) },
                                    )
                                }
                            }
                            item {
                                com.edureminder.quicktube.core.designsystem.QtChip(
                                    text = if (saved) "Saved" else "Save",
                                    selected = saved,
                                    icon = if (saved) QtIcons.Bookmark else QtIcons.BookmarkBorder,
                                    onClick = {
                                        vm.toggleSaved()
                                        Toast.makeText(context, if (saved) "Removed from Watch later" else "Saved to Watch later", Toast.LENGTH_SHORT).show()
                                    },
                                )
                            }
                            item {
                                com.edureminder.quicktube.core.designsystem.QtChip(
                                    text = "Playlist",
                                    selected = false,
                                    icon = QtIcons.PlaylistAdd,
                                    onClick = { savePlaylist = true },
                                )
                            }
                            item {
                                com.edureminder.quicktube.core.designsystem.QtChip(
                                    text = "Report",
                                    selected = false,
                                    icon = QtIcons.Feedback,
                                    onClick = { Toast.makeText(context, "Feedback noted", Toast.LENGTH_SHORT).show() },
                                )
                            }
                        }
                    }
                    // Chapters: tap one to jump there.
                    if (v.chapters.isNotEmpty()) item {
                        Text("Chapters", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 12.dp),
                        ) {
                            items(v.chapters.size) { i ->
                                val c = v.chapters[i]
                                Column(
                                    Modifier.width(150.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { vm.player.seekTo(c.startMs) }.padding(10.dp),
                                ) {
                                    Text(Format.duration(c.startMs / 1000), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(c.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    // Comments preview card
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (ex.isDark) 0.78f else 0.95f))
                                .clickable { showComments = true }.padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Comments", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (comments.items.isNotEmpty()) {
                                    Text(
                                        " · ${comments.items.size}${if (comments.next != null) "+" else ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            val first = comments.items.firstOrNull()
                            if (first != null) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CommentAvatar(first, 24)
                                Text(first.text, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 10.dp))
                            } else Text(
                                if (comments.loading) "Loading…" else comments.error?.let { "Comments unavailable" } ?: "Tap to view comments",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    // Recommendations ("More videos") + Filter chips
                    item {
                        Column(Modifier.padding(top = 14.dp, bottom = 6.dp)) {
                            Text("More videos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                            val chLabel = "From ${v.item.uploader.take(18)}"
                            androidx.compose.foundation.lazy.LazyRow(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                            ) {
                                listOf("All", chLabel, "Related").forEach { chip ->
                                    item {
                                        com.edureminder.quicktube.core.designsystem.QtChip(chip, recFilter == chip, { recFilter = chip })
                                    }
                                }
                            }
                        }
                    }
                    val visibleRelated = v.related.filterNot { it.url in dismissedUrls }
                    val filteredRelated = when {
                        recFilter.startsWith("From ") -> visibleRelated.filter { it.uploader.equals(v.item.uploader, ignoreCase = true) }.ifEmpty { visibleRelated }
                        recFilter == "Related" -> visibleRelated.filterNot { it.uploader.equals(v.item.uploader, ignoreCase = true) }.ifEmpty { visibleRelated }
                        else -> visibleRelated
                    }
                    items(filteredRelated, key = { it.url }) { r ->
                        VideoFeedCard(
                            item = r,
                            onClick = { onOpen(r) },
                            onDownload = { sheet.open(r) },
                            onChannel = r.uploaderUrl?.let { chUrl -> { onChannel(chUrl) } },
                            onMore = { overflowItem = r },
                        )
                    }
                }
                if (showAbout) AboutSheet(v, vm, onDismiss = { showAbout = false }, onChannel = onChannel)
                if (savePlaylist) com.edureminder.quicktube.core.playerui.SaveToPlaylistSheet(v.item, isMusic = false) { savePlaylist = false }
                savePlaylistItem?.let { item ->
                    com.edureminder.quicktube.core.playerui.SaveToPlaylistSheet(item, isMusic = false) { savePlaylistItem = null }
                }
                overflowItem?.let { item ->
                    com.edureminder.quicktube.core.ui.VideoOverflowSheet(
                        item = item,
                        onDismiss = { overflowItem = null },
                        onPlayNext = {
                            com.edureminder.quicktube.core.navigation.VideoQueue.start(item.title, listOf(item))
                            Toast.makeText(context, "Queued next", Toast.LENGTH_SHORT).show()
                        },
                        onSaveWatchLater = {
                            scope.launch {
                                savedRepo.save(
                                    com.edureminder.quicktube.core.model.SavedVideo(
                                        item.url, item.title, item.thumbnail, item.uploader, item.durationSec,
                                    ),
                                )
                                Toast.makeText(context, "Saved to Watch later", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onSavePlaylist = { savePlaylistItem = item },
                        onDownload = { sheet.open(item) },
                        onShare = {
                            context.startActivity(
                                Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, item.url), "Share"),
                            )
                        },
                        onNotInterested = {
                            dismissedUrls = dismissedUrls + item.url
                            Toast.makeText(context, "Removed from recommendations", Toast.LENGTH_SHORT).show()
                        },
                        onReport = { Toast.makeText(context, "Feedback noted", Toast.LENGTH_SHORT).show() },
                    )
                }
                if (showComments) CommentsSheet(vm, onDismiss = { showComments = false })
                if (showChannelNotif) {
                    ModalBottomSheet(onDismissRequest = { showChannelNotif = false }) {
                        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                            Text(
                                "Notifications · ${v.item.uploader}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                            listOf("All", "Personalised", "None").forEach { mode ->
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        vm.setNotificationPref(mode)
                                        showChannelNotif = false
                                        Toast.makeText(context, "Notifications: $mode", Toast.LENGTH_SHORT).show()
                                    }.padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                                ) {
                                    Text(mode, style = MaterialTheme.typography.bodyLarge)
                                    if (notifPref == mode) Icon(QtIcons.Check, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    showChannelNotif = false
                                    vm.toggleSubscribe()
                                    Toast.makeText(context, "Unsubscribed", Toast.LENGTH_SHORT).show()
                                }.padding(horizontal = 20.dp, vertical = 14.dp),
                            ) {
                                Text("Unsubscribe", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutSheet(v: VideoDetails, vm: VideoViewModel, onDismiss: () -> Unit, onChannel: (String) -> Unit) {
    val context = LocalContext.current
    var searchInVideo by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("Description", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            Text(v.item.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
            // Highlighted stat pills: Likes / Views / Date
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                @Composable
                fun statPill(value: String, label: String, modifier: Modifier) {
                    Column(
                        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (v.likeCount >= 0) statPill(Format.count(v.likeCount), "Likes", Modifier.weight(1f))
                statPill(Format.views(v.item.viewCount, v.item.isLive).removeSuffix(" views"), "Views", Modifier.weight(1f))
                statPill(v.uploadDate.orEmpty().ifBlank { "—" }, "Uploaded", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().clickable { v.item.uploaderUrl?.let(onChannel); onDismiss() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(v.item.uploaderAvatar, 38)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(v.item.uploader, fontWeight = FontWeight.SemiBold)
                    if (v.subscriberCount >= 0) Text("${Format.count(v.subscriberCount)} subscribers", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Search inside this video description / chapters
            androidx.compose.material3.OutlinedTextField(
                value = searchInVideo,
                onValueChange = { searchInVideo = it },
                label = { Text("Search inside this video") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            if (v.chapters.isNotEmpty()) {
                val matchedChapters = if (searchInVideo.isBlank()) v.chapters else v.chapters.filter { it.title.contains(searchInVideo, ignoreCase = true) }
                if (matchedChapters.isNotEmpty()) {
                    Text("Chapters", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                    matchedChapters.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.player.seekTo(c.startMs); onDismiss() }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(Format.duration(c.startMs / 1000), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
                            Text(c.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                }
            }
            val displayHtml = if (searchInVideo.isBlank()) v.description else v.description.lines().filter { it.contains(searchInVideo, ignoreCase = true) }.joinToString("\n").ifBlank { "No matching lines in description." }
            Description(displayHtml, v.item.url, onSeek = { vm.player.seekTo(it); onDismiss() }, onOpen = { u ->
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u)).setPackage(context.packageName)) }
                    .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u))) } }
            })
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CommentsSheet(vm: VideoViewModel, onDismiss: () -> Unit) {
    val ui by vm.comments.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var sortMode by remember { mutableStateOf("Top") }
    var draft by remember { mutableStateOf("") }
    fun refresh() {
        vm.refreshComments { ok ->
            Toast.makeText(
                context,
                if (ok) "Refresh successfully" else "Couldn't refresh comments",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    // One open state only: Back always closes it (with a half-open state, opening replies made Back only collapse it).
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Comments${if (ui.items.isNotEmpty()) " (${ui.items.size}${if (ui.next != null) "+" else ""})" else ""}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    QtIconButton(QtIcons.Refresh, "Refresh comments", { refresh() }, size = 34.dp, iconSize = 18.dp)
                }
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    com.edureminder.quicktube.core.designsystem.QtChip("Top", sortMode == "Top", { sortMode = "Top" })
                    com.edureminder.quicktube.core.designsystem.QtChip("Newest", sortMode == "Newest", { sortMode = "Newest" })
                }
            }
            val displayed = if (sortMode == "Newest") ui.items.asReversed() else ui.items
            val state = rememberLazyListState()
            state.OnNearEnd { vm.loadComments() }
            val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = ui.refreshing,
                onRefresh = { refresh() },
                state = pull,
                modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp, max = 500.dp),
                indicator = {
                    if (ui.refreshing || pull.distanceFraction > 0.1f) {
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            com.edureminder.quicktube.core.ui.DuoBrandedLoader(label = "", compact = true, modifier = Modifier.size(44.dp))
                        }
                    }
                },
            ) {
                LazyColumn(state = state, modifier = Modifier.fillMaxWidth()) {
                    items(displayed) { CommentRow(it, vm) }
                    if (ui.loading && !ui.refreshing) item { FooterLoading() }
                    if (!ui.loading && !ui.refreshing && displayed.isEmpty()) item { Text("No comments", Modifier.padding(16.dp)) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Add a comment…") },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        draft = ""
                        Toast.makeText(context, "Posting comments requires YouTube sign-in inside the browser", Toast.LENGTH_SHORT).show()
                    },
                ) { Text("Post") }
            }
        }
    }
}

@Composable
private fun CommentRow(c: Comment, vm: VideoViewModel? = null, indent: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    var liked by remember { mutableStateOf(false) }
    var replies by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var next by remember { mutableStateOf<Any?>(c.replies) }
    var loading by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun more() {
        val page = next ?: return
        if (loading || vm == null) return
        loading = true
        scope.launch {
            runCatching { vm.loadReplies(page) }.onSuccess { p -> replies = replies + p.items; next = p.nextPage }.onFailure { next = null }
            loading = false
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = if (indent) 60.dp else 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)) {
        CommentAvatar(c, if (indent) 24 else 32)
        Column(Modifier.padding(start = 12.dp)) {
            Text(listOfNotNull(c.author, c.date).joinToString(" • "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(c.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { liked = !liked }.padding(vertical = 2.dp)) {
                com.edureminder.quicktube.core.designsystem.QtAnimatedLikeIcon(
                    liked = liked,
                    likedIcon = QtIcons.ThumbUp,
                    unlikedIcon = QtIcons.ThumbUp,
                    activeTint = MaterialTheme.colorScheme.primary,
                    inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    iconSize = 14.dp,
                )
                val count = c.likeCount + if (liked) 1 else 0
                if (count > 0) Text(Format.count(count.toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // YouTube's "View 12 replies": opens the thread under the comment.
            if (c.replyCount > 0 && c.replies != null && vm != null) Text(
                if (open) "Hide replies" else "View ${c.replyCount} ${if (c.replyCount == 1) "reply" else "replies"}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).clickable {
                    open = !open
                    if (open && replies.isEmpty()) more()
                }.padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }
    }
    if (open) {
        replies.forEach { r -> CommentRow(r, indent = true) }
        if (loading) FooterLoading()
        else if (next != null && replies.isNotEmpty()) Text("More replies", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 60.dp, bottom = 8.dp).clickable { more() }.padding(4.dp))
    }
}

/** The author's picture, or (when YouTube sends none) their first letter on a colour of their own, as YouTube does. */
@Composable
private fun CommentAvatar(c: Comment, size: Int) {
    if (c.authorAvatar != null) { Avatar(c.authorAvatar, size); return }
    val name = c.author.removePrefix("@")
    val colors = listOf(0xFFE57373, 0xFF64B5F6, 0xFF81C784, 0xFFFFB74D, 0xFFBA68C8, 0xFF4DB6AC, 0xFFF06292, 0xFF7986CB)
    Box(Modifier.size(size.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(colors[Math.floorMod(name.hashCode(), colors.size)])),
        contentAlignment = Alignment.Center) {
        Text(name.firstOrNull()?.uppercase() ?: "?", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/** The player area while the page loads: the video's thumbnail (when known) under the loading ring. */
@Composable
private fun PlayerLoading(thumbnail: String?) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (thumbnail != null) coil3.compose.AsyncImage(
            thumbnail, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize(), alpha = 0.55f,
        )
        com.edureminder.quicktube.core.playerui.PlayerSpinner()
    }
}

/**
 * The page's shape while it loads: title (the real one when the tapped card had it), channel, the action buttons,
 * comments and the "Up next" list, all as soft shimmering blocks.
 */
@Composable
private fun VideoPageSkeleton(title: String?, modifier: Modifier) {
    val bone = MaterialTheme.colorScheme.surfaceContainerHigh
    fun Modifier.bone(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)) = clip(shape).background(bone).shimmer()
    Column(modifier.verticalScroll(rememberScrollState(), enabled = false)) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).bone(androidx.compose.foundation.shape.CircleShape))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                else {
                    Box(Modifier.fillMaxWidth().height(18.dp).bone())
                    Box(Modifier.padding(top = 8.dp).fillMaxWidth(0.7f).height(18.dp).bone())
                }
                Box(Modifier.padding(top = 10.dp).fillMaxWidth(0.55f).height(12.dp).bone())
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(48.dp).bone(RoundedCornerShape(50)))
            repeat(3) { Box(Modifier.padding(start = 10.dp).size(44.dp).bone(androidx.compose.foundation.shape.CircleShape)) }
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(76.dp).bone(RoundedCornerShape(14.dp)))
        Box(Modifier.padding(start = 16.dp, top = 20.dp, bottom = 12.dp).width(80.dp).height(16.dp).bone())
        repeat(5) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(160.dp).aspectRatio(16f / 9f).bone(RoundedCornerShape(12.dp)))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Box(Modifier.fillMaxWidth().height(14.dp).bone())
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.8f).height(14.dp).bone())
                    Box(Modifier.padding(top = 10.dp).fillMaxWidth(0.5f).height(11.dp).bone())
                }
            }
        }
    }
}

/**
 * The description as YouTube shows it: HTML decoded (no "&quot;" or "&amp;"), line breaks kept, links tappable. A link
 * to a moment of this same video (a chapter time like 2:15) seeks the player instead of opening a page.
 */
@Composable
private fun Description(html: String, videoUrl: String, onSeek: (Long) -> Unit, onOpen: (String) -> Unit) {
    val id = com.edureminder.quicktube.core.common.Urls.youtubeVideoId(videoUrl)
    val link = MaterialTheme.colorScheme.primary
    val text = remember(html) {
        androidx.compose.ui.text.AnnotatedString.fromHtml(
            html.replace("\n", "<br>"),
            linkStyles = androidx.compose.ui.text.TextLinkStyles(androidx.compose.ui.text.SpanStyle(color = link)),
            linkInteractionListener = androidx.compose.ui.text.LinkInteractionListener { l ->
                val u = (l as? androidx.compose.ui.text.LinkAnnotation.Url)?.url ?: return@LinkInteractionListener
                val t = Regex("""[?&#]t=(\d+)""").find(u)?.groupValues?.get(1)?.toLongOrNull()
                if (t != null && id != null && com.edureminder.quicktube.core.common.Urls.youtubeVideoId(u) == id) onSeek(t * 1000) else onOpen(u)
            },
        )
    }
    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 12.dp))
}
