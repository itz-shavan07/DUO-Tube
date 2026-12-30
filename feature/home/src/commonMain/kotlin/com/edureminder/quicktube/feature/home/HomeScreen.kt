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
import com.edureminder.quicktube.core.designsystem.staggeredEntrance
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
    val openSpotifyAccount: (() -> Unit)? = null,
    val openMatrixChat: (() -> Unit)? = null,
    val openTutorial: (() -> Unit)? = null,
    val openSettings: () -> Unit = {},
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
            0 -> { if (vm.showTrending.value) vm.ensureFeed() }
            1 -> vm.ensureFeed()
        }
    }

    LaunchedEffect(pager.currentPage) { com.edureminder.quicktube.core.navigation.HomeTabs.select(pager.currentPage) }
    HorizontalPager(pager, modifier.fillMaxSize(), beyondViewportPageCount = 0) { page ->
        when (page) {
            0 -> DiscoverTab(
                vm = vm,
                actions = actions,
                onDownload = sheet::open,
                onSeeTrending = { scope.launch { pager.animateScrollToPage(1) } },
                onSeeMusic = { scope.launch { pager.animateScrollToPage(2) } },
            )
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
    val recentSearches by vm.recentSearches.collectAsStateWithLifecycle()
    var clip by remember { mutableStateOf<String?>(null) }
    var dismissedClipboard by rememberSaveable { mutableStateOf<String?>(null) }
    var pasteFeedback by remember { mutableStateOf<String?>(null) }

    val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused, clipboardRevision) {
        if (focused) {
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
        }
    }

    fun handleQuickPaste() {
        val raw = readClipboard().orEmpty().trim()
        val extracted = Urls.extractUrl(raw)
        when {
            extracted != null && vm.canDownload(extracted) -> {
                clip = extracted
                pasteFeedback = null
                if (vm.opensInApp(extracted)) actions.downloadUrl(extracted)
                else sheet.open(Urls.normalize(extracted))
            }
            raw.isNotBlank() -> {
                pasteFeedback = null
                actions.openSearch(raw.take(120))
            }
            else -> {
                pasteFeedback = "Clipboard is empty — copy a link or type to search"
            }
        }
    }

    val list = rememberLazyListState()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.TopCenter).size(420.dp)
                .graphicsLayer {
                    val y = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 1000f
                    translationY = -y * 0.35f
                    alpha = (1f - y / 700f).coerceIn(0f, 1f)
                }
                .background(Brush.radialGradient(listOf(ex.brandStart.copy(alpha = if (ex.isDark) 0.22f else 0.14f), Color.Transparent))),
        )
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = maxWidth.centeringPadding(740.dp)
            val wideTiles = maxWidth >= 640.dp
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = side, end = side, bottom = 28.dp + LocalBottomBarHeight.current),
            ) {
                item(key = "header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 14.dp)
                            .graphicsLayer {
                                val y = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f
                                translationY = y * 0.25f
                                alpha = (1f - y / 460f).coerceIn(0f, 1f)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val emblemShape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier
                                .size(42.dp)
                                .shadow(10.dp, emblemShape, ambientColor = ex.brandStart.copy(alpha = 0.42f), spotColor = ex.brandStart.copy(alpha = 0.42f))
                                .clip(emblemShape)
                                .background(ex.brand)
                                .border(1.dp, Color.White.copy(alpha = 0.30f), emblemShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(QtIcons.PlayCircle, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(23.dp))
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                            Text(
                                "DUO Tube",
                                style = MaterialTheme.typography.headlineSmall.copy(brush = ex.brand),
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "Media · Music · Privacy",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        actions.openTutorial?.let { openGuide ->
                            QtIconButton(
                                icon = QtIcons.Help,
                                contentDescription = "App tour & tips",
                                onClick = openGuide,
                                size = 42.dp,
                                iconSize = 20.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = QtIconStyle.GLASS,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                        actions.openYouTubeAccount?.let { openYt ->
                            Row(
                                Modifier
                                    .liquidGlass(
                                        shape = RoundedCornerShape(50),
                                        intensity = QtGlassIntensity.ELEVATED,
                                        tint = if (ytAccount.connected) ex.brandStart else null,
                                    )
                                    .pressable(scaleDown = 0.95f, haptic = true, onClick = openYt)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (ytAccount.connected) {
                                    com.edureminder.quicktube.core.ui.Avatar(
                                        url = ytAccount.avatarUrl.ifBlank { null },
                                        size = 20,
                                    )
                                    Text(
                                        ytAccount.name.ifBlank { "Live" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Box(
                                        Modifier.size(7.dp).clip(CircleShape)
                                            .background(com.edureminder.quicktube.core.designsystem.QtColors.Success),
                                    )
                                } else {
                                    Icon(QtIcons.AccountCircle, null, tint = ex.brandStart, modifier = Modifier.size(18.dp))
                                    Text("Connect", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                item(key = "search") {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .shadow(12.dp, RoundedCornerShape(28.dp), ambientColor = ex.brandStart.copy(alpha = 0.20f), spotColor = ex.brandStart.copy(alpha = 0.20f))
                                .liquidGlass(RoundedCornerShape(28.dp), QtGlassIntensity.ELEVATED, borderWidth = 1.dp)
                                .pressable(scaleDown = 0.985f, onClick = { actions.openSearch("") })
                                .padding(start = 18.dp, end = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(QtIcons.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                            Text(
                                "Search or paste a link…",
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(ex.brand)
                                    .border(0.9.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(21.dp))
                                    .pressable(scaleDown = 0.93f, haptic = true, onClick = ::handleQuickPaste)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(QtIcons.ContentPaste, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                Text("Paste", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        AnimatedVisibility(
                            visible = pasteFeedback != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut(),
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .liquidGlass(RoundedCornerShape(14.dp), QtGlassIntensity.SUBTLE)
                                    .pressable(scaleDown = 0.99f, onClick = { pasteFeedback = null })
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(QtIcons.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                Text(
                                    pasteFeedback.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(QtIcons.Close, "Dismiss", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }

                        AnimatedVisibility(
                            visible = clip != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + slideOutHorizontally { fullWidth -> fullWidth },
                        ) {
                            val url = clip.orEmpty()
                            val detectedBadge = remember(url) { detectPlatformBadge(url) }
                            Row(
                                Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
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
                                    .pressable(scaleDown = 0.985f, onClick = { actions.downloadUrl(url) })
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BrandTile(url, size = 40.dp, label = Urls.host(url) ?: "L")
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(detectedBadge, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        com.edureminder.quicktube.core.designsystem.Badge("Ready", color = ex.brandStart)
                                    }
                                    Text(
                                        url,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    QtIconButton(
                                        icon = QtIcons.Play,
                                        contentDescription = "Watch or Open",
                                        onClick = { actions.downloadUrl(url) },
                                        size = 42.dp,
                                        iconSize = 20.dp,
                                        style = QtIconStyle.TINTED,
                                    )
                                    QtIconButton(
                                        icon = QtIcons.Download,
                                        contentDescription = "Download",
                                        onClick = {
                                            if (vm.opensInApp(url)) actions.downloadUrl(url) else sheet.open(Urls.normalize(url))
                                        },
                                        size = 42.dp,
                                        iconSize = 20.dp,
                                        style = QtIconStyle.FILLED,
                                    )
                                }
                            }
                        }

                        if (recentSearches.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier.padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(recentSearches.take(6), key = { "recent_$it" }) { q ->
                                    QtChip(
                                        text = q,
                                        selected = false,
                                        icon = QtIcons.History,
                                        onClick = { actions.openSearch(q) },
                                    )
                                }
                            }
                        } else {
                            val hotTerms = remember {
                                listOf("Trending songs", "Bhojpuri", "Hindi", "South movies", "Ringtone", "Sad song")
                            }
                            LazyRow(
                                modifier = Modifier.padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(hotTerms, key = { "hot_$it" }) { term ->
                                    QtChip(
                                        text = term,
                                        selected = false,
                                        icon = QtIcons.TrendingUp,
                                        onClick = { actions.openSearch(term) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "apps") {
                    DiscoverHeader("Explore DUO", null)
                    EqualHeightGrid(Modifier.padding(horizontal = 16.dp), columns = if (wideTiles) 3 else 2) {
                        DashboardTile(
                            index = 0,
                            title = "YouTube",
                            subtitle = "Feed, Shorts & search",
                            icon = com.edureminder.quicktube.core.designsystem.icon.BrandIcons.YouTube,
                            tint = Color(0xFFFF2442),
                            onClick = onSeeTrending,
                        )
                        DashboardTile(
                            index = 1,
                            title = "Music",
                            subtitle = "Vibes, playlists & lyrics",
                            icon = QtIcons.MusicNote,
                            tint = Color(0xFF9B6BFF),
                            onClick = onSeeMusic,
                        )
                        if (isMobilePlatform) {
                            DashboardTile(
                                index = 2,
                                title = "Status Saver",
                                subtitle = "Save WhatsApp media",
                                icon = com.edureminder.quicktube.core.designsystem.icon.BrandIcons.WhatsApp,
                                tint = Color(0xFF2FCB7A),
                                onClick = actions.openStatusSaver,
                            )
                        }
                        DashboardTile(
                            index = 3,
                            title = "Instagram",
                            subtitle = "Built-in Reels & feed viewer",
                            icon = com.edureminder.quicktube.core.designsystem.icon.BrandIcons.Instagram,
                            tint = Color(0xFFE1306C),
                            onClick = { actions.openUrl("https://www.instagram.com/") },
                        )
                        val openChat = actions.openMatrixChat
                        if (openChat != null) {
                            DashboardTile(
                                index = 4,
                                title = "Private Chat",
                                subtitle = "Encrypted Matrix rooms",
                                icon = QtIcons.Lock,
                                tint = Color(0xFF4C8DFF),
                                onClick = openChat,
                            )
                        } else {
                            DashboardTile(
                                index = 4,
                                title = "Player",
                                subtitle = "Downloads & library",
                                icon = QtIcons.PlayCircle,
                                tint = Color(0xFF4C8DFF),
                                onClick = actions.openLibrary,
                            )
                        }
                        if (isMobilePlatform) {
                            DashboardTile(
                                index = 5,
                                title = "Vault",
                                subtitle = "Locked private media",
                                icon = QtIcons.Shield,
                                tint = Color(0xFFFF5C93),
                                onClick = actions.openVault,
                            )
                        }
                    }
                }

                if (showTrending && (feed.items.isNotEmpty() || feed.loading)) {
                    item(key = "trending") {
                        DiscoverHeader("Recommended for you", onSeeTrending)
                        TrendingCarousel(
                            feed.items.take(12),
                            loading = feed.items.isEmpty(),
                            onOpen = actions.openItem,
                            onDownload = onDownload,
                        )
                    }
                }

                item(key = "shortcuts") {
                    DiscoverHeader("Quick shortcuts", null)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "sc_bulk") {
                            QtChip("Bulk download", false, actions.openBulk, icon = QtIcons.Checklist)
                        }
                        item(key = "sc_subs") {
                            QtChip("Subscriptions", false, actions.openSubscriptions, icon = QtIcons.Subscriptions)
                        }
                        item(key = "sc_vlist") {
                            QtChip("Video playlists", false, { actions.openPlaylists(false) }, icon = QtIcons.PlaylistPlay)
                        }
                        item(key = "sc_mlist") {
                            QtChip("Music playlists", false, { actions.openPlaylists(true) }, icon = QtIcons.LibraryMusic)
                        }
                        if (isMobilePlatform) {
                            item(key = "sc_history") {
                                QtChip("Watch history", false, actions.openWatchHistory, icon = QtIcons.History)
                            }
                            item(key = "sc_browser") {
                                QtChip("Web browser", false, actions.openSites, icon = QtIcons.Public)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun detectPlatformBadge(url: String): String {
    val low = url.lowercase()
    return when {
        com.edureminder.quicktube.core.common.Urls.isYouTubeShortsUrl(url) || low.contains("youtube.com/shorts/") -> "YouTube Shorts"
        low.contains("youtube.com") || low.contains("youtu.be") -> "YouTube Link"
        low.contains("instagram.com") -> "Instagram Link"
        else -> "Media Link"
    }
}

@Composable
private fun DiscoverHeader(title: String, onMore: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (onMore != null) Row(
            Modifier.liquidGlass(RoundedCornerShape(50), QtGlassIntensity.SUBTLE)
                .pressable(scaleDown = 0.94f, onClick = onMore)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("See all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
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
    LazyRow(state = state, flingBehavior = fling, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        size = 44.dp,
                        iconSize = 20.dp,
                        style = QtIconStyle.GLASS,
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardTile(
    index: Int,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(LocalQtExtras.current.cardRadius)
    Column(
        modifier
            .staggeredEntrance(index)
            .liquidGlass(shape, QtGlassIntensity.ELEVATED, tint = tint)
            .pressable(scaleDown = 0.96f, haptic = true, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        IconTile(icon, tint = tint, size = 42.dp)
        Column(Modifier.padding(top = 12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
    val savedRepo = koinInject<com.edureminder.quicktube.core.data.SavedVideosRepository>()
    val toast = com.edureminder.quicktube.core.ui.rememberToaster()
    val share = com.edureminder.quicktube.core.ui.rememberTextSharer()
    val scope = rememberCoroutineScope()
    var overflowItem by remember { mutableStateOf<MediaItem?>(null) }

    when {
        ui.loading && ui.items.isEmpty() -> Box(Modifier.padding(top = top)) { FeedSkeleton() }
        ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error!!, { vm.loadFeed(false) }, Modifier.fillMaxSize().padding(top = top))
        else -> {
            val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            PullToRefreshBox(
                ui.refreshing, onRefresh = { vm.loadFeed(true) }, Modifier.fillMaxSize(), state = pull,
                // Show the lightweight DUO Tube branded emblem during feed refreshes.
                indicator = {
                    if (ui.refreshing || pull.distanceFraction > 0.1f) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = top + 8.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            com.edureminder.quicktube.core.ui.DuoBrandedLoader(
                                label = "",
                                compact = true,
                                modifier = Modifier.size(48.dp),
                            )
                        }
                    }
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
                    Box(Modifier.animateItem()) {
                        VideoFeedCard(
                            item = item,
                            onClick = { actions.openItem(item) },
                            onDownload = { onDownload(item) },
                            onChannel = item.uploaderUrl?.let { u -> { actions.openChannel(u) } },
                            onMore = { overflowItem = item },
                        )
                    }
                }
                if (ui.loadingMore) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { FooterLoading() }
            }
            }
        }
    }

    overflowItem?.let { item ->
        com.edureminder.quicktube.core.ui.VideoOverflowSheet(
            item = item,
            onDismiss = { overflowItem = null },
            onPlayNext = {
                com.edureminder.quicktube.core.navigation.VideoQueue.start(item.title, listOf(item))
                toast.show("Queued next", long = false)
            },
            onSaveWatchLater = {
                scope.launch {
                    savedRepo.save(
                        com.edureminder.quicktube.core.model.SavedVideo(
                            item.url, item.title, item.thumbnail, item.uploader, item.durationSec,
                        ),
                    )
                    toast.show("Saved to Watch Later", long = false)
                }
            },
            onListenMusic = { actions.playMusic(listOf(item), 0) },
            onDownload = { onDownload(item) },
            onShare = { share(item.title, item.url) },
            onNotInterested = {
                vm.dismissFeedItem(item.url)
                toast.show("Removed from your feed", long = false)
            },
            onReport = { toast.show("Thanks — feedback noted", long = false) },
        )
    }
}
