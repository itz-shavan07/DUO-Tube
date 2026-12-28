package com.edureminder.quicktube.feature.settings

import android.os.Build
import com.edureminder.quicktube.core.common.SecurityValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class StableRelease(
    val tag: String,
    val url: String,
    val apkUrl: String,
    val notes: String,
    val sha256Url: String? = null,
)

/** Extracts the 64-character SHA-256 hex digest from a standard `sha256sum` text file. */
internal fun parseSha256Asset(text: String?): String? {
    val token = text?.trim()?.lineSequence()?.firstOrNull()?.trim()
        ?.split(Regex("\\s+"), limit = 2)?.firstOrNull()
        ?: return null
    return token.lowercase().takeIf(SecurityValidators::isValidSha256Hex)
}

/** Downloads and parses the release `.apk.sha256` checksum asset over HTTPS with redirect validation. */
internal suspend fun fetchExpectedSha256(url: String): String? = withContext(Dispatchers.IO) {
    if (!SecurityValidators.isTrustedUpdateUrl(url)) return@withContext null
    var currentUrl = url
    var redirects = 0
    while (true) {
        val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "DUO-Tube-Android")
        }
        try {
            val code = connection.responseCode
            if (code in 300..399) {
                if (++redirects > 5) return@withContext null
                val location = connection.getHeaderField("Location")
                if (!SecurityValidators.isAllowedUpdateRedirect(location)) return@withContext null
                currentUrl = location
                continue
            }
            if (code !in 200..299) return@withContext null
            val bytes = connection.inputStream.use { input ->
                val buf = ByteArray(4096)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (total < buf.size) {
                    val n = input.read(buf, 0, buf.size - total)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    total += n
                }
                out.toString(Charsets.UTF_8.name())
            }
            return@withContext parseSha256Asset(bytes)
        } finally {
            connection.disconnect()
        }
    }
    @Suppress("UNREACHABLE_CODE")
    null
}

/** Fetches the newest published stable release and a compatible APK asset (plus its SHA-256 asset if published). */
internal suspend fun fetchLatestStableRelease(): StableRelease? = withContext(Dispatchers.IO) {
    val connection = (URL("https://api.github.com/repos/itz-shavan07/DUO-Tube/releases?per_page=10").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8_000
        readTimeout = 8_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "DUO-Tube-Android")
        setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("GitHub returned HTTP $code")
        val json = connection.inputStream.bufferedReader().use { it.readText() }
        val releases = JSONArray(json)
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", true) || release.optBoolean("prerelease", true)) continue
            val tag = release.optString("tag_name").takeIf { it.isNotBlank() } ?: continue
            val url = release.optString("html_url").takeIf { it.startsWith("https://github.com/itz-shavan07/DUO-Tube/releases/") }
                ?: "https://github.com/itz-shavan07/DUO-Tube/releases"
            val assets = release.optJSONArray("assets") ?: continue
            val allAssets = (0 until assets.length()).mapNotNull { index ->
                val asset = assets.optJSONObject(index) ?: return@mapNotNull null
                val name = asset.optString("name")
                val download = asset.optString("browser_download_url")
                if (SecurityValidators.isTrustedUpdateUrl(download)) name to download else null
            }
            val apkAssets = allAssets.filter { it.first.endsWith(".apk", ignoreCase = true) }
            // The release workflow names the universal APK DUO-v<version>.apk (without "universal").
            // Prefer explicitly named universal assets, then any APK that is not ABI-specific.
            val universal = apkAssets.firstOrNull { it.first.contains("universal", ignoreCase = true) }
                ?: apkAssets.firstOrNull { asset -> Build.SUPPORTED_ABIS.none { abi -> asset.first.contains(abi, ignoreCase = true) } }
            val selected = universal ?: Build.SUPPORTED_ABIS.firstNotNullOfOrNull { abi ->
                apkAssets.firstOrNull { it.first.contains(abi, ignoreCase = true) }
            } ?: continue
            val shaAsset = allAssets.firstOrNull { it.first.equals("${selected.first}.sha256", ignoreCase = true) }?.second
            val notes = release.optString("body").take(4000)
            return@withContext StableRelease(tag, url, selected.second, notes, shaAsset)
        }
        null
    } finally {
        connection.disconnect()
    }
}

/** Compare numeric dotted versions (optionally prefixed with v); returns null for unparseable tags. */
internal fun compareVersions(installed: String, releaseTag: String): Int? {
    fun parts(value: String): List<Int>? {
        val match = Regex("^\\s*[vV]?([0-9]+(?:\\.[0-9]+)*)(?:[-+].*)?\\s*$").matchEntire(value) ?: return null
        return match.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }
    }
    val left = parts(installed) ?: return null
    val right = parts(releaseTag) ?: return null
    for (i in 0 until maxOf(left.size, right.size)) {
        val a = left.getOrElse(i) { 0 }
        val b = right.getOrElse(i) { 0 }
        if (a != b) return a.compareTo(b)
    }
    return 0
}
