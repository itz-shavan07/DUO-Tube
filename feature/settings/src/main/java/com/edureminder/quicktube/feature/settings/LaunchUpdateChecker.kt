package com.edureminder.quicktube.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.io.File

/**
 * Checks GitHub stable releases once when the main app starts and presents the custom
 * Glassmorphism update modal using the same secure HTTPS + SHA-256 + signature flow as [UpdateScreen].
 */
@Composable
fun LaunchUpdateChecker(installedVersion: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<StableRelease?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(installedVersion) {
        if (checking) return@LaunchedEffect
        checking = true
        try {
            val latest = fetchLatestStableRelease()
            if (latest != null && compareVersions(installedVersion, latest.tag) == -1) {
                release = latest
                showDialog = true
            }
        } catch (_: Exception) {
            // Update checks are optional; a network error must not interrupt app startup.
        } finally {
            checking = false
        }
    }

    val available = release
    if (showDialog && available != null) {
        Dialog(
            onDismissRequest = { if (!downloading) showDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                UpdateContentCard(
                    installedVersion = installedVersion,
                    release = available,
                    checking = false,
                    upToDate = false,
                    downloading = downloading,
                    progress = progress,
                    apkReady = apk != null,
                    error = error,
                    onPrimaryAction = {
                        val ready = apk
                        if (ready != null) {
                            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
                                    )
                                }
                                error = "Allow DUO Tube to install updates, then return and tap Install again."
                            } else {
                                runCatching { installDownloadedUpdate(context, ready) }
                                    .onFailure { error = "Installer couldn't open: ${it.message ?: "Please try again"}" }
                            }
                        } else if (!downloading) {
                            downloading = true
                            progress = 0
                            error = null
                            scope.launch {
                                try {
                                    val expectedSha = available.sha256Url?.let { shaUrl ->
                                        fetchExpectedSha256(shaUrl)
                                            ?: throw SecurityException("Could not verify release checksum file")
                                    }
                                    apk = downloadUpdateApk(context, available.apkUrl, expectedSha256 = expectedSha) { progress = it }
                                } catch (e: Exception) {
                                    error = "Download failed: ${e.message ?: "Please retry"}"
                                } finally {
                                    downloading = false
                                }
                            }
                        }
                    },
                    onLater = { if (!downloading) showDialog = false },
                    onOpenReleasesFallback = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(available.url))) }
                    },
                )
            }
        }
    }
}
