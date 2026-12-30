package com.edureminder.quicktube.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edureminder.quicktube.core.data.FeedCategory
import com.edureminder.quicktube.core.data.ForYouFeed
import com.edureminder.quicktube.core.data.LibraryRepository
import com.edureminder.quicktube.core.data.MediaRepository
import com.edureminder.quicktube.core.data.PlaybackHistoryRepository
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.data.YouTubeAccountRepository
import com.edureminder.quicktube.core.data.YouTubeAccountState
import com.edureminder.quicktube.core.data.YouTubeFeedTopic
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUi(
    val items: List<MediaItem> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val nextPage: Any? = null,
    val accountTopics: List<YouTubeFeedTopic> = emptyList(),
    val selectedTopicToken: String? = null,
    val fromYouTubeAccount: Boolean = false,
    val sessionExpired: Boolean = false,
)

class HomeViewModel(
    private val media: MediaRepository,
    library: LibraryRepository,
    settings: SettingsRepository,
    private val forYou: ForYouFeed,
    private val history: PlaybackHistoryRepository,
    private val ytAccount: YouTubeAccountRepository? = null,
    private val searchHistory: com.edureminder.quicktube.core.data.SearchHistoryRepository? = null,
) : ViewModel() {
    /** Settings → Trending on home (off by default). */
    val showTrending = settings.settings.map { it.showTrending }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val youtubeAccount: StateFlow<YouTubeAccountState> =
        ytAccount?.state?.stateIn(viewModelScope, SharingStarted.Eagerly, YouTubeAccountState())
            ?: MutableStateFlow(YouTubeAccountState())

    val recentSearches: StateFlow<List<String>> =
        searchHistory?.recent?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
            ?: MutableStateFlow(emptyList())

    /**
     * Links the plain download sheet can't handle by itself: playlists and channels (their page lists the videos) and
     * Instagram posts (read in the browser, photos included). These open in the app instead.
     */
    fun opensInApp(url: String): Boolean {
        val u = com.edureminder.quicktube.core.common.Urls.normalize(url)
        val kind = media.linkKind(u)
        return kind == ItemKind.PLAYLIST || kind == ItemKind.CHANNEL ||
            com.edureminder.quicktube.core.common.Platform.INSTAGRAM == com.edureminder.quicktube.core.common.Urls.platformOf(u)
    }

    /**
     * A link worth offering from the clipboard: a supported platform, an extractable link, or a media file.
     * Dailymotion, Vimeo, Bilibili, SoundCloud…), one its extractors read, or a direct media file.
     */
    fun canDownload(url: String): Boolean {
        val u = com.edureminder.quicktube.core.common.Urls.normalize(url)
        return com.edureminder.quicktube.core.common.Urls.platformOf(u) != com.edureminder.quicktube.core.common.Platform.OTHER ||
            runCatching { media.canExtract(u) }.getOrDefault(false) || com.edureminder.quicktube.core.common.Urls.isMediaFile(u)
    }

    private val _feed = MutableStateFlow(FeedUi())
    val feed: StateFlow<FeedUi> = _feed

    /** The YouTube tab's chip: "For you" or a subject. */
    private val _category = MutableStateFlow(FeedCategory.FOR_YOU)
    val category: StateFlow<FeedCategory> = _category

    /** The newest watch-history entry when "For you" was made: watching something since makes it out of date. */
    private var madeFrom: Long? = null
    private var loadJob: Job? = null
    private val paginationGuard = com.edureminder.quicktube.core.common.FeedPaginationGuard()

    init {
        if (ytAccount != null) {
            viewModelScope.launch {
                youtubeAccount
                    .map { it.connected to it.feedEnabled }
                    .distinctUntilChanged()
                    .drop(1)
                    .collect {
                        if (_feed.value.items.isNotEmpty() || _feed.value.loading) {
                            _feed.update { it.copy(selectedTopicToken = null, accountTopics = emptyList()) }
                            loadFeed(false)
                        }
                    }
            }
        }
    }

    fun ensureFeed() {
        val s = _feed.value
        if (s.items.isEmpty() && !s.loading) {
            loadFeed(false)
            return
        }
        // Back on the tab after watching more: refresh on-device "For you" (quietly).
        if (!s.fromYouTubeAccount && _category.value == FeedCategory.FOR_YOU && !s.loading && !s.refreshing) {
            viewModelScope.launch {
                val newest = history.all().maxOfOrNull { it.openedAt }
                if (madeFrom != null && newest != null && newest != madeFrom) loadFeed(true)
            }
        }
    }

    fun toggleAccountFeed(enabled: Boolean) {
        val repo = ytAccount ?: return
        viewModelScope.launch {
            repo.setFeedEnabled(enabled)
        }
    }

    fun selectAccountTopic(topic: YouTubeFeedTopic) {
        val updatedChips = _feed.value.accountTopics.map { it.copy(selected = it.label == topic.label) }
        _category.value = FeedCategory.FOR_YOU
        _feed.update {
            it.copy(
                accountTopics = updatedChips,
                selectedTopicToken = topic.token,
                loading = true,
                refreshing = false,
                error = null,
            )
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val page = runCatching { ytAccount?.loadHomeFeed(topic.token) }.getOrNull()
            if (page != null && !page.requiresReauth && page.items.isNotEmpty()) {
                paginationGuard.reset()
                val accepted = paginationGuard.acceptPage(page.items, page.continuation) { it.url }
                _feed.update { cur ->
                    cur.copy(
                        items = accepted.newItems,
                        loading = false,
                        refreshing = false,
                        nextPage = accepted.nextPage,
                        fromYouTubeAccount = true,
                        sessionExpired = false,
                        accountTopics = if (page.topics.isNotEmpty()) page.topics else updatedChips,
                    )
                }
            } else {
                loadFeed(false)
            }
        }
    }

    fun selectCategory(c: FeedCategory) {
        if (c == _category.value && _feed.value.selectedTopicToken == null) return
        _category.value = c
        paginationGuard.reset()
        _feed.value = FeedUi()
        loadFeed(false)
    }

    fun loadFeed(refresh: Boolean) {
        val c = _category.value
        val acc = youtubeAccount.value
        val topicToken = if (c == FeedCategory.FOR_YOU) _feed.value.selectedTopicToken else null
        val prevTopics = _feed.value.accountTopics
        _feed.update { it.copy(loading = !refresh && it.items.isEmpty(), refreshing = refresh, error = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (acc.connected && acc.feedEnabled && ytAccount != null) {
                if (c == FeedCategory.FOR_YOU) {
                    val accountPage = runCatching { ytAccount.loadHomeFeed(topicToken) }.getOrNull()
                    if (accountPage != null && !accountPage.requiresReauth && accountPage.items.isNotEmpty()) {
                        val chips = when {
                            accountPage.topics.isNotEmpty() -> accountPage.topics
                            else -> prevTopics
                        }
                        paginationGuard.reset()
                        val accepted = paginationGuard.acceptPage(accountPage.items, accountPage.continuation) { it.url }
                        _feed.value = FeedUi(
                            items = accepted.newItems,
                            nextPage = accepted.nextPage,
                            accountTopics = chips,
                            selectedTopicToken = topicToken,
                            fromYouTubeAccount = true,
                            sessionExpired = false,
                        )
                        return@launch
                    } else if (accountPage?.requiresReauth == true) {
                        val fallback = runCatching { forYou.load(c) }.getOrNull()
                        if (fallback != null) {
                            paginationGuard.reset()
                            val accepted = paginationGuard.acceptPage(fallback.items, fallback.nextPage) { it.url }
                            _feed.value = FeedUi(
                                items = accepted.newItems,
                                nextPage = accepted.nextPage,
                                fromYouTubeAccount = false,
                                sessionExpired = true,
                            )
                            return@launch
                        }
                    }
                } else if (c == FeedCategory.SUBSCRIPTIONS) {
                    val subPage = runCatching { ytAccount.loadSubscriptionsFeed() }.getOrNull()
                    if (subPage != null && !subPage.requiresReauth && subPage.items.isNotEmpty()) {
                        paginationGuard.reset()
                        val accepted = paginationGuard.acceptPage(subPage.items, subPage.continuation) { it.url }
                        _feed.value = FeedUi(
                            items = accepted.newItems,
                            nextPage = accepted.nextPage,
                            fromYouTubeAccount = true,
                            sessionExpired = false,
                        )
                        return@launch
                    }
                }
            }

            val newest = runCatching { history.all().maxOfOrNull { it.openedAt } }.getOrNull()
            runCatching { forYou.load(c) }
                .onSuccess { p ->
                    if (c == FeedCategory.FOR_YOU) madeFrom = newest ?: 0L
                    paginationGuard.reset()
                    val accepted = paginationGuard.acceptPage(p.items, p.nextPage) { it.url }
                    _feed.value = FeedUi(
                        items = accepted.newItems,
                        nextPage = accepted.nextPage,
                        fromYouTubeAccount = false,
                        sessionExpired = acc.connected && acc.feedEnabled && c == FeedCategory.FOR_YOU && ytAccount?.hasSession() == false,
                    )
                }
                .onFailure { e ->
                    if (e is CancellationException) throw e
                    _feed.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = com.edureminder.quicktube.core.common.FeedErrors.friendly(e.message),
                        )
                    }
                }
        }
    }

    fun dismissFeedItem(url: String) {
        _feed.update { ui -> ui.copy(items = ui.items.filterNot { it.url == url }) }
    }

    fun loadMoreFeed() {
        val s = _feed.value
        if (s.loadingMore || s.nextPage == null || s.loading) return
        val c = _category.value
        _feed.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            if (s.fromYouTubeAccount && s.nextPage is String && ytAccount != null) {
                val res = runCatching {
                    if (c == FeedCategory.SUBSCRIPTIONS) ytAccount.loadSubscriptionsFeed(s.nextPage)
                    else ytAccount.loadHomeFeed(s.nextPage)
                }.getOrNull()
                if (c != _category.value) return@launch
                if (res != null) {
                    val accepted = paginationGuard.acceptPage(res.items, res.continuation) { it.url }
                    _feed.update {
                        it.copy(
                            items = it.items + accepted.newItems,
                            nextPage = accepted.nextPage,
                            loadingMore = false,
                        )
                    }
                } else {
                    _feed.update { it.copy(loadingMore = false, nextPage = null) }
                }
                return@launch
            }

            runCatching { forYou.load(c, s.nextPage) }
                .onSuccess { p ->
                    if (c != _category.value) return@onSuccess
                    val accepted = paginationGuard.acceptPage(p.items, p.nextPage) { it.url }
                    _feed.update { it.copy(items = it.items + accepted.newItems, nextPage = accepted.nextPage, loadingMore = false) }
                }
                .onFailure { _feed.update { it.copy(loadingMore = false, nextPage = null) } }
        }
    }
}
