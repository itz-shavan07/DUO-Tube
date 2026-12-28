package com.edureminder.quicktube.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.File

/**
 * Checks GitHub stable releases once when the main app starts and offers an in-app download/install flow.
 * The check is intentionally non-blocking and never runs while the app is in the background.
 */
@Composable
fun LaunchUpdateChecker(installedVersion: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<StableRelease?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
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
        AlertDialog(
            onDismissRequest = { if (!downloading) showDialog = false },
            title = { Text("DUO Tube update available") },
            text = {
                Column {
                    Text("Version ${available.tag}")
                    if (available.notes.isNotBlank()) {
                        Text(available.notes, modifier = Modifier.padding(top = 8.dp).heightIn(max = 160.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
                    }
                    if (downloading) {
                        LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                        Text("Downloading $progress%", modifier = Modifier.padding(top = 6.dp))
                    }
                    apk?.let {
                        Text(
                            if (available.sha256Url != null) "APK verified (SHA-256 + signature). Tap Install to continue."
                            else "APK signature verified. Tap Install to continue.",
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
                }
            },
            confirmButton = {
                TextButton(enabled = !downloading, onClick = {
                    val ready = apk
                    if (ready != null) {
                        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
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
                }) { Text(if (apk == null) "Download update" else "Install update") }
            },
            dismissButton = { TextButton(enabled = !downloading, onClick = { showDialog = false }) { Text("Later") } },
        )
    }
}
