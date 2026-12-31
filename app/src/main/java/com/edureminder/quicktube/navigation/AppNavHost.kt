package com.edureminder.quicktube.navigation

import com.edureminder.quicktube.chat.matrix.ui.MatrixChatScreen
import com.edureminder.quicktube.core.designsystem.QtTransitions
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import androidx.compose.animation.fadeIn
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.animation.fadeOut
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.edureminder.quicktube.core.data.LibraryRepository
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetHost
import com.edureminder.quicktube.core.ui.isWide
import androidx.compose.foundation.layout.fillMaxHeight
import com.edureminder.quicktube.core.model.DownloadStatus
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.navigation.*
import com.edureminder.quicktube.feature.browser.BookmarksScreen
import com.edureminder.quicktube.feature.browser.BrowserScreen
import com.edureminder.quicktube.feature.browser.HistoryScreen
import com.edureminder.quicktube.feature.browser.SitesScreen
import com.edureminder.quicktube.feature.home.HomeActions
import com.edureminder.quicktube.player.FloatingPlayerActivity
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHidden
import com.edureminder.quicktube.core.designsystem.QtEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.edureminder.quicktube.feature.settings.AboutScreen
import com.edureminder.quicktube.feature.settings.DownloadSettingsScreen
import com.edureminder.quicktube.feature.settings.NotificationSettingsScreen
import com.edureminder.quicktube.feature.settings.PlayerSettingsScreen
import com.edureminder.quicktube.feature.settings.PrivacySettingsScreen
import com.edureminder.quicktube.feature.settings.RegionScreen
import com.edureminder.quicktube.feature.settings.SettingsActions
import com.edureminder.quicktube.feature.settings.SettingsScreen
import com.edureminder.quicktube.feature.settings.ThemeSettingsScreen
import com.edureminder.quicktube.feature.tools.DeletedHistoryScreen
import com.edureminder.quicktube.feature.tools.LargeFilesScreen
import com.edureminder.quicktube.feature.tools.RecycleBinScreen
import com.edureminder.quicktube.feature.tools.StatusSaverScreen
import com.edureminder.quicktube.feature.tools.StorageCleanScreen
import com.edureminder.quicktube.feature.tools.VaultScreen
import com.edureminder.quicktube.feature.home.HomeScreen
import com.edureminder.quicktube.feature.home.HowToScreen
import com.edureminder.quicktube.feature.library.DownloadingScreen
import com.edureminder.quicktube.feature.library.LibraryScreen
import com.edureminder.quicktube.feature.player.MiniPlayer
import com.edureminder.quicktube.feature.player.PlayerScreen
import com.edureminder.quicktube.feature.search.SearchResultsScreen
import com.edureminder.quicktube.feature.search.SearchScreen
import com.edureminder.quicktube.feature.video.ListPageScreen
import com.edureminder.quicktube.feature.video.SavedVideosScreen
import com.edureminder.quicktube.feature.video.VideoScreen
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

private val tabs = listOf(
    NavTab(HomeRoute, "Home", QtIcons.Home, QtIcons.HomeFilled),
    NavTab(HomeRoute, "Music", QtIcons.MusicNote, QtIcons.MusicNote),
    NavTab(HomeRoute, "Videos", BrandIcons.YouTube, BrandIcons.YouTube),
    NavTab(LibraryRoute, "Files", QtIcons.Folder, QtIcons.Folder),
    NavTab(SettingsRoute, "Me", QtIcons.Person, QtIcons.Person),
)
private val libraryTabIndex = tabs.indexOfFirst { it.route is LibraryRoute }.coerceAtLeast(0)

@Composable
fun AppNavHost(nav: NavHostController, onReplayTutorial: () -> Unit = {}) {
    val router = koinInject<UrlRouter>()
    val context = androidx.compose.ui.platform.LocalContext.current
    val library = koinInject<LibraryRepository>()
    val backStack by nav.currentBackStackEntryAsState()
    val dest = backStack?.destination
    val onTab = tabs.any { t -> dest?.hierarchy?.any { it.hasRoute(t.route::class) } == true }
    val player = koinInject<com.edureminder.quicktube.core.media.PlayerController>()
    val playHistory = koinInject<com.edureminder.quicktube.core.data.PlaybackHistoryRepository>()
    val watchProgress by remember(playHistory) {
        playHistory.entries.map { list ->
            list.mapNotNull { e -> com.edureminder.quicktube.core.common.Urls.youtubeVideoId(e.pageUrl)?.let { it to e.progress } }.toMap()
        }
    }.collectAsStateWithLifecycle(emptyMap())
    val playing by player.state.collectAsStateWithLifecycle()
    // The floating window is showing the video instead.
    val floating by com.edureminder.quicktube.core.playerui.PipState.floating.collectAsStateWithLifecycle()
    val showMini = !floating && dest?.let { d ->
        !d.hasRoute(PlayerRoute::class) && !d.hasRoute(VideoRoute::class) && !d.hasRoute(MatrixChatRoute::class)
    } ?: false
    val barHidden = remember { mutableStateOf(false) }
    // The mini player only draws when something is loaded; nothing playing = no space kept for it.
    val miniVisible = showMini && !barHidden.value && playing.current != null
    val activeCount by remember(library) {
        library.downloads.map { l -> l.count { it.status != DownloadStatus.COMPLETED && it.deletedAt == 0L } }
    }.collectAsStateWithLifecycle(0)

    fun openUrl(url: String) {
        // The built-in YouTube (Sites list) is the Home screen's YouTube tab, not a web page.
        if (url == com.edureminder.quicktube.core.model.BUILT_IN_YOUTUBE_URL) {
            com.edureminder.quicktube.core.navigation.HomeTabs.show(com.edureminder.quicktube.core.navigation.HomeTabs.YOUTUBE)
            if (!nav.popBackStack<HomeRoute>(inclusive = false)) nav.navigate(HomeRoute) { launchSingleTop = true }
            return
        }
        nav.navigate(router.routeFor(url))
    }
    fun downloadUrl(url: String) = nav.navigate(router.routeForPasted(url))
    fun openItem(item: MediaItem) = nav.navigate(
        when (item.kind) {
            ItemKind.VIDEO -> VideoRoute(item.url, item.title.ifBlank { null }, item.thumbnail)
            ItemKind.CHANNEL -> ChannelRoute(item.url)
            ItemKind.PLAYLIST -> PlaylistRoute(item.url)
        },
    )

    val analytics = koinInject<com.edureminder.quicktube.core.analytics.Analytics>()
    // Screen views by route type only (e.g. "VideoRoute"), never the URL inside it.
    androidx.compose.runtime.LaunchedEffect(dest?.route) {
        dest?.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')?.let(analytics::screen)
    }
    val density = LocalDensity.current
    var overlayHeight by remember { mutableStateOf(0.dp) }
    // The phone's own navigation bar (gesture pill or buttons), which content must also clear.
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Surface (not a plain Box) so screens get the theme's content colour, like Scaffold provided before.
    androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
    com.edureminder.quicktube.core.designsystem.QtGlassBackdrop {
    // Tablets, foldables and phones in landscape: the tabs move to a side rail instead of the floating bottom bar.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val widthClass = com.edureminder.quicktube.core.ui.WidthClass.of(maxWidth)
    val rail = widthClass.isWide && onTab && !barHidden.value
    val homeTab by com.edureminder.quicktube.core.navigation.HomeTabs.selected.collectAsStateWithLifecycle()
    val selectedTab = if (dest?.hasRoute(HomeRoute::class) == true) {
        when (homeTab) {
            com.edureminder.quicktube.core.navigation.HomeTabs.MUSIC -> 1
            com.edureminder.quicktube.core.navigation.HomeTabs.YOUTUBE -> 2
            else -> 0
        }
    } else {
        tabs.indexOfFirst { t -> dest?.hierarchy?.any { it.hasRoute(t.route::class) } == true }
    }
    val selectTab = { i: Int ->
        when (i) {
            1 -> {
                if (dest?.hasRoute(HomeRoute::class) != true) nav.navigate(HomeRoute) { launchSingleTop = true }
                com.edureminder.quicktube.core.navigation.HomeTabs.show(com.edureminder.quicktube.core.navigation.HomeTabs.MUSIC)
            }
            2 -> {
                if (dest?.hasRoute(HomeRoute::class) != true) nav.navigate(HomeRoute) { launchSingleTop = true }
                com.edureminder.quicktube.core.navigation.HomeTabs.show(com.edureminder.quicktube.core.navigation.HomeTabs.YOUTUBE)
            }
            else -> {
                com.edureminder.quicktube.core.navigation.HomeTabs.show(com.edureminder.quicktube.core.navigation.HomeTabs.HOME)
                nav.navigate(tabs[i].route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
    CompositionLocalProvider(com.edureminder.quicktube.core.ui.LocalWidthClass provides widthClass) {
    Row(Modifier.fillMaxSize()) {
    if (rail) com.edureminder.quicktube.core.ui.QtNavRail(
        tabs.map { com.edureminder.quicktube.core.ui.QtNavItem(it.label, it.icon, it.selectedIcon) }, selectedTab.coerceAtLeast(0), { selectTab(it) },
        badges = mapOf(libraryTabIndex to activeCount), expanded = widthClass == com.edureminder.quicktube.core.ui.WidthClass.EXPANDED,
    )
    Box(Modifier.weight(1f).fillMaxHeight()) {
        // Tab screens draw behind the floating bar (and see their content through the gaps around it);
        // other screens simply stop above the mini player.
        CompositionLocalProvider(
            // Tab screens: the floating bar, or at least the navigation bar when it's hidden. Other screens: the
            // navigation bar, unless the mini player's space below already covers it.
            LocalBottomBarHeight provides if (onTab) maxOf(overlayHeight, navBar) else if (overlayHeight > 0.dp) 0.dp else navBar, LocalBottomBarHidden provides barHidden,
            // Red "watched" bars on YouTube thumbnails everywhere, from the watch history.
            com.edureminder.quicktube.core.ui.LocalWatchProgress provides watchProgress,
        ) {
        NavHost(
            nav, startDestination = HomeRoute,
            // Above the mini player on other screens; that space already covers the navigation bar, so screens' own
            // navigation-bar padding is marked as used (else they'd leave an empty strip on top of it).
            modifier = Modifier.fillMaxSize().padding(bottom = if (onTab) 0.dp else overlayHeight)
                .consumeWindowInsets(PaddingValues(bottom = if (onTab) 0.dp else overlayHeight)),
            enterTransition = QtTransitions.push,
            exitTransition = QtTransitions.pushExit,
            popEnterTransition = QtTransitions.popEnter,
            popExitTransition = QtTransitions.popExit,
            // No predictive back. Android 16 ignores the app's opt-out for apps targeting it, so the gesture's progress
            // must not drive any animation here: the screen stays still while the finger moves, then simply goes back.
            predictivePopEnterTransition = { EnterTransition.None },
            predictivePopExitTransition = { ExitTransition.None },
        ) {
            composable<HomeRoute>(
                enterTransition = QtTransitions.tabEnter, exitTransition = QtTransitions.tabExit,
                popEnterTransition = QtTransitions.tabEnter, popExitTransition = QtTransitions.tabExit,
            ) {
                HomeScreen(
                    HomeActions(
                        openSearch = { nav.navigate(SearchRoute(it)) },
                        openUrl = ::openUrl,
                        downloadUrl = ::downloadUrl,
                        openItem = ::openItem,
                        openWatchHistory = { nav.navigate(com.edureminder.quicktube.core.navigation.WatchHistoryRoute) },
                        playMusic = { songs, index ->
                            player.play(songs.map { com.edureminder.quicktube.core.media.OnlineAudio.item(it.url, it.title, it.uploader, it.thumbnail) }, index, audioOnly = true)
                            nav.navigate(PlayerRoute) { launchSingleTop = true }
                        },
                        openChannel = { nav.navigate(ChannelRoute(it)) },
                        openHowTo = { nav.navigate(HowToRoute(it)) },
                        openSites = { nav.navigate(SitesRoute) },
                        openLibrary = {
                            nav.navigate(LibraryRoute) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        openVault = { nav.navigate(VaultRoute) },
                        openStatusSaver = { nav.navigate(StatusSaverRoute) },
                        openBulk = { nav.navigate(BulkRoute()) },
                        openSubscriptions = { nav.navigate(SubscriptionsRoute) },
                        openPlaylists = { music -> nav.navigate(LocalPlaylistsRoute(music)) },
                        openLocalPlaylist = { id -> nav.navigate(LocalPlaylistRoute(id)) },
                        openYouTubeAccount = { nav.navigate(YouTubeAccountRoute) },
                        openSpotifyAccount = { nav.navigate(SpotifyAccountRoute) },
                        openMatrixChat = { nav.navigate(MatrixChatRoute()) },
                        openTutorial = onReplayTutorial,
                        openSettings = {
                            nav.navigate(SettingsRoute) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    ),
                    Modifier.statusBarsPadding(),
                )
            }
            composable<LibraryRoute>(
                enterTransition = QtTransitions.tabEnter, exitTransition = QtTransitions.tabExit,
                popEnterTransition = QtTransitions.tabEnter, popExitTransition = QtTransitions.tabExit,
            ) {
                LibraryScreen(
                    onOpenDownloading = { nav.navigate(DownloadingRoute) },
                    onOpenPlayer = { nav.navigate(PlayerRoute) { launchSingleTop = true } },
                    onOpenSource = ::openUrl,
                    onOpenSaved = { nav.navigate(SavedVideosRoute) },
                )
            }
            composable<SettingsRoute>(
                enterTransition = QtTransitions.tabEnter, exitTransition = QtTransitions.tabExit,
                popEnterTransition = QtTransitions.tabEnter, popExitTransition = QtTransitions.tabExit,
            ) {
                SettingsScreen(
                    SettingsActions(
                        downloadSettings = { nav.navigate(DownloadSettingsRoute) },
                        playerSettings = { nav.navigate(PlayerSettingsRoute) },
                        notificationSettings = { nav.navigate(NotificationSettingsRoute) },
                        theme = { nav.navigate(ThemeSettingsRoute) },
                        privacySettings = { nav.navigate(PrivacySettingsRoute) },
                        backup = { nav.navigate(BackupRoute) },
                        youtubeAccount = { nav.navigate(YouTubeAccountRoute) },
                        spotifyAccount = { nav.navigate(SpotifyAccountRoute) },
                        recycleBin = { nav.navigate(RecycleBinRoute) },
                        deletedHistory = { nav.navigate(DeletedHistoryRoute) },
                        statusSaver = { nav.navigate(StatusSaverRoute) },
                        vault = { nav.navigate(VaultRoute) },
                        mediaTrimmer = { nav.navigate(MediaTrimmerRoute) },
                        storageClean = { nav.navigate(StorageCleanRoute) },
                        largeFiles = { nav.navigate(LargeFilesRoute) },
                        region = { nav.navigate(LanguageRoute) },
                        about = { nav.navigate(AboutRoute) },
                        matrixChat = { nav.navigate(MatrixChatRoute()) },
                        replayTutorial = onReplayTutorial,
                        library = {
                            nav.navigate(LibraryRoute) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        watchHistory = { nav.navigate(WatchHistoryRoute) },
                        subscriptions = { nav.navigate(SubscriptionsRoute) },
                        playlists = { nav.navigate(LocalPlaylistsRoute(false)) },
                        update = { nav.navigate(UpdateRoute) },
                        helpCenter = { nav.navigate(HelpCenterRoute) },
                    ),
                )
            }
            composable<UpdateRoute> { com.edureminder.quicktube.feature.settings.UpdateScreen(nav::popBackStack) }
            composable<HelpCenterRoute> {
                com.edureminder.quicktube.feature.home.HelpCenterScreen(
                    onBack = nav::popBackStack,
                    openInBrowser = ::openUrl,
                    openStatusSaver = { nav.navigate(StatusSaverRoute) },
                )
            }
            composable<MatrixChatRoute> { e ->
                val route = e.toRoute<MatrixChatRoute>()
                MatrixChatScreen(onBack = nav::popBackStack, initialRoomId = route.roomId)
            }
            composable<DownloadSettingsRoute> { DownloadSettingsScreen(nav::popBackStack) }
            composable<PlayerSettingsRoute> { PlayerSettingsScreen(nav::popBackStack) }
            composable<NotificationSettingsRoute> { NotificationSettingsScreen(nav::popBackStack) }
            composable<ThemeSettingsRoute> { ThemeSettingsScreen(nav::popBackStack) }
            composable<PrivacySettingsRoute> {
                PrivacySettingsScreen(
                    onBack = nav::popBackStack,
                    onOpenVault = { nav.navigate(VaultRoute) },
                )
            }
            composable<BackupRoute> { com.edureminder.quicktube.feature.settings.BackupScreen(nav::popBackStack) }
            composable<YouTubeAccountRoute> { com.edureminder.quicktube.feature.browser.YouTubeConnectScreen(nav::popBackStack) }
            composable<SpotifyAccountRoute> {
                com.edureminder.quicktube.feature.browser.SpotifyConnectScreen(
                    onBack = nav::popBackStack,
                    onOpenSpotifyWeb = { nav.navigate(BrowserRoute("https://open.spotify.com/")) },
                )
            }
            composable<LanguageRoute> { RegionScreen(nav::popBackStack) }
            composable<AboutRoute> { AboutScreen(nav::popBackStack) }
            composable<RecycleBinRoute> { RecycleBinScreen(nav::popBackStack, onHistory = { nav.navigate(DeletedHistoryRoute) }) }
            composable<DeletedHistoryRoute> { DeletedHistoryScreen(nav::popBackStack) }
            composable<VaultRoute> { VaultScreen(nav::popBackStack, onOpenPlayer = { nav.navigate(PlayerRoute) { launchSingleTop = true } }) }
            composable<MediaTrimmerRoute> { com.edureminder.quicktube.feature.tools.MediaTrimmerScreen(nav::popBackStack) }
            composable<StorageCleanRoute> { StorageCleanScreen(nav::popBackStack) }
            composable<LargeFilesRoute> { LargeFilesScreen(nav::popBackStack) }
            composable<SearchRoute> { e ->
                SearchScreen(
                    e.toRoute<SearchRoute>().initial,
                    onBack = nav::popBackStack,
                    onSearch = { q -> nav.navigate(SearchResultsRoute(q)) { popUpTo<SearchRoute> { inclusive = true } } },
                    onOpenUrl = { u -> nav.navigate(router.routeFor(u)) { popUpTo<SearchRoute> { inclusive = true } } },
                    onDownloadUrl = { u -> nav.navigate(router.routeForPasted(u)) { popUpTo<SearchRoute> { inclusive = true } } },
                )
            }
            composable<SearchResultsRoute> { e ->
                val q = e.toRoute<SearchResultsRoute>().query
                SearchResultsScreen(
                    q, onBack = nav::popBackStack,
                    onEditQuery = { nav.navigate(SearchRoute(q)) },
                    onOpen = ::openItem, onOpenUrl = ::openUrl,
                )
            }
            composable<VideoRoute> { e ->
                val r = e.toRoute<VideoRoute>()
                VideoScreen(r.url, previewTitle = r.title, previewThumbnail = r.thumbnail, onBack = nav::popBackStack, onOpen = ::openItem,
                    onChannel = { nav.navigate(ChannelRoute(it)) },
                    onPip = { FloatingPlayerActivity.start(context) },
                    onPlayNext = { item -> nav.navigate(VideoRoute(item.url, item.title.ifBlank { null }, item.thumbnail)) { popUpTo<VideoRoute> { inclusive = true } } })
            }
            composable<SubscriptionsRoute> {
                com.edureminder.quicktube.feature.video.SubscriptionsScreen(nav::popBackStack, onOpen = ::openItem, onChannel = { nav.navigate(ChannelRoute(it)) })
            }
            composable<SavedVideosRoute> { SavedVideosScreen(nav::popBackStack, onOpen = ::openItem) }
            composable<com.edureminder.quicktube.core.navigation.WatchHistoryRoute> {
                com.edureminder.quicktube.feature.video.WatchHistoryScreen(nav::popBackStack, onOpen = ::openItem)
            }
            composable<ChannelRoute> { e -> ListPageScreen(e.toRoute<ChannelRoute>().url, true, nav::popBackStack, ::openItem) }
            composable<PlaylistRoute> { e -> ListPageScreen(e.toRoute<PlaylistRoute>().url, false, nav::popBackStack, ::openItem) }
            composable<BulkRoute> { e ->
                val r = e.toRoute<BulkRoute>()
                com.edureminder.quicktube.feature.home.BulkScreen(r.text, r.name, nav::popBackStack,
                    onOpenJob = { id -> nav.navigate(BulkJobRoute(id)) { popUpTo<BulkRoute> { inclusive = false } } })
            }
            composable<LocalPlaylistsRoute> { e ->
                com.edureminder.quicktube.feature.video.LocalPlaylistsScreen(e.toRoute<LocalPlaylistsRoute>().music, nav::popBackStack,
                    onOpen = { id -> nav.navigate(LocalPlaylistRoute(id)) })
            }
            composable<LocalPlaylistRoute> { e ->
                com.edureminder.quicktube.feature.video.LocalPlaylistScreen(
                    e.toRoute<LocalPlaylistRoute>().id, nav::popBackStack,
                    onPlay = { list, items, index ->
                        if (list.isMusic) {
                            player.play(items.map { com.edureminder.quicktube.core.media.OnlineAudio.item(it.url, it.title, it.uploader, it.thumbnail) }, index, audioOnly = true)
                            nav.navigate(PlayerRoute) { launchSingleTop = true }
                        } else {
                            // The video page plays the rest of the playlist one after another.
                            com.edureminder.quicktube.core.navigation.VideoQueue.start(list.name, items)
                            val v = items[index]
                            nav.navigate(VideoRoute(v.url, v.title.ifBlank { null }, v.thumbnail))
                        }
                    },
                    onDownloadAll = { name, links -> nav.navigate(BulkRoute(links.joinToString("\n"), name)) },
                )
            }
            composable<BulkJobRoute> { e ->
                com.edureminder.quicktube.feature.home.BulkJobScreen(e.toRoute<BulkJobRoute>().id, nav::popBackStack,
                    onOpenLink = ::openUrl, onOpenDownloads = { nav.navigate(DownloadingRoute) })
            }
            composable<HowToRoute> { e ->
                HowToScreen(e.toRoute<HowToRoute>().platform, nav::popBackStack, openInBrowser = ::openUrl,
                    openStatusSaver = { nav.navigate(StatusSaverRoute) })
            }
            composable<DownloadingRoute> { DownloadingScreen(nav::popBackStack) }
            composable<PlayerRoute> {
                // Songs get the music player; videos and files the video player.
                if (com.edureminder.quicktube.core.media.OnlineAudio.isMusic(playing.current)) com.edureminder.quicktube.feature.player.MusicPlayerScreen(onBack = nav::popBackStack)
                else PlayerScreen(onBack = nav::popBackStack, onPip = { FloatingPlayerActivity.start(context) })
            }
            composable<BrowserRoute> { e ->
                val r = e.toRoute<BrowserRoute>()
                BrowserScreen(
                    r.url,
                    autoDownload = r.autoDownload,
                    onClose = nav::popBackStack,
                    onOpenVideo = { nav.navigate(VideoRoute(it)) },
                    onOpenHistory = { nav.navigate(BrowserHistoryRoute) },
                    onOpenBookmarks = { nav.navigate(BookmarksRoute) },
                    onBulk = { name, links -> nav.navigate(BulkRoute(links.joinToString("\n"), name)) },
                )
            }
            composable<SitesRoute> { SitesScreen(nav::popBackStack, onOpen = ::openUrl, onHistory = { nav.navigate(BrowserHistoryRoute) }) }
            composable<BrowserHistoryRoute> { HistoryScreen(nav::popBackStack, onOpen = ::openUrl) }
            composable<BookmarksRoute> { BookmarksScreen(nav::popBackStack, onOpen = ::openUrl) }
            composable<StatusSaverRoute> { StatusSaverScreen(nav::popBackStack) }
        }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { overlayHeight = with(density) { it.height.toDp() } },
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = miniVisible,
                enter = androidx.compose.animation.slideInVertically(
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.80f, stiffness = 420f),
                    initialOffsetY = { it / 2 },
                ) + fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f),
                ),
                exit = androidx.compose.animation.slideOutVertically(
                    animationSpec = tween(180),
                    targetOffsetY = { it / 2 },
                ) + fadeOut(tween(140)) + scaleOut(targetScale = 0.94f),
            ) {
                MiniPlayer(onExpand = {
                    val cur = playing.current
                    if (cur != null && cur.id.startsWith("web:") && cur.isVideo) {
                        val url = cur.id.removePrefix("web:")
                        nav.navigate(VideoRoute(url, cur.title.ifBlank { null }, cur.artwork)) { launchSingleTop = true }
                    } else {
                        nav.navigate(PlayerRoute) { launchSingleTop = true }
                    }
                })
            }
            if (onTab && !barHidden.value && !rail) {
                FloatingNavBar(tabs, selectedTab, onSelect = { selectTab(it) }, badges = mapOf(libraryTabIndex to activeCount))
            } else if (miniVisible) Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
    }
    }
    }
    }
    }
    DownloadSheetHost(onOpenInBrowser = ::openUrl, onOpenExisting = { task ->
        val done = task.status == com.edureminder.quicktube.core.model.DownloadStatus.COMPLETED
        nav.navigate(if (done) LibraryRoute else DownloadingRoute) { launchSingleTop = true }
    })
}
