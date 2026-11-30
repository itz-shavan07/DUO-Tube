package com.edureminder.quicktube.feature.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

internal data class StableRelease(val tag: String, val url: String, val apkUrl: String, val notes: String)

/** Fetches the newest published stable release only. Drafts and prereleases are never offered. */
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
        if (code !in 200..299) throw java.io.IOException("GitHub returned HTTP $code")
        val json = connection.inputStream.bufferedReader().use { it.readText() }
        val releases = JSONArray(json)
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", true) || release.optBoolean("prerelease", true)) continue
            val tag = release.optString("tag_name").takeIf { it.isNotBlank() } ?: continue
            val url = release.optString("html_url").takeIf { it.startsWith("https://github.com/") }
                ?: "https://github.com/itz-shavan07/DUO-Tube/releases"
            val assets = release.optJSONArray("assets") ?: continue
            var apkUrl: String? = null
            for (a in 0 until assets.length()) {
                val asset = assets.optJSONObject(a) ?: continue
                val name = asset.optString("name")
                val download = asset.optString("browser_download_url")
                if (name.endsWith(".apk") && !name.contains("arm64-v8a") && !name.contains("armeabi-v7a") &&
                    download.startsWith("https://github.com/itz-shavan07/DUO-Tube/releases/download/")) {
                    apkUrl = download
                    break
                }
            }
            if (apkUrl == null) continue
            return@withContext StableRelease(tag, url, apkUrl, release.optString("body").take(5000))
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
