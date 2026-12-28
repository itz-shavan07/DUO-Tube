package com.edureminder.quicktube.feature.library

import com.edureminder.quicktube.core.ui.readableWidth
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.edureminder.quicktube.core.model.DownloadTask
import com.edureminder.quicktube.core.designsystem.pressable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.model.DownloadStatus
import com.edureminder.quicktube.core.ui.ConfirmDialog
import com.edureminder.quicktube.core.ui.EmptyBox
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DownloadingScreen(onBack: () -> Unit) {
    val vm = koinViewModel<LibraryViewModel>()
    val active by vm.active.collectAsStateWithLifecycle()
    val speeds by vm.speeds.collectAsStateWithLifecycle()
    var cancel by remember { mutableStateOf<Long?>(null) }
    val anyRunning = active.any { it.status.isActive }
    val failedCount = active.count { it.status == DownloadStatus.FAILED }
    val runningCount = active.count { it.status.isActive }
    val totalSpeed = speeds.entries.sumOf { (id, s) -> if (active.any { it.id == id && it.status.isActive }) s else 0L }
    val ex = LocalQtExtras.current
    QtGlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
        QtTopBar("Downloading (${active.size})", onBack) {
            if (active.isNotEmpty()) TextButton(onClick = { if (anyRunning) vm.pauseAll() else vm.resumeAll() }) {
                Text(if (anyRunning) "Pause all" else "Start all")
            }
        }
    }) { pad ->
        if (active.isEmpty()) EmptyBox("Nothing downloading", "Finished files are in the Play tab", Modifier.fillMaxSize().padding(pad))
        else LazyColumn(
            Modifier.fillMaxSize().padding(pad).readableWidth(900.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "summary") {
                val cs = MaterialTheme.colorScheme
                Row(
                    Modifier.fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.SUBTLE, tint = ex.brandStart)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val parts = buildList {
                        if (runningCount > 0) add("$runningCount active")
                        if (totalSpeed > 0) add("${com.edureminder.quicktube.core.common.Format.bytes(totalSpeed)}/s")
                        if (failedCount > 0) add("$failedCount failed")
                        if (isEmpty()) add("${active.size} paused/queued")
                    }
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    if (failedCount > 0) {
                        TextButton(onClick = vm::retryFailed) { Text("Retry failed") }
                    }
                }
            }
            items(active, key = { it.id }) { t ->
                DownloadCard(
                    t, speeds[t.id] ?: 0, Modifier.animateItem(),
                    onPause = { vm.pause(t.id) }, onResume = { vm.resume(t.id) }, onCancel = { cancel = t.id },
                )
            }
        }
    }
    }
    cancel?.let { id ->
        ConfirmDialog("Cancel download?", "The partially downloaded file will be removed.", "Cancel download",
            onConfirm = { vm.delete(listOf(id)) }, onDismiss = { cancel = null })
    }
}

/**
 * One download as a card: thumbnail with a status badge, the title (two lines at most), a thin progress bar,
 * and a single status line that never wraps. Actions sit in a narrow column so the text keeps the width.
 */
@Composable
private fun DownloadCard(
    t: DownloadTask, speed: Long, modifier: Modifier,
    onPause: () -> Unit, onResume: () -> Unit, onCancel: () -> Unit,
) {
    val failed = t.status == DownloadStatus.FAILED
    val cs = MaterialTheme.colorScheme
    val ex = LocalQtExtras.current
    Row(
        modifier.fillMaxWidth()
            .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.REGULAR, tint = if (failed) cs.error else null)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(92.dp).aspectRatio(16f / 9f)) {
            FileThumb(t, Modifier.fillMaxSize())
            // Status badge on the thumbnail.
            val (icon, tint) = when (t.status) {
                DownloadStatus.FAILED -> QtIcons.Error to cs.error
                DownloadStatus.PAUSED -> QtIcons.Pause to cs.onSurface
                DownloadStatus.MERGING -> QtIcons.Tune to cs.primary
                DownloadStatus.QUEUED, DownloadStatus.WAITING_NETWORK -> QtIcons.Schedule to cs.onSurface
                else -> QtIcons.Downloading to cs.primary
            }
            Box(
                Modifier.align(Alignment.BottomStart).padding(5.dp).size(22.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = if (tint == cs.onSurface) Color.White else tint, modifier = Modifier.size(14.dp)) }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            Text(
                t.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp), fontWeight = FontWeight.SemiBold,
            )
            if (t.status == DownloadStatus.MERGING) GradientProgress(0f, Modifier.fillMaxWidth().padding(vertical = 7.dp), indeterminate = true)
            else GradientProgress(t.progress, Modifier.fillMaxWidth().padding(vertical = 7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    statusText(t, speed), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (failed) cs.error else cs.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
                if (!failed && t.status != DownloadStatus.MERGING) Text(
                    "${(t.progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    color = cs.onSurface, modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (t.status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED, DownloadStatus.WAITING_NETWORK -> QtIconButton(
                    QtIcons.Pause, "Pause", onPause, tint = cs.primary, size = 38.dp, iconSize = 20.dp, style = QtIconStyle.TINTED,
                )
                DownloadStatus.PAUSED -> QtIconButton(
                    QtIcons.Play, "Resume", onResume, tint = cs.primary, size = 38.dp, iconSize = 20.dp, style = QtIconStyle.TINTED,
                )
                DownloadStatus.FAILED -> QtIconButton(
                    QtIcons.Refresh, "Retry", onResume, tint = cs.error, size = 38.dp, iconSize = 20.dp, style = QtIconStyle.TINTED,
                )
                else -> Spacer(Modifier.size(38.dp))
            }
            Spacer(Modifier.height(4.dp))
            QtIconButton(
                QtIcons.Close, "Cancel", onCancel,
                tint = cs.onSurfaceVariant, size = 32.dp, iconSize = 17.dp, style = QtIconStyle.PLAIN,
            )
        }
    }
}
