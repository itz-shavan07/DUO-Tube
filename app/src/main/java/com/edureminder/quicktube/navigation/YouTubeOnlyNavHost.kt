package com.edureminder.quicktube.navigation

import com.edureminder.quicktube.player.FloatingPlayerActivity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetHost
import com.edureminder.quicktube.core.media.PlayerController
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.navigation.*
import com.edureminder.quicktube.core.playerui.PipState
import com.edureminder.quicktube.feature.home.HomeActions
import com.edureminder.quicktube.feature.home.HomeScreen
import com.edureminder.quicktube.feature.library.DownloadingScreen
import com.edureminder.quicktube.feature.player.MiniPlayer
import com.edureminder.quicktube.feature.player.PlayerScreen
import com.edureminder.quicktube.feature.settings.AboutScreen
import com.edureminder.quicktube.feature.settings.PlayerSettingsScreen
import com.edureminder.quicktube.feature.settings.ThemeSettingsScreen
import com.edureminder.quicktube.feature.video.ListPageScreen
import com.edureminder.quicktube.feature.video.LikedVideosScreen
import com.edureminder.quicktube.feature.video.SubscriptionsScreen
import com.edureminder.quicktube.feature.video.VideoScreen
import com.edureminder.quicktube.feature.video.WatchHistoryScreen
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private val youtubeEditionTabs = listOf(
    NavTab(HomeRoute, "YouTube", BrandIcons.YouTube, BrandIcons.YouTube),
    NavTab(DownloadingRoute, "Downloads", QtIcons.Download, QtIcons.Download),
    NavTab(SettingsRoute, "Settings", QtIcons.Settings, QtIcons.SettingsFilled),
)

/**
 * Isolated navigation graph for the YouTube edition. Legacy destinations remain in source for safe migration,
 * but cannot be reached from this graph or its share/link router.
 */
@Composable
fun YouTubeOnlyNavHost(nav: NavHostController) {
    val router = koinInject<UrlRouter>()
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = koinInject<PlayerController>()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val onHome = destination?.hasRoute(HomeRoute::class) == true
    val onDownloads = destination?.hasRoute(DownloadingRoute::class) == true
    val onSettings = destination?.hasRoute(SettingsRoute::class) == true
    val onTopLevel = onHome || onDownloads || onSettings
    val playback by player.state.collectAsStateWithLifecycle()
    val floating by PipState.floating.collectAsStateWithLifecycle()
    val miniVisible = playback.current != null && !floating &&
        destination?.let { !it.hasRoute(PlayerRoute::class) && !it.hasRoute(VideoRoute::class) } ?: true
    val selected = when {
        onHome -> 0
        onDownloads -> 1
        onSettings -> 2
        else -> -1
    }

    fun openUrl(url: String) {
        val route = router.routeFor(url)
        if (route == HomeRoute) {
            nav.navigate(HomeRoute) { launchSingleTop = true }
        } else {
            nav.navigate(route) { launchSingleTop = true }
        }
    }
    fun downloadUrl(url: String) {
        val route = router.routeForPasted(url)
        if (route != HomeRoute) nav.navigate(route) { launchSingleTop = true }
    }
    fun openItem(item: MediaItem) {
        nav.navigate(when (item.kind) {
            ItemKind.VIDEO -> VideoRoute(item.url, item.title.ifBlank { null }, item.thumbnail)
            ItemKind.CHANNEL -> ChannelRoute(item.url)
            ItemKind.PLAYLIST -> PlaylistRoute(item.url)
        })
    }

    Box(Modifier.fillMaxSize()) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalBottomBarHeight provides if (onTopLevel) 82.dp else 0.dp,
        ) {
            NavHost(
                navController = nav,
                startDestination = HomeRoute,
                modifier = Modifier.fillMaxSize().padding(
                    bottom = when {
                        onTopLevel && miniVisible -> 154.dp
                        onTopLevel -> 82.dp
                        miniVisible -> 76.dp
                        else -> 0.dp
                    },
                ),
            ) {
                composable<HomeRoute> {
                    HomeScreen(
                        HomeActions(
                            openSearch = {},
                            openUrl = ::openUrl,
                            downloadUrl = ::downloadUrl,
                            openItem = ::openItem,
                            openChannel = { nav.navigate(ChannelRoute(it)) },
                            openHowTo = {},
                            openSites = {},
                            openWatchHistory = { nav.navigate(WatchHistoryRoute) },
                            openPlaylists = { music -> if (!music) nav.navigate(LocalPlaylistsRoute(false)) },
                            openSubscriptions = { nav.navigate(SubscriptionsRoute) },
                            playMusic = { _, _ -> },
                        ),
                        Modifier.statusBarsPadding(),
                    )
                }
                composable<VideoRoute> { entry ->
                    val route = entry.toRoute<VideoRoute>()
                    VideoScreen(
                        route.url,
                        previewTitle = route.title,
                        previewThumbnail = route.thumbnail,
                        onBack = nav::popBackStack,
                        onOpen = ::openItem,
                        onChannel = { nav.navigate(ChannelRoute(it)) },
                        onPip = { FloatingPlayerActivity.start(context) },
                        onPlayNext = { item ->
                            nav.navigate(VideoRoute(item.url, item.title.ifBlank { null }, item.thumbnail)) {
                                popUpTo<VideoRoute> { inclusive = true }
                            }
                        },
                    )
                }
                composable<ChannelRoute> { entry ->
                    ListPageScreen(entry.toRoute<ChannelRoute>().url, true, nav::popBackStack, ::openItem)
                }
                composable<PlaylistRoute> { entry ->
                    ListPageScreen(entry.toRoute<PlaylistRoute>().url, false, nav::popBackStack, ::openItem)
                }
                composable<WatchHistoryRoute> {
                    WatchHistoryScreen(nav::popBackStack, onOpen = ::openItem)
                }
                composable<SubscriptionsRoute> {
                    SubscriptionsScreen(nav::popBackStack, onOpen = ::openItem, onChannel = { nav.navigate(ChannelRoute(it)) })
                }
                composable<LikedVideosRoute> {
                    LikedVideosScreen(nav::popBackStack, onOpen = ::openItem)
                }
                composable<LocalPlaylistsRoute> { entry ->
                    val route = entry.toRoute<LocalPlaylistsRoute>()
                    if (route.music) nav.popBackStack() else {
                        com.edureminder.quicktube.feature.video.LocalPlaylistsScreen(
                            false, nav::popBackStack, onOpen = { nav.navigate(LocalPlaylistRoute(it)) },
                        )
                    }
                }
                composable<LocalPlaylistRoute> { entry ->
                    com.edureminder.quicktube.feature.video.LocalPlaylistScreen(
                        entry.toRoute<LocalPlaylistRoute>().id,
                        nav::popBackStack,
                        onPlay = { _, items, index ->
                            val item = items.getOrNull(index)
                            if (item != null) openItem(item)
                        },
                        onDownloadAll = { _, links ->
                            links.firstOrNull()?.let(::downloadUrl)
                        },
                    )
                }
                composable<DownloadingRoute> {
                    DownloadingScreen(nav::popBackStack)
                }
                composable<PlayerRoute> {
                    PlayerScreen(onBack = nav::popBackStack, onPip = { FloatingPlayerActivity.start(context) })
                }
                composable<SettingsRoute> {
                    YouTubeSettingsScreen(
                        onPlayer = { nav.navigate(PlayerSettingsRoute) },
                        onTheme = { nav.navigate(ThemeSettingsRoute) },
                        onAbout = { nav.navigate(AboutRoute) },
                        onLikedVideos = { nav.navigate(LikedVideosRoute) },
                    )
                }
                composable<PlayerSettingsRoute> { PlayerSettingsScreen(nav::popBackStack) }
                composable<ThemeSettingsRoute> { ThemeSettingsScreen(nav::popBackStack) }
                composable<AboutRoute> { AboutScreen(nav::popBackStack) }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter)) {
            if (miniVisible) {
                MiniPlayer(onExpand = { nav.navigate(PlayerRoute) { launchSingleTop = true } })
            }
            if (onTopLevel) {
                FloatingNavBar(youtubeEditionTabs, selected.coerceAtLeast(0), onSelect = { index ->
                    val route = youtubeEditionTabs[index].route
                    nav.navigate(route) {
                        launchSingleTop = true
                        popUpTo<HomeRoute> { saveState = true }
                        restoreState = true
                    }
                })
            }
        }
    }

    DownloadSheetHost(
        onOpenInBrowser = ::openUrl,
        onOpenExisting = { nav.navigate(DownloadingRoute) { launchSingleTop = true } },
    )
}

@Composable
private fun YouTubeSettingsScreen(
    onPlayer: () -> Unit,
    onTheme: () -> Unit,
    onAbout: () -> Unit,
    onLikedVideos: () -> Unit,
) {
    val settingsRepo = koinInject<com.edureminder.quicktube.core.data.SettingsRepository>()
    val appSettings by settingsRepo.settings.collectAsStateWithLifecycle(com.edureminder.quicktube.core.model.AppSettings())
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
    ) {
        androidx.compose.material3.Text("DUO Tube", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        androidx.compose.material3.Text(
            "YouTube edition settings",
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                androidx.compose.material3.Text("YouTube Shorts", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                androidx.compose.material3.Text(
                    "Show Shorts in the home feed and search filters",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.material3.Switch(
                checked = appSettings.shortsEnabled,
                onCheckedChange = { enabled -> scope.launch { settingsRepo.update { it.copy(shortsEnabled = enabled) } } },
            )
        }
        androidx.compose.material3.Button(onClick = onLikedVideos, modifier = Modifier.fillMaxWidth()) {
            androidx.compose.material3.Text("Liked videos")
        }
        androidx.compose.material3.Button(onClick = onPlayer, modifier = Modifier.fillMaxWidth()) {
            androidx.compose.material3.Text("Playback and background audio")
        }
        androidx.compose.material3.Button(onClick = onTheme, modifier = Modifier.fillMaxWidth()) {
            androidx.compose.material3.Text("Appearance")
        }
        androidx.compose.material3.Button(onClick = onAbout, modifier = Modifier.fillMaxWidth()) {
            androidx.compose.material3.Text("About DUO Tube")
        }
    }
}
