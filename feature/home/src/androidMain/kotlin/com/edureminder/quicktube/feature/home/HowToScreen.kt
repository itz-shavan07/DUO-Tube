package com.edureminder.quicktube.feature.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.common.Platform
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtChip
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.ui.BrandTile

@Composable
fun HowToScreen(platformName: String, onBack: () -> Unit, openInBrowser: (String) -> Unit, openStatusSaver: () -> Unit) {
    val platform = runCatching { Platform.valueOf(platformName) }.getOrDefault(Platform.YOUTUBE)
    GuideScaffold(
        title = "How to download",
        selectedPlatform = platform,
        onBack = onBack,
        openInBrowser = openInBrowser,
        openStatusSaver = openStatusSaver,
        showTabs = false,
    )
}

/** Interactive Glassmorphism Help Center with step-by-step tabs for WhatsApp, YouTube, Facebook, and Instagram. */
@Composable
fun HelpCenterScreen(onBack: () -> Unit, openInBrowser: (String) -> Unit, openStatusSaver: () -> Unit) {
    GuideScaffold(
        title = "Help Center",
        selectedPlatform = Platform.WHATSAPP,
        onBack = onBack,
        openInBrowser = openInBrowser,
        openStatusSaver = openStatusSaver,
        showTabs = true,
    )
}

private val helpPlatforms = listOf(Platform.WHATSAPP, Platform.YOUTUBE, Platform.FACEBOOK, Platform.INSTAGRAM)

private fun guideStepsFor(platform: Platform): List<Pair<ImageVector, String>> = when (platform) {
    Platform.WHATSAPP -> listOf(
        QtIcons.TouchApp to "Open WhatsApp and view the photo or video status you want to save.",
        QtIcons.Apps to "Come back to DUO Tube and open Status Saver from Home or Me.",
        QtIcons.Download to "Tap Save on any status to keep a crisp copy in your Downloads.",
    )
    Platform.INSTAGRAM -> listOf(
        QtIcons.TouchApp to "Open Instagram right inside DUO Tube (built-in Reels & feed viewer, no browser bar).",
        QtIcons.PlayCircle to "Open any Reel or post you want to save, or copy its link and tap Paste.",
        QtIcons.Download to "Tap the floating Download pill to pick quality and save instantly.",
    )
    Platform.FACEBOOK -> listOf(
        QtIcons.Share to "Open Facebook, find the video or Reel, and tap Share.",
        QtIcons.Link to "Tap Copy link — or share directly to DUO Tube.",
        QtIcons.Download to "Paste the link into DUO Tube's search bar to watch or download.",
    )
    else -> listOf(
        QtIcons.Search to "Search directly inside DUO Tube's YouTube tab, or tap Share on any video or Short.",
        QtIcons.MoreHoriz to "Choose DUO Tube from the Share sheet (or copy the link and tap Paste).",
        QtIcons.Download to "Pick audio (M4A/Opus) or video quality (up to 4K) and download offline.",
    )
}

@Composable
private fun GuideScaffold(
    title: String,
    selectedPlatform: Platform,
    onBack: () -> Unit,
    openInBrowser: (String) -> Unit,
    openStatusSaver: () -> Unit,
    showTabs: Boolean,
) {
    var active by remember(selectedPlatform) { mutableStateOf(selectedPlatform) }
    val context = LocalContext.current
    val ex = LocalQtExtras.current

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { QtTopBar(title, onBack) },
        ) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                if (showTabs) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(helpPlatforms, key = { it.name }) { p ->
                            val label = if (p == Platform.WHATSAPP) "WhatsApp" else p.title
                            QtChip(label, active == p, { active = p })
                        }
                    }
                }
                AnimatedContent(
                    targetState = active,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f),
                    label = "help-guide",
                ) { platform ->
                    val steps = guideStepsFor(platform)
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 14.dp)
                                .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.ELEVATED)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandTile(platform.title, size = 54.dp)
                            Column(Modifier.padding(start = 14.dp)) {
                                Text(platform.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "3 quick steps · fast & private",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        steps.forEachIndexed { i, (icon, text) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp)
                                    .liquidGlass(RoundedCornerShape(20.dp), QtGlassIntensity.REGULAR)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(ex.brand),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                }
                                Text(text, Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.bodyMedium)
                                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
                PillButton(
                    text = when (active) {
                        Platform.WHATSAPP -> "Open Status Saver"
                        Platform.INSTAGRAM -> "Open built-in Instagram"
                        else -> "Open ${active.title}"
                    },
                    onClick = {
                        when (active) {
                            Platform.WHATSAPP -> openStatusSaver()
                            Platform.INSTAGRAM -> openInBrowser("https://www.instagram.com/")
                            else -> {
                                val launch = active.packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
                                if (launch != null) context.startActivity(launch)
                                else if (active.home.isNotBlank()) openInBrowser(active.home)
                                else context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/itz-shavan07/DUO-Tube/releases")))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(vertical = 16.dp),
                )
            }
        }
    }
}
