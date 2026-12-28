package com.edureminder.quicktube.core.data

import com.edureminder.quicktube.core.common.QtLog
import com.edureminder.quicktube.core.extractor.YouTubeInnerTubeClient
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class YouTubeAccountState(
    val connected: Boolean = false,
    val name: String = "",
    val handle: String = "",
    val avatarUrl: String = "",
    val feedEnabled: Boolean = true,
)

data class YouTubeFeedTopic(
    val label: String,
    val token: String?,
    val selected: Boolean,
)

data class YouTubeAccountFeedPage(
    val items: List<MediaItem>,
    val topics: List<YouTubeFeedTopic> = emptyList(),
    val continuation: String? = null,
    val requiresReauth: Boolean = false,
)

/**
 * Platform bridge holding on-device browser session cookies.
 * Raw cookie strings are confined strictly inside [core:data] and [core:extractor] and never exposed to UI layers.
 */
interface YouTubeCookieStore {
    fun youtubeCookies(): String?
    fun preferredUserAgent(): String
    fun clearAuthCookies()
}

interface YouTubeAccountRepository {
    val state: Flow<YouTubeAccountState>
    fun hasSession(): Boolean
    suspend fun refreshProfile(): Boolean
    suspend fun loadHomeFeed(continuation: String? = null): YouTubeAccountFeedPage?
    suspend fun loadSubscriptionsFeed(continuation: String? = null): YouTubeAccountFeedPage?
    suspend fun syncSubscribedChannels(): Int
    suspend fun setFeedEnabled(enabled: Boolean)
    suspend fun disconnect()
}

internal class YouTubeAccountRepositoryImpl(
    private val cookieStore: YouTubeCookieStore,
    private val innerTube: YouTubeInnerTubeClient,
    private val settings: SettingsRepository,
    private val subscriptions: SubscriptionRepository,
) : YouTubeAccountRepository {

    override val state: Flow<YouTubeAccountState> = settings.settings
        .map { s ->
            YouTubeAccountState(
                connected = s.youtubeAccountConnected,
                name = s.youtubeAccountName,
                handle = s.youtubeAccountHandle,
                avatarUrl = s.youtubeAccountAvatar,
                feedEnabled = s.youtubeAccountFeedEnabled,
            )
        }
        .distinctUntilChanged()

    override fun hasSession(): Boolean =
        YouTubeInnerTubeClient.hasAuthCookies(cookieStore.youtubeCookies())

    override suspend fun refreshProfile(): Boolean {
        val cookies = cookieStore.youtubeCookies()
        if (!YouTubeInnerTubeClient.hasAuthCookies(cookies)) {
            clearCachedProfile()
            return false
        }
        val profile = innerTube.fetchAccountProfile(cookies!!, cookieStore.preferredUserAgent())
        if (profile != null) {
            settings.update {
                it.copy(
                    youtubeAccountConnected = true,
                    youtubeAccountName = profile.name,
                    youtubeAccountHandle = profile.handle,
                    youtubeAccountAvatar = profile.avatarUrl.orEmpty(),
                )
            }
            QtLog.i("YouTubeAccount", "profile refreshed")
            return true
        }
        settings.update {
            it.copy(
                youtubeAccountConnected = true,
                youtubeAccountName = it.youtubeAccountName.ifBlank { "YouTube Account" },
            )
        }
        return true
    }

    override suspend fun loadHomeFeed(continuation: String?): YouTubeAccountFeedPage? {
        val cookies = cookieStore.youtubeCookies()
        if (!YouTubeInnerTubeClient.hasAuthCookies(cookies)) return null
        val page = innerTube.browseHome(cookies!!, continuation, cookieStore.preferredUserAgent())
        if (page.requiresReauth) {
            QtLog.w("YouTubeAccount", "home feed requires re-authentication")
        }
        return YouTubeAccountFeedPage(
            items = page.items,
            topics = page.chips.map { YouTubeFeedTopic(it.label, it.continuationToken, it.selected) },
            continuation = page.continuationToken,
            requiresReauth = page.requiresReauth,
        )
    }

    override suspend fun loadSubscriptionsFeed(continuation: String?): YouTubeAccountFeedPage? {
        val cookies = cookieStore.youtubeCookies()
        if (!YouTubeInnerTubeClient.hasAuthCookies(cookies)) return null
        val page = innerTube.browseSubscriptions(cookies!!, continuation, cookieStore.preferredUserAgent())
        return YouTubeAccountFeedPage(
            items = page.items,
            topics = page.chips.map { YouTubeFeedTopic(it.label, it.continuationToken, it.selected) },
            continuation = page.continuationToken,
            requiresReauth = page.requiresReauth,
        )
    }

    override suspend fun syncSubscribedChannels(): Int {
        val cookies = cookieStore.youtubeCookies()
        if (!YouTubeInnerTubeClient.hasAuthCookies(cookies)) return 0
        val channels = innerTube.fetchSubscribedChannels(cookies!!, cookieStore.preferredUserAgent())
        channels.forEach { ch ->
            subscriptions.subscribe(
                MediaItem(
                    url = ch.url,
                    title = ch.name,
                    thumbnail = ch.avatar,
                    kind = ItemKind.CHANNEL,
                ),
            )
        }
        QtLog.i("YouTubeAccount", "synced ${channels.size} channels")
        return channels.size
    }

    override suspend fun setFeedEnabled(enabled: Boolean) {
        settings.update { it.copy(youtubeAccountFeedEnabled = enabled) }
    }

    override suspend fun disconnect() {
        cookieStore.clearAuthCookies()
        clearCachedProfile()
        QtLog.i("YouTubeAccount", "account disconnected")
    }

    private suspend fun clearCachedProfile() {
        settings.update {
            it.copy(
                youtubeAccountConnected = false,
                youtubeAccountName = "",
                youtubeAccountHandle = "",
                youtubeAccountAvatar = "",
            )
        }
    }
}
