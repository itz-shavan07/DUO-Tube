package com.edureminder.quicktube.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal suspend fun downloadUpdateApk(context: Context, url: String, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
    require(url.startsWith("https://github.com/itz-shavan07/DUO-Tube/releases/download/")) { "Untrusted update URL" }
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 30000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "DUO-Tube-Android")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw java.io.IOException("Download failed (HTTP $code)")
        val total = connection.contentLengthLong
        val file = File(context.cacheDir, "duo-update.apk")
        connection.inputStream.use { input ->
            file.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    downloaded += n
                    if (total > 0) onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                }
            }
        }
        if (!file.exists() || file.length() < 1024) {
            file.delete()
            throw java.io.IOException("Downloaded APK is incomplete")
        }
        file
    } finally {
        connection.disconnect()
    }
}

internal fun installDownloadedUpdate(context: Context, apk: File) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
}
