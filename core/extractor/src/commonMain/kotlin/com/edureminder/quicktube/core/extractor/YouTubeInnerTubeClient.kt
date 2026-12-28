package com.edureminder.quicktube.core.extractor

import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.common.QtLog
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest

data class YouTubeAccountProfile(
    val name: String,
    val handle: String,
    val avatarUrl: String?,
)

data class YouTubeTopicChip(
    val label: String,
    val continuationToken: String?,
    val selected: Boolean,
)

data class InnerTubeBrowsePage(
    val items: List<MediaItem>,
    val chips: List<YouTubeTopicChip> = emptyList(),
    val continuationToken: String? = null,
    val requiresReauth: Boolean = false,
)

data class InnerTubeChannel(
    val url: String,
    val name: String,
    val avatar: String?,
)

data class InnerTubeConfig(
    val apiKey: String,
    val clientVersion: String,
    val visitorData: String? = null,
)

/**
 * Authenticated YouTube Web InnerTube client powered by on-device WebView cookies (`SAPISIDHASH`).
 * Fetches the user's real YouTube Home feed (`FEwhat_to_watch`), Subscriptions feed (`FEsubscriptions`),
 * subscribed channels (`FEchannels`), and active channel profile (`account/account_menu`).
 *
 * Cookies and tokens stay in memory strictly for HTTPS requests to `https://www.youtube.com` and are never logged.
 */
class YouTubeInnerTubeClient(
    private val http: OkHttpClient,
    private val language: String = "en",
    private val country: String = "US",
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    @Volatile private var cachedConfig: Pair<Long, InnerTubeConfig>? = null

    suspend fun fetchAccountProfile(
        cookieHeader: String,
        userAgent: String = DEFAULT_WEB_UA,
    ): YouTubeAccountProfile? = withContext(Dispatchers.IO) {
        if (!hasAuthCookies(cookieHeader)) return@withContext null
        val cfg = getOrFetchConfig(cookieHeader, userAgent) ?: return@withContext null
        val payload = buildContextBody(cfg)
        val raw = postInnerTube("account/account_menu", cfg, payload, cookieHeader, userAgent) ?: return@withContext null
        if (raw.first == 401 || raw.first == 403) return@withContext null
        parseAccountMenuJson(raw.second)
    }

    suspend fun browseHome(
        cookieHeader: String,
        continuation: String? = null,
        userAgent: String = DEFAULT_WEB_UA,
    ): InnerTubeBrowsePage = browse("FEwhat_to_watch", continuation, cookieHeader, userAgent)

    suspend fun browseSubscriptions(
        cookieHeader: String,
        continuation: String? = null,
        userAgent: String = DEFAULT_WEB_UA,
    ): InnerTubeBrowsePage = browse("FEsubscriptions", continuation, cookieHeader, userAgent)

    suspend fun fetchSubscribedChannels(
        cookieHeader: String,
        userAgent: String = DEFAULT_WEB_UA,
    ): List<InnerTubeChannel> = withContext(Dispatchers.IO) {
        if (!hasAuthCookies(cookieHeader)) return@withContext emptyList()
        val cfg = getOrFetchConfig(cookieHeader, userAgent) ?: return@withContext emptyList()
        val payload = buildContextBody(cfg, browseId = "FEchannels")
        val raw = postInnerTube("browse", cfg, payload, cookieHeader, userAgent) ?: return@withContext emptyList()
        if (raw.first in listOf(401, 403)) return@withContext emptyList()
        parseSubscribedChannelsJson(raw.second)
    }

    private suspend fun browse(
        browseId: String,
        continuation: String?,
        cookieHeader: String,
        userAgent: String,
    ): InnerTubeBrowsePage = withContext(Dispatchers.IO) {
        if (!hasAuthCookies(cookieHeader)) return@withContext InnerTubeBrowsePage(emptyList(), requiresReauth = true)
        val cfg = getOrFetchConfig(cookieHeader, userAgent) ?: return@withContext InnerTubeBrowsePage(emptyList())
        val payload = buildContextBody(cfg, browseId = if (continuation == null) browseId else null, continuation = continuation)
        val raw = postInnerTube("browse", cfg, payload, cookieHeader, userAgent)
            ?: return@withContext InnerTubeBrowsePage(emptyList())
        if (raw.first == 401 || raw.first == 403) {
            return@withContext InnerTubeBrowsePage(emptyList(), requiresReauth = true)
        }
        val parsed = parseBrowseJson(raw.second)
        val filtered = AdultContentFilter.filterMediaItems(parsed.items).distinctBy { it.url }
        parsed.copy(items = filtered)
    }

    private fun getOrFetchConfig(cookieHeader: String, userAgent: String): InnerTubeConfig? {
        val now = System.currentTimeMillis()
        cachedConfig?.let { (ts, cfg) -> if (now - ts < CONFIG_TTL_MS) return cfg }
        val req = Request.Builder()
            .url("$YOUTUBE_ORIGIN/?hl=$language&persist_hl=1")
            .header("User-Agent", userAgent)
            .header("Cookie", cookieHeader)
            .header("Accept-Language", "$language-$country,$language;q=0.9")
            .get()
            .build()
        val html = runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body.string()
            }
        }.getOrNull() ?: return cachedConfig?.second
        val cfg = parseWebConfig(html) ?: return cachedConfig?.second
        cachedConfig = now to cfg
        return cfg
    }

    private fun postInnerTube(
        endpoint: String,
        cfg: InnerTubeConfig,
        bodyJson: String,
        cookieHeader: String,
        userAgent: String,
    ): Pair<Int, String>? {
        val sapisid = extractCookieValue(cookieHeader, "SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")
            ?: return null
        val auth = computeSapisidHash(sapisid, YOUTUBE_ORIGIN)
        val url = "$YOUTUBE_ORIGIN/youtubei/v1/$endpoint?key=${cfg.apiKey}&prettyPrint=false"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Authorization", auth)
            .header("Origin", YOUTUBE_ORIGIN)
            .header("X-Origin", YOUTUBE_ORIGIN)
            .header("Referer", "$YOUTUBE_ORIGIN/")
            .header("X-Goog-AuthUser", "0")
            .header("X-Youtube-Client-Name", "1")
            .header("X-Youtube-Client-Version", cfg.clientVersion)
            .header("User-Agent", userAgent)
            .header("Cookie", cookieHeader)
            .header("Accept-Language", "$language-$country,$language;q=0.9")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
        cfg.visitorData?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("X-Goog-Visitor-Id", it) }

        return runCatching {
            http.newCall(reqBuilder.build()).execute().use { resp ->
                resp.code to resp.body.string()
            }
        }.onFailure {
            QtLog.w("InnerTube", "browse failed: ${it::class.simpleName}")
        }.getOrNull()
    }

    private fun buildContextBody(
        cfg: InnerTubeConfig,
        browseId: String? = null,
        continuation: String? = null,
    ): String = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", "WEB")
                put("clientVersion", cfg.clientVersion)
                put("hl", language.ifBlank { "en" })
                put("gl", country.ifBlank { "US" })
                cfg.visitorData?.takeIf { it.isNotBlank() }?.let { put("visitorData", it) }
            }
        }
        if (continuation != null) put("continuation", continuation)
        else if (browseId != null) put("browseId", browseId)
    }.toString()

    // ---------- Pure Parsers (unit-testable without network) ----------

    fun parseAccountMenuJson(rawJson: String): YouTubeAccountProfile? {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return null
        val header = findFirstObject(root, "activeAccountHeaderRenderer") ?: return null
        val name = textOf(header["accountName"])?.trim().orEmpty()
        if (name.isBlank()) return null
        val handle = textOf(header["channelHandle"])?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: textOf(header["email"])?.trim().orEmpty()
        val avatar = bestThumb(header["accountPhoto"])
        return YouTubeAccountProfile(name = name, handle = handle, avatarUrl = avatar)
    }

    fun parseBrowseJson(rawJson: String): InnerTubeBrowsePage {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull()
            ?: return InnerTubeBrowsePage(emptyList())

        val loggedOut = findFirstObject(root, "responseContext")
            ?.get("mainAppWebResponseContext")
            ?.objOrNull()
            ?.get("loggedOut")
            ?.primitiveOrNull()
            ?.booleanOrNull == true

        val chips = mutableListOf<YouTubeTopicChip>()
        val chipBar = findFirstObject(root, "feedFilterChipBarRenderer")
        chipBar?.get("contents")?.arrayOrNull()?.forEach { el ->
            val chip = el.objOrNull()?.get("chipCloudChipRenderer")?.objOrNull() ?: return@forEach
            val label = textOf(chip["text"])?.trim().orEmpty()
            if (label.isBlank() || label.equals("Shorts", ignoreCase = true)) return@forEach
            val token = chip["navigationEndpoint"]?.objOrNull()
                ?.get("continuationCommand")?.objOrNull()
                ?.get("token")?.primitiveOrNull()?.contentOrNull
            val selected = chip["isSelected"]?.primitiveOrNull()?.booleanOrNull == true
            chips += YouTubeTopicChip(label = label, continuationToken = token, selected = selected)
        }

        val items = mutableListOf<MediaItem>()
        collectVideos(root, items)
        val continuation = findContinuationToken(root)
        return InnerTubeBrowsePage(
            items = items,
            chips = chips,
            continuationToken = continuation,
            requiresReauth = loggedOut && items.isEmpty(),
        )
    }

    fun parseSubscribedChannelsJson(rawJson: String): List<InnerTubeChannel> {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<InnerTubeChannel>()
        collectChannels(root, out)
        return out.distinctBy { it.url }
    }

    private fun collectVideos(el: JsonElement, out: MutableList<MediaItem>) {
        when (el) {
            is JsonObject -> {
                el["lockupViewModel"]?.objOrNull()?.let { lockup ->
                    parseLockupVideo(lockup)?.let(out::add)
                    return
                }
                for (key in listOf("videoRenderer", "gridVideoRenderer", "compactVideoRenderer", "playlistVideoRenderer")) {
                    el[key]?.objOrNull()?.let { renderer ->
                        parseClassicVideo(renderer)?.let(out::add)
                        return
                    }
                }
                el.values.forEach { child -> collectVideos(child, out) }
            }
            is JsonArray -> el.forEach { child -> collectVideos(child, out) }
            else -> Unit
        }
    }

    private fun parseClassicVideo(v: JsonObject): MediaItem? {
        val videoId = v["videoId"]?.primitiveOrNull()?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val nav = v["navigationEndpoint"]?.objOrNull()
        if (nav?.containsKey("reelWatchEndpoint") == true) return null
        val webUrl = nav?.get("commandMetadata")?.objOrNull()
            ?.get("webCommandMetadata")?.objOrNull()
            ?.get("url")?.primitiveOrNull()?.contentOrNull
        if (webUrl?.contains("/shorts/") == true) return null

        val title = textOf(v["title"])?.trim().orEmpty()
        if (title.isBlank()) return null

        val owner = v["ownerText"] ?: v["shortBylineText"] ?: v["longBylineText"]
        val uploader = textOf(owner)?.trim().orEmpty()
        val uploaderUrl = channelUrlFromRuns(owner)
        val avatar = bestThumb(v["channelThumbnailSupportedRenderers"]?.objOrNull()?.get("channelThumbnailWithBadgeRenderer")?.objOrNull()?.get("thumbnail"))
            ?: bestThumb(v["channelThumbnail"])
            ?: findAvatarInObject(v["avatar"])

        val lengthText = textOf(v["lengthText"]) ?: findOverlayText(v, "TIME")
        val durationSec = parseDurationSec(lengthText)
        val isLive = hasBadgeStyle(v, "LIVE") || textOf(v["badges"])?.contains("LIVE", ignoreCase = true) == true
        val viewCount = parseCompactViews(textOf(v["viewCountText"]) ?: textOf(v["shortViewCountText"]))
        val uploadDate = textOf(v["publishedTimeText"])?.trim()?.takeIf { it.isNotBlank() }
        val thumb = bestThumb(v["thumbnail"]) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return MediaItem(
            url = "$YOUTUBE_ORIGIN/watch?v=$videoId",
            title = title,
            thumbnail = thumb,
            uploader = uploader,
            uploaderUrl = uploaderUrl,
            uploaderAvatar = avatar,
            durationSec = if (isLive) -1L else durationSec,
            viewCount = viewCount,
            uploadDate = uploadDate,
            isLive = isLive,
            isShort = false,
            kind = ItemKind.VIDEO,
        )
    }

    private fun parseLockupVideo(lockup: JsonObject): MediaItem? {
        val contentType = lockup["contentType"]?.primitiveOrNull()?.contentOrNull.orEmpty()
        if (contentType.isNotEmpty() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") return null

        val watchEndpoint = lockup["rendererContext"]?.objOrNull()
            ?.get("commandContext")?.objOrNull()
            ?.get("onTap")?.objOrNull()
            ?.get("innertubeCommand")?.objOrNull()
        if (watchEndpoint?.containsKey("reelWatchEndpoint") == true) return null
        val webUrl = watchEndpoint?.get("commandMetadata")?.objOrNull()
            ?.get("webCommandMetadata")?.objOrNull()
            ?.get("url")?.primitiveOrNull()?.contentOrNull
        if (webUrl?.contains("/shorts/") == true) return null

        val videoId = watchEndpoint?.get("watchEndpoint")?.objOrNull()?.get("videoId")?.primitiveOrNull()?.contentOrNull
            ?: lockup["contentId"]?.primitiveOrNull()?.contentOrNull
            ?: return null
        if (videoId.isBlank()) return null

        val meta = lockup["metadata"]?.objOrNull()?.get("lockupMetadataViewModel")?.objOrNull() ?: return null
        val title = meta["title"]?.objOrNull()?.get("content")?.primitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (title.isBlank()) return null

        val thumbModel = lockup["contentImage"]?.objOrNull()?.get("thumbnailViewModel")?.objOrNull()
        val thumb = bestThumbFromSources(thumbModel?.get("image")) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        var durationText: String? = null
        var isLive = false
        thumbModel?.get("overlays")?.arrayOrNull()?.forEach { o ->
            val badgeVm = o.objOrNull()?.get("thumbnailOverlayBadgeViewModel")?.objOrNull() ?: return@forEach
            badgeVm["thumbnailBadges"]?.arrayOrNull()?.forEach { b ->
                val vm = b.objOrNull()?.get("thumbnailBadgeViewModel")?.objOrNull() ?: return@forEach
                val style = vm["badgeStyle"]?.primitiveOrNull()?.contentOrNull.orEmpty()
                val text = vm["text"]?.primitiveOrNull()?.contentOrNull
                if (style.contains("LIVE", ignoreCase = true) || text.equals("LIVE", ignoreCase = true)) {
                    isLive = true
                } else if (durationText == null && !text.isNullOrBlank()) {
                    durationText = text
                }
            }
        }

        val avatarDecor = meta["image"]?.objOrNull()?.get("decoratedAvatarViewModel")?.objOrNull()
        val avatar = bestThumbFromSources(avatarDecor?.get("avatar")?.objOrNull()?.get("avatarViewModel")?.objOrNull()?.get("image"))
        val channelBrowseId = avatarDecor?.get("rendererContext")?.objOrNull()
            ?.get("commandContext")?.objOrNull()
            ?.get("onTap")?.objOrNull()
            ?.get("innertubeCommand")?.objOrNull()
            ?.get("browseEndpoint")?.objOrNull()
            ?.get("browseId")?.primitiveOrNull()?.contentOrNull
        val uploaderUrl = channelBrowseId?.takeIf { it.isNotBlank() }?.let { "$YOUTUBE_ORIGIN/channel/$it" }

        val rowTexts = mutableListOf<String>()
        meta["metadata"]?.objOrNull()
            ?.get("contentMetadataViewModel")?.objOrNull()
            ?.get("metadataRows")?.arrayOrNull()
            ?.forEach { row ->
                row.objOrNull()?.get("metadataParts")?.arrayOrNull()?.forEach { part ->
                    part.objOrNull()?.get("text")?.objOrNull()?.get("content")?.primitiveOrNull()?.contentOrNull
                        ?.trim()?.takeIf { it.isNotBlank() }?.let(rowTexts::add)
                }
            }

        val uploader = rowTexts.firstOrNull().orEmpty()
        var viewCount = -1L
        var uploadDate: String? = null
        rowTexts.drop(1).forEach { part ->
            when {
                viewCount < 0 && part.contains("view", ignoreCase = true) -> viewCount = parseCompactViews(part)
                part.contains("watching", ignoreCase = true) -> isLive = true
                uploadDate == null -> uploadDate = part
            }
        }

        return MediaItem(
            url = "$YOUTUBE_ORIGIN/watch?v=$videoId",
            title = title,
            thumbnail = thumb,
            uploader = uploader,
            uploaderUrl = uploaderUrl,
            uploaderAvatar = avatar,
            durationSec = if (isLive) -1L else parseDurationSec(durationText),
            viewCount = viewCount,
            uploadDate = uploadDate,
            isLive = isLive,
            isShort = false,
            kind = ItemKind.VIDEO,
        )
    }

    private fun collectChannels(el: JsonElement, out: MutableList<InnerTubeChannel>) {
        when (el) {
            is JsonObject -> {
                for (key in listOf("channelRenderer", "gridChannelRenderer")) {
                    el[key]?.objOrNull()?.let { c ->
                        val id = c["channelId"]?.primitiveOrNull()?.contentOrNull ?: return@let
                        val name = textOf(c["title"])?.trim().orEmpty()
                        if (name.isNotBlank()) {
                            out += InnerTubeChannel(
                                url = "$YOUTUBE_ORIGIN/channel/$id",
                                name = name,
                                avatar = bestThumb(c["thumbnail"]),
                            )
                        }
                        return
                    }
                }
                el["lockupViewModel"]?.objOrNull()?.let { lockup ->
                    if (lockup["contentType"]?.primitiveOrNull()?.contentOrNull == "LOCKUP_CONTENT_TYPE_CHANNEL") {
                        val id = lockup["contentId"]?.primitiveOrNull()?.contentOrNull
                        val meta = lockup["metadata"]?.objOrNull()?.get("lockupMetadataViewModel")?.objOrNull()
                        val name = meta?.get("title")?.objOrNull()?.get("content")?.primitiveOrNull()?.contentOrNull?.trim().orEmpty()
                        val avatar = bestThumbFromSources(
                            lockup["contentImage"]?.objOrNull()?.get("decoratedAvatarViewModel")?.objOrNull()
                                ?.get("avatar")?.objOrNull()?.get("avatarViewModel")?.objOrNull()?.get("image"),
                        )
                        if (!id.isNullOrBlank() && name.isNotBlank()) {
                            out += InnerTubeChannel("$YOUTUBE_ORIGIN/channel/$id", name, avatar)
                        }
                        return
                    }
                }
                el.values.forEach { child -> collectChannels(child, out) }
            }
            is JsonArray -> el.forEach { child -> collectChannels(child, out) }
            else -> Unit
        }
    }

    private fun findContinuationToken(el: JsonElement): String? {
        when (el) {
            is JsonObject -> {
                el["continuationItemRenderer"]?.objOrNull()
                    ?.get("continuationEndpoint")?.objOrNull()
                    ?.get("continuationCommand")?.objOrNull()
                    ?.get("token")?.primitiveOrNull()?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
                el["nextContinuationData"]?.objOrNull()
                    ?.get("continuation")?.primitiveOrNull()?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
                for (child in el.values) {
                    findContinuationToken(child)?.let { return it }
                }
            }
            is JsonArray -> {
                for (child in el) {
                    findContinuationToken(child)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun findFirstObject(el: JsonElement, key: String): JsonObject? {
        when (el) {
            is JsonObject -> {
                el[key]?.objOrNull()?.let { return it }
                for (child in el.values) {
                    findFirstObject(child, key)?.let { return it }
                }
            }
            is JsonArray -> {
                for (child in el) {
                    findFirstObject(child, key)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun findOverlayText(v: JsonObject, stylePrefix: String): String? {
        v["thumbnailOverlays"]?.arrayOrNull()?.forEach { o ->
            val time = o.objOrNull()?.get("thumbnailOverlayTimeStatusRenderer")?.objOrNull() ?: return@forEach
            val style = time["style"]?.primitiveOrNull()?.contentOrNull.orEmpty()
            if (stylePrefix == "TIME" || style.contains(stylePrefix, ignoreCase = true)) {
                textOf(time["text"])?.let { return it }
            }
        }
        return null
    }

    private fun hasBadgeStyle(v: JsonObject, token: String): Boolean {
        v["badges"]?.arrayOrNull()?.forEach { b ->
            val style = b.objOrNull()?.get("metadataBadgeRenderer")?.objOrNull()?.get("style")?.primitiveOrNull()?.contentOrNull.orEmpty()
            if (style.contains(token, ignoreCase = true)) return true
        }
        v["thumbnailOverlays"]?.arrayOrNull()?.forEach { o ->
            val style = o.objOrNull()?.get("thumbnailOverlayTimeStatusRenderer")?.objOrNull()?.get("style")?.primitiveOrNull()?.contentOrNull.orEmpty()
            if (style.contains(token, ignoreCase = true)) return true
        }
        return false
    }

    private fun channelUrlFromRuns(el: JsonElement?): String? {
        val runs = el?.objOrNull()?.get("runs")?.arrayOrNull() ?: return null
        runs.forEach { run ->
            val browse = run.objOrNull()?.get("navigationEndpoint")?.objOrNull()?.get("browseEndpoint")?.objOrNull()
            val browseId = browse?.get("browseId")?.primitiveOrNull()?.contentOrNull
            if (!browseId.isNullOrBlank() && browseId.startsWith("UC")) return "$YOUTUBE_ORIGIN/channel/$browseId"
            val canonical = browse?.get("canonicalBaseUrl")?.primitiveOrNull()?.contentOrNull
            if (!canonical.isNullOrBlank()) return "$YOUTUBE_ORIGIN$canonical"
        }
        return null
    }

    private fun bestThumb(el: JsonElement?): String? {
        val arr = el?.objOrNull()?.get("thumbnails")?.arrayOrNull() ?: return null
        return arr.lastOrNull()?.objOrNull()?.get("url")?.primitiveOrNull()?.contentOrNull?.let(::normalizeUrl)
    }

    private fun bestThumbFromSources(el: JsonElement?): String? {
        val arr = el?.objOrNull()?.get("sources")?.arrayOrNull() ?: return null
        return arr.lastOrNull()?.objOrNull()?.get("url")?.primitiveOrNull()?.contentOrNull?.let(::normalizeUrl)
    }

    private fun findAvatarInObject(el: JsonElement?): String? {
        if (el == null) return null
        return bestThumbFromSources(findFirstObject(el, "avatarViewModel")?.get("image"))
    }

    private fun textOf(el: JsonElement?): String? {
        val obj = el?.objOrNull() ?: return null
        obj["simpleText"]?.primitiveOrNull()?.contentOrNull?.let { return it }
        val runs = obj["runs"]?.arrayOrNull() ?: return null
        return runs.mapNotNull { it.objOrNull()?.get("text")?.primitiveOrNull()?.contentOrNull }.joinToString("").takeIf { it.isNotEmpty() }
    }

    private fun JsonElement.objOrNull(): JsonObject? = this as? JsonObject
    private fun JsonElement.arrayOrNull(): JsonArray? = this as? JsonArray
    private fun JsonElement.primitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive

    companion object {
        const val YOUTUBE_ORIGIN = "https://www.youtube.com"
        const val DEFAULT_WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val DEFAULT_CLIENT_VERSION = "2.20261201.00.00"
        private const val CONFIG_TTL_MS = 20L * 60L * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val API_KEY_REGEX = Regex(""""INNERTUBE_API_KEY"\s*:\s*"([^"]+)"""")
        private val CLIENT_VERSION_REGEX = Regex(""""INNERTUBE_CLIENT_VERSION"\s*:\s*"([^"]+)"""")
        private val VISITOR_DATA_REGEX = Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""")

        fun extractCookieValue(cookieHeader: String, vararg names: String): String? {
            if (cookieHeader.isBlank()) return null
            val parsed = HashMap<String, String>()
            cookieHeader.split(';').forEach { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) return@forEach
                val k = part.substring(0, idx).trim()
                val v = part.substring(idx + 1).trim().removeSurrounding("\"")
                if (k.isNotEmpty() && v.isNotEmpty()) parsed[k] = v
            }
            return names.firstNotNullOfOrNull { parsed[it] }
        }

        fun hasAuthCookies(cookieHeader: String?): Boolean =
            cookieHeader != null && extractCookieValue(cookieHeader, "SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID") != null

        fun computeSapisidHash(
            sapisid: String,
            origin: String = YOUTUBE_ORIGIN,
            epochSeconds: Long = System.currentTimeMillis() / 1000L,
        ): String {
            val input = "$epochSeconds $sapisid $origin"
            val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
            val hex = buildString(digest.size * 2) {
                digest.forEach { b ->
                    val v = b.toInt() and 0xFF
                    if (v < 0x10) append('0')
                    append(v.toString(16))
                }
            }
            return "SAPISIDHASH ${epochSeconds}_$hex"
        }

        fun parseWebConfig(html: String): InnerTubeConfig? {
            val apiKey = API_KEY_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
            val clientVersion = CLIENT_VERSION_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                ?: DEFAULT_CLIENT_VERSION
            val visitorData = VISITOR_DATA_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            return InnerTubeConfig(apiKey = apiKey, clientVersion = clientVersion, visitorData = visitorData)
        }

        fun parseDurationSec(raw: String?): Long {
            val clean = raw?.trim()?.takeIf { it.isNotEmpty() && ':' in it } ?: return -1L
            val parts = clean.split(':').mapNotNull { it.trim().toLongOrNull() }
            return when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> -1L
            }
        }

        fun parseCompactViews(raw: String?): Long {
            val text = raw?.trim()?.lowercase()?.replace(",", "") ?: return -1L
            val match = Regex("""(\d+(?:\.\d+)?)\s*([kmb])?""").find(text) ?: return -1L
            val num = match.groupValues[1].toDoubleOrNull() ?: return -1L
            val mult = when (match.groupValues[2]) {
                "k" -> 1_000.0
                "m" -> 1_000_000.0
                "b" -> 1_000_000_000.0
                else -> 1.0
            }
            return (num * mult).toLong()
        }

        fun normalizeUrl(raw: String): String = when {
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("http://") -> "https://" + raw.removePrefix("http://")
            else -> raw
        }
    }
}
