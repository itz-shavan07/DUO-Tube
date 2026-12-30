package com.edureminder.quicktube.core.playerui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.common.ShareIntentRouter
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.pressable

/**
 * Glass bottom sheet for casting or sending the current video to a TV / smart screen.
 * Uses honest native Android casting (Miracast / Smart View / Chromecast system screen cast,
 * external DLNA/TV player hand-off, and clipboard copy) without fake receiver stubs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastSheet(
    title: String?,
    videoUrl: String?,
    streamUrl: String? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ex = LocalQtExtras.current
    val safeVideoUrl = videoUrl?.takeIf(ShareIntentRouter::isSafeCastUrl)
    val safeStreamUrl = streamUrl?.takeIf(ShareIntentRouter::isSafeCastUrl)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (ex.isDark) Color(0xFF14151A).copy(alpha = 0.96f) else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 18.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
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
                    Icon(QtIcons.Cast, null, tint = ex.brandStart, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("Cast to TV", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        title?.takeIf { it.isNotBlank() } ?: "Mirror your screen or open in a TV app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            CastOptionRow(
                icon = QtIcons.Cast,
                title = "Cast screen to TV",
                subtitle = "Chromecast, Miracast, Smart View & Wi-Fi Display",
                onClick = {
                    onDismiss()
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure {
                            Toast.makeText(context, "Cast settings are not available on this device", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
            )

            if (safeStreamUrl != null) {
                CastOptionRow(
                    icon = QtIcons.OpenInNew,
                    title = "Open stream in TV / DLNA app",
                    subtitle = "Send direct video stream to VLC, Web Video Caster, or TV apps",
                    onClick = {
                        onDismiss()
                        val view = Intent(Intent.ACTION_VIEW)
                            .setDataAndType(Uri.parse(safeStreamUrl), "video/*")
                        runCatching {
                            context.startActivity(Intent.createChooser(view, "Cast or open video with"))
                        }.onFailure {
                            Toast.makeText(context, "No compatible video or TV app found", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }

            if (safeVideoUrl != null) {
                CastOptionRow(
                    icon = QtIcons.Share,
                    title = "Share link to TV / casting app",
                    subtitle = "Send this video link to another device or receiver app",
                    onClick = {
                        onDismiss()
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, safeVideoUrl)
                        runCatching {
                            context.startActivity(Intent.createChooser(send, "Send video to"))
                        }.onFailure {
                            Toast.makeText(context, "Couldn't open share menu", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                CastOptionRow(
                    icon = QtIcons.ContentCopy,
                    title = "Copy video link",
                    subtitle = safeVideoUrl,
                    onClick = {
                        onDismiss()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Video link", safeVideoUrl))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }
}

@Composable
private fun CastOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val ex = LocalQtExtras.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (ex.isDark) 0.55f else 0.72f))
            .border(0.75.dp, Color.White.copy(alpha = if (ex.isDark) 0.10f else 0.35f), RoundedCornerShape(16.dp))
            .pressable(scaleDown = 0.985f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}
