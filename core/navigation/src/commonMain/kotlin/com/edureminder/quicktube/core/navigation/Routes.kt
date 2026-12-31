package com.edureminder.quicktube.core.navigation

import kotlinx.serialization.Serializable

// Bottom-bar destinations
@Serializable data object HomeRoute
@Serializable data object LibraryRoute
@Serializable data object SettingsRoute

// Discover / download
@Serializable data class SearchRoute(val initial: String = "")
@Serializable data class SearchResultsRoute(val query: String)
/** [title] and [thumbnail]: what the tapped card showed, so the page can show them while it loads. */
@Serializable data class VideoRoute(val url: String, val title: String? = null, val thumbnail: String? = null)
@Serializable data class ChannelRoute(val url: String)
@Serializable data class PlaylistRoute(val url: String)
/** YouTube videos and songs watched in the app, with where each was left. */
@Serializable data object WatchHistoryRoute
@Serializable data object SubscriptionsRoute
@Serializable data class BulkRoute(val text: String = "", val name: String = "")
@Serializable data class LocalPlaylistsRoute(val music: Boolean)
@Serializable data class LocalPlaylistRoute(val id: Long)
@Serializable data class BulkJobRoute(val id: Long)
@Serializable data class HowToRoute(val platform: String)

// Browser
/** [autoDownload]: open the download sheet by itself once the page's video is found (pasted/shared links). */
@Serializable data class BrowserRoute(val url: String, val autoDownload: Boolean = false)
@Serializable data object SitesRoute
@Serializable data object BrowserHistoryRoute
@Serializable data object BookmarksRoute

// Library / player
@Serializable data object DownloadingRoute
@Serializable data object PlayerRoute
@Serializable data object SavedVideosRoute

// Settings
@Serializable data object DownloadSettingsRoute
@Serializable data object PlayerSettingsRoute
@Serializable data object NotificationSettingsRoute
@Serializable data object ThemeSettingsRoute
@Serializable data object PrivacySettingsRoute
@Serializable data object BackupRoute
@Serializable data object YouTubeAccountRoute
@Serializable data object SpotifyAccountRoute
@Serializable data class MatrixChatRoute(val roomId: String? = null)
@Serializable data object LanguageRoute
@Serializable data object AboutRoute
@Serializable data object UpdateRoute
@Serializable data object HelpCenterRoute

// Tools
@Serializable data object RecycleBinRoute
@Serializable data object DeletedHistoryRoute
@Serializable data object StatusSaverRoute
@Serializable data object VaultRoute
@Serializable data object LargeFilesRoute
@Serializable data object AppManagerRoute
@Serializable data object StorageCleanRoute
@Serializable data object MediaTrimmerRoute
