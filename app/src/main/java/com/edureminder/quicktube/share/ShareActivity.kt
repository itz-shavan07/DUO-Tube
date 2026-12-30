package com.edureminder.quicktube.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.MainActivity
import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.common.ShareAction
import com.edureminder.quicktube.core.common.ShareIntentRouter
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetController
import com.edureminder.quicktube.core.downloadsheet.DownloadSheetHost
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.feature.browser.BrowserScreen
import com.edureminder.quicktube.ui.AppTheme
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject

/**
 * Target of "Share → DUO Tube" from YouTube, Instagram, Facebook, TikTok, etc.
 * Presents a sleek Glass bottom sheet with two direct actions:
 * 1) Play in DUO Tube
 * 2) Download (format & resolution picker over the current app)
 */
class ShareActivity : ComponentActivity() {
    private val sheet: DownloadSheetController by inject()
    private val settings: SettingsRepository by inject()

    private var deep by mutableStateOf<Pair<String, Int>?>(null)
    private var deepRuns = 0
    private var pendingChoice by mutableStateOf<ShareAction.VideoChoice?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (!openFrom(intent)) return
        setContent {
            val s by settings.settings.collectAsStateWithLifecycle(AppSettings())
            val target by sheet.target.collectAsStateWithLifecycle()
            AppTheme(s) {
                deep?.let { (url, run) ->
                    key(run) {
                        Box(Modifier.fillMaxSize().alpha(0f)) {
                            BrowserScreen(
                                startUrl = url, autoDownload = true, silent = true, stateKey = "share-$run",
                                onClose = {}, onOpenVideo = {}, onOpenHistory = {}, onOpenBookmarks = {},
                            )
                        }
                        // The page is invisible: never let a tap reach it.
                        Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
                    }
                }
                pendingChoice?.let { choice ->
                    ShareActionSheet(
                        choice = choice,
                        onPlay = {
                            pendingChoice = null
                            playInApp(choice.url)
                        },
                        onDownload = {
                            openDownloadSheet(choice.url)
                            pendingChoice = null
                        },
                        onDismiss = {
                            pendingChoice = null
                            if (sheet.target.value == null) finish()
                        },
                    )
                }
                DownloadSheetHost(
                    onOpenInBrowser = ::openInApp,
                    onDeepSearch = { deep = it to ++deepRuns },
                    onOpenExisting = ::openDownload,
                )
            }
            // Close only when both the dual-action choice sheet and download format sheet are gone.
            LaunchedEffect(target, pendingChoice) {
                if (target == null && pendingChoice == null) finish()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: Intent): Boolean {
        // A new share replaces the last one entirely: its invisible page must not reopen the sheet later.
        deep = null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        val mediaRepo = get<com.edureminder.quicktube.core.data.MediaRepository>()
        val action = ShareIntentRouter.classify(
            text = text,
            isBlocked = AdultContentFilter::isBlockedUrlOrText,
            isListOrChannel = { normalized ->
                val kind = mediaRepo.linkKind(normalized)
                kind == com.edureminder.quicktube.core.model.ItemKind.PLAYLIST ||
                    kind == com.edureminder.quicktube.core.model.ItemKind.CHANNEL
            },
        )
        return when (action) {
            ShareAction.Empty -> {
                Toast.makeText(this, "No link found to open or download", Toast.LENGTH_SHORT).show()
                finish()
                false
            }
            ShareAction.Blocked -> {
                Toast.makeText(this, AdultContentFilter.BLOCKED_MESSAGE, Toast.LENGTH_LONG).show()
                finish()
                false
            }
            is ShareAction.Bulk -> {
                if (action.blockedCount > 0) {
                    Toast.makeText(this, "Some links were blocked by DUO Safe Browsing", Toast.LENGTH_SHORT).show()
                }
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_BULK, action.safeUrls.joinToString("\n"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                finish()
                false
            }
            is ShareAction.OpenListOrChannel -> {
                get<com.edureminder.quicktube.core.analytics.Analytics>().event(com.edureminder.quicktube.core.analytics.Events.SHARE_TO_DOWNLOAD)
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .setAction(Intent.ACTION_VIEW)
                        .setData(Uri.parse(action.url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                finish()
                false
            }
            is ShareAction.VideoChoice -> {
                pendingChoice = action
                true
            }
        }
    }

    private fun openDownloadSheet(url: String) {
        get<com.edureminder.quicktube.core.analytics.Analytics>().event(com.edureminder.quicktube.core.analytics.Events.SHARE_TO_DOWNLOAD)
        // Instagram posts (photos and carousels too) are read from the post in the invisible browser straight away.
        if (com.edureminder.quicktube.core.extractor.InstagramReader.shortcode(url) != null) {
            sheet.openDirect(com.edureminder.quicktube.core.downloadsheet.SheetTarget.Page(url, browserFirst = true))
        } else {
            sheet.open(url)
        }
    }

    private fun playInApp(url: String) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    /** "Open" in the "already downloaded" dialog: DUO Tube's Play tab (or Downloading, if still in progress). */
    private fun openDownload(task: com.edureminder.quicktube.core.model.DownloadTask) {
        val done = task.status == com.edureminder.quicktube.core.model.DownloadStatus.COMPLETED
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("open", if (done) "play:${task.id}" else "downloads"),
        )
        finish()
    }

    fun openInApp(url: String) {
        startActivity(
            Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(url))
                .putExtra(MainActivity.EXTRA_SHOW_SHEET, true),
        )
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareActionSheet(
    choice: ShareAction.VideoChoice,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ex = LocalQtExtras.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (ex.isDark) Color(0xFF14151A).copy(alpha = 0.96f) else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ex.brandStart.copy(alpha = 0.16f))
                        .border(0.8.dp, ex.brandStart.copy(alpha = 0.36f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(QtIcons.PlayCircle, null, tint = ex.brandStart, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "Open with DUO Tube",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${choice.platformTitle} · ${ShareIntentRouter.shortPreview(choice.url)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Spacer(Modifier.height(16.dp))
            PillButton(
                text = "Play in DUO Tube",
                onClick = onPlay,
                modifier = Modifier.fillMaxWidth(),
                icon = QtIcons.Play,
            )
            Spacer(Modifier.height(10.dp))
            PillButton(
                text = "Download",
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth(),
                icon = QtIcons.Download,
                secondary = true,
            )
        }
    }
}
