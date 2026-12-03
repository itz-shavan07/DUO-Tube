package com.edureminder.quicktube.navigation

import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.common.Platform
import com.edureminder.quicktube.core.common.Urls
import com.edureminder.quicktube.core.data.MediaRepository
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.navigation.HomeRoute
import com.edureminder.quicktube.core.navigation.ChannelRoute
import com.edureminder.quicktube.core.navigation.PlaylistRoute
import com.edureminder.quicktube.core.navigation.VideoRoute

/**
 * Routes only YouTube URLs in this edition. Non-YouTube and blocked URLs return to the safe home screen;
 * they are never handed to a generic browser or third-party extractor.
 */
class UrlRouter(private val media: MediaRepository, private val sheet: DownloadSheetController) {
    fun routeForPasted(raw: String): Any {
        val url = Urls.normalize(raw)
        if (AdultContentFilter.isBlockedUrlOrText(url) || Urls.platformOf(url) != Platform.YOUTUBE) return HomeRoute
        return when (val route = routeFor(url)) {
            is VideoRoute -> route.also { sheet.open(url) }
            else -> route
        }
    }

    fun routeFor(raw: String): Any {
        val url = Urls.normalize(raw)
        if (AdultContentFilter.isBlockedUrlOrText(url) || Urls.platformOf(url) != Platform.YOUTUBE) return HomeRoute
        return when (media.linkKind(url)) {
            ItemKind.VIDEO -> VideoRoute(url)
            ItemKind.PLAYLIST -> PlaylistRoute(url)
            ItemKind.CHANNEL -> ChannelRoute(url)
            null -> HomeRoute
        }
    }
}
