package com.edureminder.quicktube.feature.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.edureminder.quicktube.core.common.SecurityValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private const val MAX_UPDATE_REDIRECTS = 5
private const val MAX_UPDATE_APK_BYTES = 250L * 1024L * 1024L

internal suspend fun downloadUpdateApk(
    context: Context,
    url: String,
    expectedSha256: String? = null,
    onProgress: (Int) -> Unit,
): File = withContext(Dispatchers.IO) {
    require(SecurityValidators.isTrustedUpdateUrl(url)) { "Untrusted update URL" }
    val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
    val file = File(updatesDir, "duo-update.apk")
    var currentUrl = url
    var redirects = 0
    while (true) {
        val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "DUO-Tube-Android")
        }
        try {
            val code = connection.responseCode
            if (code in 300..399) {
                if (++redirects > MAX_UPDATE_REDIRECTS) throw IOException("Too many redirects")
                val location = connection.getHeaderField("Location")
                if (!SecurityValidators.isAllowedUpdateRedirect(location)) {
                    throw IOException("Blocked untrusted update redirect")
                }
                currentUrl = location
                continue
            }
            if (code !in 200..299) throw IOException("Download failed (HTTP $code)")
            val total = connection.contentLengthLong
            if (total > MAX_UPDATE_APK_BYTES) throw IOException("Update APK exceeds maximum allowed size")
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        downloaded += n
                        if (downloaded > MAX_UPDATE_APK_BYTES) {
                            throw IOException("Update APK exceeds maximum allowed size")
                        }
                        digest.update(buffer, 0, n)
                        output.write(buffer, 0, n)
                        if (total > 0) onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            if (!file.exists() || file.length() < 1024) {
                file.delete()
                throw IOException("Downloaded APK is incomplete")
            }
            if (!expectedSha256.isNullOrBlank()) {
                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!SecurityValidators.matchesSha256(actualSha, expectedSha256)) {
                    file.delete()
                    throw SecurityException("Update checksum verification failed")
                }
            }
            if (!verifyApkSignatureMatchesInstalled(context, file)) {
                file.delete()
                throw SecurityException("Update signature does not match the installed app")
            }
            return@withContext file
        } catch (e: Throwable) {
            if (codeWasFinalFailure(e)) file.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }
    @Suppress("UNREACHABLE_CODE")
    error("Unreachable")
}

private fun codeWasFinalFailure(e: Throwable): Boolean = e is IOException || e is SecurityException

private fun signerDigests(info: PackageInfo): Set<String> {
    val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val signingInfo = info.signingInfo ?: return emptySet()
        if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
    } else {
        @Suppress("DEPRECATION")
        info.signatures
    } ?: return emptySet()
    val md = MessageDigest.getInstance("SHA-256")
    return signatures.map { sig ->
        md.reset()
        md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
    }.toSet()
}

private fun verifyApkSignatureMatchesInstalled(context: Context, apkFile: File): Boolean {
    val pm = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
    }
    val installedInfo = runCatching { pm.getPackageInfo(context.packageName, flags) }.getOrNull() ?: return false
    val archiveInfo = runCatching { pm.getPackageArchiveInfo(apkFile.absolutePath, flags) }.getOrNull() ?: return false
    if (archiveInfo.packageName != context.packageName) return false
    val installed = signerDigests(installedInfo)
    val archive = signerDigests(archiveInfo)
    return installed.isNotEmpty() && archive.isNotEmpty() && installed.any { it in archive }
}

internal fun installDownloadedUpdate(context: Context, apk: File) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
}
