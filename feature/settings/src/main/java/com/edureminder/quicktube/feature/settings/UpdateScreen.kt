package com.edureminder.quicktube.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtColors
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import kotlinx.coroutines.launch
import java.io.File

internal fun parseChangelogLines(rawNotes: String): List<String> =
    rawNotes.lineSequence()
        .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("• ").trim() }
        .filter { it.isNotEmpty() && !it.startsWith("##") }
        .take(12)
        .toList()

/**
 * Dedicated Glassmorphism Update Screen preserving strict HTTPS + SHA-256 + APK signature verification
 * from [InAppUpdater] and [ReleaseChecker].
 */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installedVersion = remember(context) { appVersion(context).ifBlank { "unknown" } }

    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<StableRelease?>(null) }
    var upToDate by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun checkNow() {
        if (checking || downloading) return
        checking = true
        error = null
        upToDate = false
        scope.launch {
            try {
                val latest = fetchLatestStableRelease()
                if (latest == null) {
                    release = null
                    upToDate = true
                } else {
                    release = latest
                    val cmp = compareVersions(installedVersion, latest.tag)
                    upToDate = cmp != null && cmp >= 0
                }
            } catch (_: Exception) {
                error = "Couldn't reach GitHub releases. Check your connection and try again."
            } finally {
                checking = false
            }
        }
    }

    LaunchedEffect(Unit) { checkNow() }

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { QtTopBar("App updates", onBack) },
        ) { pad ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                UpdateContentCard(
                    installedVersion = installedVersion,
                    release = release,
                    checking = checking,
                    upToDate = upToDate,
                    downloading = downloading,
                    progress = progress,
                    apkReady = downloadedApk != null,
                    error = error,
                    onPrimaryAction = {
                        val available = release
                        val ready = downloadedApk
                        when {
                            ready != null -> {
                                if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
                                        )
                                    }
                                    error = "Allow DUO Tube to install updates, then return and tap Install again."
                                } else {
                                    runCatching { installDownloadedUpdate(context, ready) }
                                        .onFailure { error = "Couldn't open the installer. Try downloading from GitHub Releases below." }
                                }
                            }
                            available != null && !upToDate -> {
                                downloading = true
                                progress = 0
                                error = null
                                scope.launch {
                                    try {
                                        val expectedSha = available.sha256Url?.let { shaUrl ->
                                            fetchExpectedSha256(shaUrl)
                                                ?: throw SecurityException("Could not verify release checksum file")
                                        }
                                        downloadedApk = downloadUpdateApk(context, available.apkUrl, expectedSha256 = expectedSha) {
                                            progress = it
                                        }
                                    } catch (e: Exception) {
                                        error = e.message?.takeIf { it.length <= 80 } ?: "Download failed. Please retry."
                                    } finally {
                                        downloading = false
                                    }
                                }
                            }
                            else -> checkNow()
                        }
                    },
                    onLater = onBack,
                    onOpenReleasesFallback = {
                        val fallbackUrl = release?.url ?: "https://github.com/itz-shavan07/DUO-Tube/releases"
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl))) }
                    },
                )
            }
        }
    }
}

@Composable
internal fun UpdateContentCard(
    installedVersion: String,
    release: StableRelease?,
    checking: Boolean,
    upToDate: Boolean,
    downloading: Boolean,
    progress: Int,
    apkReady: Boolean,
    error: String?,
    onPrimaryAction: () -> Unit,
    onLater: () -> Unit,
    onOpenReleasesFallback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ex = LocalQtExtras.current
    val smoothProgress by animateFloatAsState(
        targetValue = (progress.coerceIn(0, 100)) / 100f,
        animationSpec = tween(220),
        label = "update-progress",
    )
    val hasUpdate = release != null && !upToDate
    val badgeText = when {
        checking -> "Checking…"
        apkReady -> "Ready to install"
        downloading -> "Downloading $progress%"
        hasUpdate -> "Update available"
        upToDate -> "Up to date"
        else -> "DUO Tube"
    }
    val badgeColor = when {
        apkReady || upToDate -> QtColors.Success
        hasUpdate || downloading -> ex.brandStart
        else -> MaterialTheme.colorScheme.primary
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        radius = 28.dp,
        intensity = QtGlassIntensity.ELEVATED,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ex.brand)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp),
                    )
                } else {
                    Icon(
                        if (apkReady) QtIcons.CheckCircle else if (hasUpdate) QtIcons.Downloading else QtIcons.Refresh,
                        null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Badge(badgeText, color = badgeColor)

            Text(
                when {
                    apkReady -> "Update Verified"
                    hasUpdate -> "New Version Ready"
                    upToDate -> "You're on the latest"
                    checking -> "Checking for updates"
                    else -> "DUO Tube Updates"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )

            // Version comparison pills (Current -> New)
            Row(
                Modifier
                    .padding(top = 14.dp)
                    .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.SUBTLE)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("v$installedVersion", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (release != null) {
                    Icon(QtIcons.ChevronRight, null, tint = ex.brandStart, modifier = Modifier.size(18.dp))
                    Text(
                        release.tag,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (hasUpdate) ex.brandStart else QtColors.Success,
                    )
                }
            }

            // What's New changelog
            val notes = remember(release?.notes) { parseChangelogLines(release?.notes.orEmpty()) }
            if (notes.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .liquidGlass(RoundedCornerShape(20.dp), QtGlassIntensity.SUBTLE)
                        .padding(16.dp),
                ) {
                    Text(
                        "What's new",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        notes.forEach { line ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(ex.brandStart),
                                )
                                Text(
                                    line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Smooth animated download progress
            if (downloading) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .liquidGlass(RoundedCornerShape(18.dp), QtGlassIntensity.SUBTLE)
                        .padding(14.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Downloading APK…", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text("$progress%", style = MaterialTheme.typography.labelLarge, color = ex.brandStart)
                    }
                    LinearProgressIndicator(
                        progress = { smoothProgress },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp).clip(RoundedCornerShape(50)),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }

            if (apkReady) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .liquidGlass(RoundedCornerShape(16.dp), QtGlassIntensity.SUBTLE, tint = QtColors.Success)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(QtIcons.Shield, null, tint = QtColors.Success, modifier = Modifier.size(18.dp))
                    Text(
                        if (release?.sha256Url != null) "SHA-256 & signature verified. Ready to install."
                        else "App signature verified. Ready to install.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            error?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            Spacer(Modifier.height(20.dp))

            PillButton(
                text = when {
                    apkReady -> "Install Update"
                    downloading -> "Downloading $progress%"
                    hasUpdate -> "Update Now"
                    checking -> "Checking…"
                    else -> "Check Again"
                },
                onClick = { if (!checking && !downloading) onPrimaryAction() },
                icon = when {
                    apkReady -> QtIcons.CheckCircle
                    hasUpdate -> QtIcons.Download
                    else -> QtIcons.Refresh
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(enabled = !downloading, onClick = onLater) {
                    Text(if (hasUpdate) "Later" else "Close")
                }
                TextButton(onClick = onOpenReleasesFallback) {
                    Text("GitHub Releases")
                }
            }
        }
    }
}
