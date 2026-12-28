package com.edureminder.quicktube.feature.home

import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.ui.centeringPadding
import com.edureminder.quicktube.core.ui.isMobilePlatform
import com.edureminder.quicktube.core.ui.BrandTile
import com.edureminder.quicktube.core.ui.FeedSkeleton
import com.edureminder.quicktube.core.ui.TilesSkeleton
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import com.edureminder.quicktube.core.designsystem.QtChip
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import com.edureminder.quicktube.core.designsystem.shimmer
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.Urls
import com.edureminder.quicktube.core.designsystem.BrandTitle
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.SectionHeader
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.ui.ErrorBox
import com.edureminder.quicktube.core.ui.FooterLoading
import com.edureminder.quicktube.core.ui.LoadingBox
import com.edureminder.quicktube.core.ui.MediaTile
import com.edureminder.quicktube.core.ui.OnNearEnd
import com.edureminder.quicktube.core.ui.VideoFeedCard
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Callbacks the app supplies so this feature never depends on other features. */
class HomeActions(
    val openSearch: (String) -> Unit,
    val openUrl: (String) -> Unit,
    /** A link the user pasted/copied: go straight to downloading it. */
    val downloadUrl: (String) -> Unit,
    val openItem: (MediaItem) -> Unit,
    /** YouTube watch history. */
    val openWatchHistory: () -> Unit = {},
    /** Plays [songs] as music (audio, music player) starting at the given one. */
    val playMusic: (songs: List<MediaItem>, index: Int) -> Unit = { s, i -> openItem(s[i]) },
    val openChannel: (String) -> Unit,
    val openHowTo: (String) -> Unit,
    val openSites: () -> Unit,
    val openLibrary: () -> Unit = {},
    val openVault: () -> Unit = {},
    val openStatusSaver: () -> Unit = {},
    val openBulk: () -> Unit = {},
    val openSubscriptions: () -> Unit = {},
    val openPlaylists: (music: Boolean) -> Unit = {},
    val openLocalPlaylist: (Long) -> Unit = {},
    val openYouTubeAccount: (() -> Unit)? = null,
)


@Composable
fun HomeScreen(actions: HomeActions, modifier: Modifier = Modifier) {
    val vm = koinViewModel<HomeViewModel>()
    val ytState by vm.youtubeAccount.collectAsStateWithLifecycle()
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val sheet = koinInject<DownloadSheetController>()

    // Another screen asked for a tab (Sites → YouTube).
    val requested by com.edureminder.quicktube.core.navigation.HomeTabs.request.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        requested?.let { pager.scrollToPage(it); com.edureminder.quicktube.core.navigation.HomeTabs.consumed() }
    }

    LaunchedEffect(pager.currentPage) {
        when (pager.currentPage) {
            // The Search page warms the YouTube tab only when it shows the trending row (Settings → Trending on home).
            0 -> { if (vm.showTrending.value) vm.ensureFeed() }
            1 -> vm.ensureFeed()
        }
    }

    LaunchedEffect(pager.currentPage) { com.edureminder.quicktube.core.navigation.HomeTabs.select(pager.currentPage) }
    HorizontalPager(pager, modifier.fillMaxSize(), beyondViewportPageCount = 0) { page ->
        when (page) {
            0 -> DiscoverTab(vm, actions, onDownload = sheet::open, onSeeTrending = { scope.launch { pager.animateScrollToPage(1) } }, onSeeMusic = { scope.launch { pager.animateScrollToPage(2) } })
            1 -> YouTubeTab(
                actions = actions,
                onDownload = sheet::open,
                accountConnected = ytState.connected,
                accountAvatar = ytState.avatarUrl.ifBlank { null },
                accountName = ytState.name,
                feedChips = { FeedChips(vm, actions) },
            ) { top -> FeedList(vm, actions, onDownload = sheet::open, top = top) }
            2 -> MusicHome(actions, onDownload = sheet::open)
            else -> Box(Modifier.fillMaxSize())
        }
    }
}

/* Removed the old top Search/YouTube/Music tab row; Home pager is now controlled by the bottom dock. */
/*
@Composable
private fun HomeTabs(position: Float, onSelect: (Int) -> Unit) {
    val brand = LocalQtExtras.current.brand
    var widths by remember { mutableStateOf(List(tabs.size) { 0 }) }
    var offsets by remember { mutableStateOf(List(tabs.size) { 0 }) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, title ->
                val active = kotlin.math.abs(position - i) < 0.5f
                Box(
                    Modifier.weight(1f).height(44.dp).onGloballyPositioned { c ->
                        widths = widths.toMutableList().also { it[i] = c.size.width }
                        offsets = offsets.toMutableList().also { it[i] = c.positionInParent().x.toInt() }
                    }.clip(RoundedCornerShape(14.dp)).pressable(scaleDown = 0.94f, onClick = { onSelect(i) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title, style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // Indicator interpolates between tab centres as the pager moves.
        val lo = position.toInt().coerceIn(0, tabs.lastIndex)
        val hi = (lo + 1).coerceAtMost(tabs.lastIndex)
        val f = position - lo
        val center = (offsets[lo] + widths[lo] / 2f) * (1 - f) + (offsets[hi] + widths[hi] / 2f) * f
        val pillW = with(density) { 22.dp.toPx() }
        Box(
            Modifier.align(Alignment.BottomStart).offset { IntOffset((center - pillW / 2).toInt(), 0) }
                .size(22.dp, 4.dp).clip(RoundedCornerShape(50)).background(brand),
        )
    }
}
*/

@Composable
private fun DiscoverTab(
    vm: HomeViewModel,
    actions: HomeActions,
    onDownload: (MediaItem) -> Unit,
    onSeeTrending: () -> Unit,
    onSeeMusic: () -> Unit,
) {
    val readClipboard = com.edureminder.quicktube.core.ui.rememberClipboardReader()
    val ex = LocalQtExtras.current
    val sheet = koinInject<DownloadSheetController>()
    val settingsStore = koinInject<com.edureminder.quicktube.core.datastore.SettingsDataSource>()
    val scope = rememberCoroutineScope()
    val clipboardRevision = com.edureminder.quicktube.core.ui.rememberClipboardRevision()
    var lastClipboardRevision by remember { mutableStateOf(clipboardRevision) }
    val feed by vm.feed.collectAsStateWithLifecycle()
    val showTrending by vm.showTrending.collectAsStateWithLifecycle()
    val ytAccount by vm.youtubeAccount.collectAsStateWithLifecycle()
    var clip by remember { mutableStateOf<String?>(null) }
    var dismissedClipboard by rememberSaveable { mutableStateOf<String?>(null) }
    // Android 10+ only lets an app read the clipboard while its window has focus, which comes after
    // ON_RESUME, so read it whenever focus arrives (coming back from another app included).
    val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    // Only links DUO can download are offered (a copied GitHub or news link isn't).
    LaunchedEffect(focused, clipboardRevision) { if (focused) {
        val storedDismissed = settingsStore.dismissedClipboardUrl()
        dismissedClipboard = storedDismissed
        val copiedAgain = clipboardRevision != lastClipboardRevision
        val candidate = Urls.extractUrl(readClipboard())?.takeIf(vm::canDownload)
        clip = candidate?.takeIf { it != storedDismissed || copiedAgain }
        if (candidate != null && (candidate != storedDismissed || copiedAgain)) {
            dismissedClipboard = null
            settingsStore.setDismissedClipboardUrl(null)
        }
        lastClipboardRevision = clipboardRevision
    } }
    val list = rememberLazyListState()

    Box(Modifier.fillMaxSize()) {
        // Background glow scrolls away slower than the content (parallax), read in the draw phase only.
        Box(
            Modifier.align(Alignment.TopCenter).size(420.dp)
                .graphicsLayer {
                    val y = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 1000f
                    translationY = -y * 0.35f
                    alpha = (1f - y / 700f).coerceIn(0f, 1f)
                }
                .background(Brush.radialGradient(listOf(ex.brandStart.copy(alpha = if (ex.isDark) 0.22f else 0.15f), Color.Transparent))),
        )
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Tablets and desktop windows: one comfortable column in the middle instead of edge-to-edge rows.
        val side = maxWidth.centeringPadding(720.dp)
        val wideTiles = maxWidth >= 640.dp
        LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = side, end = side, bottom = 28.dp + LocalBottomBarHeight.current)) {
            item(key = "hero") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 34.dp, bottom = 20.dp)
                        .graphicsLayer {
                            val y = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f
                            translationY = y * 0.45f
                            alpha = (1f - y / 420f).coerceIn(0f, 1f)
                            val sc = 1f - (y / 2400f).coerceIn(0f, 0.08f)
                            scaleX = sc; scaleY = sc
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val emblemShape = RoundedCornerShape(ex.cardRadius)
                    Box(
                        Modifier.size(66.dp)
                            .shadow(16.dp, emblemShape, ambientColor = ex.brandStart.copy(alpha = 0.55f), spotColor = ex.brandStart.copy(alpha = 0.55f))
                            .clip(emblemShape)
                            .background(ex.brand)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), emblemShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(QtIcons.Download, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp)) }
                    Text("DUO Tube", style = BrandTitle.copy(brush = ex.brand), modifier = Modifier.padding(top = 14.dp))
                    Text(
                        "Search, paste a link, or share from any app",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    com.edureminder.quicktube.core.designsystem.Badge(
                        text = "FAST · PRIVATE · ZERO TRACKING",
                        modifier = Modifier.padding(top = 10.dp),
                        color = ex.brandStart,
                    )
                    actions.openYouTubeAccount?.let { openYt ->
                        Row(
                            Modifier.padding(top = 10.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(50),
                                    intensity = QtGlassIntensity.ELEVATED,
                                    tint = if (ytAccount.connected) ex.brandStart else null,
                                )
                                .pressable(scaleDown = 0.96f, onClick = openYt)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (ytAccount.connected) {
                                com.edureminder.quicktube.core.ui.Avatar(
                                    url = ytAccount.avatarUrl.ifBlank { null },
                                    size = 22,
                                )
                                Text(
                                    ytAccount.name.ifBlank { "YouTube Connected" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF30D158)))
                            } else {
                                Icon(QtIcons.AccountCircle, null, tint = ex.brandStart, modifier = Modifier.size(18.dp))
                                Text(
                                    "Connect YouTube Account",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            item(key = "search") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row(
                        Modifier.fillMaxWidth().height(62.dp)
                            .shadow(14.dp, RoundedCornerShape(31.dp), ambientColor = ex.brandStart.copy(alpha = 0.25f), spotColor = ex.brandStart.copy(alpha = 0.25f))
                            .liquidGlass(RoundedCornerShape(31.dp), QtGlassIntensity.ELEVATED, borderWidth = 1.2.dp)
                            .pressable(scaleDown = 0.98f, onClick = { actions.openSearch("") })
                            .padding(start = 20.dp, end = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(QtIcons.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Text("Search or paste any link…", Modifier.weight(1f).padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(ex.brand)
                                .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(QtIcons.Download, "Download", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                    AnimatedVisibility(clip != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + slideOutHorizontally { fullWidth -> fullWidth }) {
                        val url = clip.orEmpty()
                        Row(
                            Modifier.padding(top = 14.dp).fillMaxWidth()
                                .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED, tint = ex.brandStart)
                                .pointerInput(url) {
                                    var swipeDistance = 0f
                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { _, delta -> swipeDistance += delta },
                                        onDragEnd = {
                                            if (swipeDistance > 100.dp.toPx()) {
                                                dismissedClipboard = url
                                                scope.launch { settingsStore.setDismissedClipboardUrl(url) }
                                                clip = null
                                            }
                                            swipeDistance = 0f
                                        },
                                        onDragCancel = { swipeDistance = 0f },
                                    )
                                }
                                .pressable(scaleDown = 0.98f, onClick = { actions.downloadUrl(url) })
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandTile(url, size = 40.dp, label = Urls.host(url) ?: "L")
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text("Download copied link", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            // Its own button: the formats sheet for this link, right here (the card itself opens the page).
                            QtIconButton(
                                icon = QtIcons.Download,
                                contentDescription = "Download",
                                onClick = {
                                    if (vm.opensInApp(url)) actions.downloadUrl(url) else sheet.open(Urls.normalize(url))
                                },
                                size = 44.dp,
                                iconSize = 21.dp,
                                style = QtIconStyle.FILLED,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    QuickSites(actions, onYouTube = onSeeTrending)
                }
            }
            if (showTrending && (feed.items.isNotEmpty() || feed.loading)) item(key = "trending") {
                DiscoverHeader("Recommended for you", QtIcons.TrendingUp, onSeeTrending)
                TrendingCarousel(feed.items.take(12), loading = feed.items.isEmpty(), onOpen = actions.openItem, onDownload = onDownload)
            }
            item(key = "features") {
                DiscoverHeader("DUO tools", QtIcons.Bolt, null)
                EqualHeightGrid(Modifier.padding(horizontal = 16.dp), columns = if (wideTiles) 3 else 2) {
                    FeatureTile("Bulk download", "Hundreds of links or a .txt file", QtIcons.Checklist, Color(0xFFFF8A3D), Modifier, actions.openBulk)
                    FeatureTile("Subscriptions", "Channels you follow and new videos", QtIcons.Notifications, Color(0xFF2FCB7A), Modifier, actions.openSubscriptions)
                    FeatureTile("Video playlists", "Create and manage video lists", QtIcons.PlaylistAdd, Color(0xFF4C8DFF), Modifier) { actions.openPlaylists(false) }
                    FeatureTile("Music playlists", "Organize your music collections", QtIcons.LibraryMusic, Color(0xFF9B6BFF), Modifier) { actions.openPlaylists(true) }
                    if (isMobilePlatform) {
                        FeatureTile("Browser", "Open a link in the in-app browser", QtIcons.Public, Color(0xFF4C8DFF), Modifier, actions.openSites)
                        FeatureTile("Private vault", "Hide files behind a PIN", QtIcons.Lock, Color(0xFFFF5C93), Modifier, actions.openVault)
                        FeatureTile("Watch history", "Pick up where you left off", QtIcons.History, Color(0xFFFF8A3D), Modifier, actions.openWatchHistory)
                    } else {
                        FeatureTile("Paste any link", "Supported sites and media links", QtIcons.ContentPaste, Color(0xFF4C8DFF), Modifier, actions.openSites)
                        FeatureTile("Music to MP3", "Search music and save audio", QtIcons.LibraryMusic, Color(0xFF9B6BFF), Modifier) { actions.openSearch("") }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun DiscoverHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onMore: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
        if (onMore != null) Row(
            Modifier.liquidGlass(RoundedCornerShape(50), QtGlassIntensity.SUBTLE)
                .pressable(scaleDown = 0.94f, onClick = onMore)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("See all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

/** Big snapping cards; the thumbnail drifts against the card as it moves (parallax), computed in the draw phase. */
@Composable
private fun TrendingCarousel(items: List<MediaItem>, loading: Boolean, onOpen: (MediaItem) -> Unit, onDownload: (MediaItem) -> Unit) {
    val ex = LocalQtExtras.current
    val cardShape = RoundedCornerShape(ex.cardRadius)
    val state = rememberLazyListState()
    val fling = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state)
    LazyRow(state = state, flingBehavior = fling, contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (loading) items(3) {
            Box(Modifier.width(290.dp).aspectRatio(16f / 10f).clip(cardShape).shimmer())
        }
        itemsIndexed(items, key = { _, it -> it.url }) { index, item ->
            Box(
                Modifier.width(290.dp).aspectRatio(16f / 10f).clip(cardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(0.9.dp, Color.White.copy(alpha = if (ex.isDark) 0.18f else 0.48f), cardShape)
                    .pressable(scaleDown = 0.97f, onClick = { onOpen(item) }),
            ) {
                coil3.compose.AsyncImage(
                    item.thumbnail, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                        if (info != null) {
                            val center = info.offset + info.size / 2f
                            val viewport = state.layoutInfo.viewportEndOffset / 2f
                            val d = ((center - viewport) / viewport).coerceIn(-1f, 1f)
                            scaleX = 1.18f; scaleY = 1.18f
                            translationX = -d * size.width * 0.08f
                        }
                    },
                )
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.85f)))))
                if (item.isLive || item.durationSec > 0) Box(
                    Modifier.align(Alignment.TopStart).padding(12.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (item.isLive) Color(0xFFE5243B) else Color.Black.copy(alpha = 0.62f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        if (item.isLive) "LIVE" else com.edureminder.quicktube.core.common.Format.duration(item.durationSec),
                        color = Color.White, style = MaterialTheme.typography.labelSmall,
                    )
                }
                Row(Modifier.align(Alignment.BottomStart).padding(14.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(item.uploader, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelMedium, maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                    if (!item.isLive) QtIconButton(
                        icon = QtIcons.Download,
                        contentDescription = "Download",
                        onClick = { onDownload(item) },
                        modifier = Modifier.padding(start = 10.dp),
                        tint = Color.White,
                        size = 42.dp,
                        iconSize = 20.dp,
                        style = QtIconStyle.GLASS,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureTile(
    title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color,
    modifier: Modifier, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(LocalQtExtras.current.cardRadius)
    Column(
        modifier.liquidGlass(shape, QtGlassIntensity.REGULAR, tint = tint)
            .pressable(scaleDown = 0.96f, onClick = onClick).padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconTile(icon, tint = tint, size = 42.dp)
            Icon(QtIcons.ChevronRight, null, tint = tint.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
        }
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * Two columns of tiles that all take the height of the tallest one, so every card is the same size and no text
 * is cut (wrapping titles or a large system font just make all cards taller).
 */
@Composable
private fun EqualHeightGrid(modifier: Modifier, gap: androidx.compose.ui.unit.Dp = 12.dp, columns: Int = 2, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val space = gap.roundToPx()
        val cellWidth = (constraints.maxWidth - space * (columns - 1)) / columns
        val cellHeight = measurables.maxOfOrNull { it.maxIntrinsicHeight(cellWidth) } ?: 0
        val cells = measurables.map { it.measure(androidx.compose.ui.unit.Constraints.fixed(cellWidth, cellHeight)) }
        val rows = (cells.size + columns - 1) / columns
        layout(constraints.maxWidth, (rows * cellHeight + (rows - 1) * space).coerceAtLeast(0)) {
            cells.forEachIndexed { i, cell -> cell.place((i % columns) * (cellWidth + space), (i / columns) * (cellHeight + space)) }
        }
    }
}

@Composable
private fun QuickSites(actions: HomeActions, onYouTube: () -> Unit) {
    val sites = listOf("YouTube" to "https://m.youtube.com/", "Instagram" to "https://www.instagram.com/",
        "Facebook" to "https://m.facebook.com/")
    val r = LocalQtExtras.current.cardRadius
    val shape = RoundedCornerShape(r)
    Row(
        Modifier.fillMaxWidth()
            .liquidGlass(shape, QtGlassIntensity.REGULAR)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        sites.forEach { (name, url) ->
            Column(
                // YouTube opens the app's YouTube tab; Instagram and Facebook open their websites.
                Modifier.weight(1f).clip(RoundedCornerShape((r - 4.dp).coerceAtLeast(10.dp)))
                    .pressable(scaleDown = 0.9f, onClick = { if (name == "YouTube") onYouTube() else actions.openUrl(url) }).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandTile(name, size = 50.dp)
                Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun FeedChips(vm: HomeViewModel, actions: HomeActions) {
    val category by vm.category.collectAsStateWithLifecycle()
    val ui by vm.feed.collectAsStateWithLifecycle()
    val ytState by vm.youtubeAccount.collectAsStateWithLifecycle()
    // Connected YouTube users get real account topic chips + Account/On-Device toggle; disconnected users see Connect YouTube pill + local topics.
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ytState.connected) {
            item(key = "yt-source-toggle") {
                QtChip(
                    text = if (ytState.feedEnabled) "Account Feed" else "On-Device",
                    selected = ytState.feedEnabled && category == com.edureminder.quicktube.core.data.FeedCategory.FOR_YOU,
                    icon = QtIcons.AutoAwesome,
                    onClick = { vm.toggleAccountFeed(!ytState.feedEnabled) },
                )
            }
            if (ytState.feedEnabled && ui.accountTopics.isNotEmpty() && category == com.edureminder.quicktube.core.data.FeedCategory.FOR_YOU) {
                item(key = "yt-subs-shortcut") {
                    QtChip(
                        com.edureminder.quicktube.core.data.FeedCategory.SUBSCRIPTIONS.label,
                        false,
                        { vm.selectCategory(com.edureminder.quicktube.core.data.FeedCategory.SUBSCRIPTIONS) },
                    )
                }
                items(ui.accountTopics, key = { "topic_${it.label}" }) { t ->
                    QtChip(t.label, t.selected, { vm.selectAccountTopic(t) })
                }
            } else {
                items(com.edureminder.quicktube.core.data.FeedCategory.entries, key = { it.name }) { c ->
                    QtChip(c.label, c == category, { vm.selectCategory(c) })
                }
            }
        } else {
            actions.openYouTubeAccount?.let { openConnect ->
                item(key = "yt-connect") {
                    QtChip(
                        text = "Connect YouTube",
                        selected = false,
                        icon = com.edureminder.quicktube.core.designsystem.icon.BrandIcons.YouTube,
                        onClick = openConnect,
                    )
                }
            }
            items(com.edureminder.quicktube.core.data.FeedCategory.entries, key = { it.name }) { c ->
                QtChip(c.label, c == category, { vm.selectCategory(c) })
            }
        }
    }
}

/** The feed under the YouTube tab's header, which covers its top [top]. */
@Composable
private fun FeedList(vm: HomeViewModel, actions: HomeActions, onDownload: (MediaItem) -> Unit, top: androidx.compose.ui.unit.Dp) {
    val ui by vm.feed.collectAsStateWithLifecycle()
    when {
        ui.loading && ui.items.isEmpty() -> Box(Modifier.padding(top = top)) { FeedSkeleton() }
        ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error!!, { vm.loadFeed(false) }, Modifier.fillMaxSize().padding(top = top))
        else -> {
            val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            PullToRefreshBox(
                ui.refreshing, onRefresh = { vm.loadFeed(true) }, Modifier.fillMaxSize(), state = pull,
                // The spinner comes down below the header, not under it.
                indicator = {
                    androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                        pull, ui.refreshing, Modifier.align(Alignment.TopCenter).padding(top = top),
                    )
                },
            ) {
            val state = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            state.OnNearEnd { vm.loadMoreFeed() }
            // One full-width card per row on phones; on tablets and desktop windows, as many ~340dp cards as fit.
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Adaptive(340.dp), state = state,
                contentPadding = PaddingValues(top = top + 10.dp, bottom = 24.dp + LocalBottomBarHeight.current),
            ) {
                if (ui.sessionExpired && actions.openYouTubeAccount != null) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }, key = "reauth-banner") {
                        com.edureminder.quicktube.core.designsystem.GlassCard(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            intensity = com.edureminder.quicktube.core.designsystem.QtGlassIntensity.ELEVATED,
                            tint = Color(0xFFFF0033),
                        ) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .pressable(scaleDown = 0.985f, onClick = actions.openYouTubeAccount)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(com.edureminder.quicktube.core.designsystem.icon.BrandIcons.YouTube, null, tint = Color(0xFFFF0033), modifier = Modifier.size(20.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("YouTube session expired", style = MaterialTheme.typography.titleSmall)
                                    Text("Showing your private on-device feed. Tap to reconnect.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                items(ui.items.size, key = { ui.items[it].url }) { i ->
                    val item = ui.items[i]
                    Box(Modifier.animateItem()) { VideoFeedCard(
                        item,
                        onClick = { actions.openItem(item) },
                        onDownload = { onDownload(item) },
                        onChannel = item.uploaderUrl?.let { u -> { actions.openChannel(u) } },
                    ) }
                }
                if (ui.loadingMore) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { FooterLoading() }
            }
            }
        }
    }
}
