package com.edureminder.quicktube.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import coil3.compose.AsyncImage
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.ItemKind
import com.edureminder.quicktube.core.model.MediaItem

@Composable
fun Thumbnail(
    url: String?,
    modifier: Modifier = Modifier,
    corner: Int = 14,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(corner.dp)
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(
                if (ex.isGlass) Modifier.border(0.75.dp, Color.White.copy(alpha = if (ex.isDark) 0.14f else 0.48f), shape)
                else Modifier,
            ),
    ) {
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        overlay()
    }
}

/** Small frosted acrylic pill in the corner of a thumbnail (duration, LIVE, count). */
@Composable
fun BoxScope.CornerLabel(text: String, modifier: Modifier = Modifier, live: Boolean = false) {
    if (text.isBlank()) return
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier.align(Alignment.BottomEnd).padding(8.dp).clip(shape)
            .background(if (live) Color(0xFFE5243B).copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.62f))
            .border(0.7.dp, Color.White.copy(alpha = 0.24f), shape)
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (live) Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White)).also { Spacer(Modifier.width(4.dp)) }
        Text(text, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Avatar(url: String?, size: Int = 36, modifier: Modifier = Modifier) {
    val ex = LocalQtExtras.current
    Box(
        modifier.size(size.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (ex.isGlass) Modifier.border(0.8.dp, Color.White.copy(alpha = if (ex.isDark) 0.20f else 0.60f), CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (url == null) Icon(QtIcons.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size((size * 0.55f).dp))
        else AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

fun MediaItem.subtitle(): String = when (kind) {
    ItemKind.CHANNEL -> listOf(
        if (subscriberCount >= 0) "${Format.count(subscriberCount)} subscribers" else "",
        if (streamCount >= 0) "$streamCount videos" else "",
    ).filter { it.isNotBlank() }.joinToString(" • ")
    ItemKind.PLAYLIST -> listOf(uploader, if (streamCount >= 0) "$streamCount videos" else "").filter { it.isNotBlank() }.joinToString(" • ")
    ItemKind.VIDEO -> listOf(uploader, Format.views(viewCount, isLive), uploadDate.orEmpty()).filter { it.isNotBlank() }.joinToString(" • ")
}

/** Accent-tinted frosted round download button used on every media card. */
@Composable
fun DownloadIconButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    QtIconButton(
        icon = QtIcons.Download,
        contentDescription = "Download",
        onClick = onClick,
        modifier = modifier,
        tint = MaterialTheme.colorScheme.primary,
        size = 40.dp,
        iconSize = 20.dp,
        style = QtIconStyle.TINTED,
    )
}

/** How far each YouTube video was watched (video id → 0..1), from the watch history; provided by the app. */
val LocalWatchProgress = androidx.compose.runtime.staticCompositionLocalOf<Map<String, Float>> { emptyMap() }

/** YouTube's red "watched" bar along the bottom of a thumbnail, when the video was partly watched. */
@Composable
fun BoxScope.WatchedBar(url: String) {
    val p = com.edureminder.quicktube.core.common.Urls.youtubeVideoId(url)?.let { LocalWatchProgress.current[it] } ?: return
    if (p < 0.02f) return
    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.35f))) {
        Box(Modifier.fillMaxWidth(p).height(3.dp).background(Color(0xFFFF0033)))
    }
}

/** Full-width feed card: large thumbnail, avatar, title, quick download, and optional 3-dot overflow menu. */
@Composable
fun VideoFeedCard(
    item: MediaItem,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onChannel: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().pressable(scaleDown = 0.985f, role = null, onClick = onClick).padding(bottom = 18.dp)) {
        Thumbnail(item.thumbnail, Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f), corner = 22) {
            CornerLabel(if (item.isLive) "LIVE" else Format.duration(item.durationSec), live = item.isLive)
            WatchedBar(item.url)
        }
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.Top) {
            Avatar(item.uploaderAvatar, 38, Modifier.then(if (onChannel != null) Modifier.pressable(scaleDown = 0.9f, onClick = onChannel) else Modifier))
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    item.subtitle(), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            DownloadIconButton(onDownload)
            if (onMore != null) {
                QtIconButton(
                    icon = QtIcons.MoreVert,
                    contentDescription = "More options",
                    onClick = onMore,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 38.dp,
                    iconSize = 20.dp,
                    style = QtIconStyle.PLAIN,
                )
            }
        }
    }
}

/** YouTube-style 3-dot overflow bottom sheet for feed cards and search rows. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VideoOverflowSheet(
    item: MediaItem,
    onDismiss: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onSaveWatchLater: (() -> Unit)? = null,
    onSavePlaylist: (() -> Unit)? = null,
    onListenMusic: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onNotInterested: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumbnail(item.thumbnail, Modifier.width(84.dp).aspectRatio(16f / 9f), corner = 10)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.uploader, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            @Composable
            fun action(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pressable(scaleDown = 0.985f, onClick = { onDismiss(); onClick() })
                        .padding(horizontal = 20.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 18.dp))
                }
            }
            onPlayNext?.let { action(QtIcons.PlaylistPlay, "Play next in queue", it) }
            onSaveWatchLater?.let { action(QtIcons.BookmarkBorder, "Save to Watch Later", it) }
            onSavePlaylist?.let { action(QtIcons.PlaylistAdd, "Save to playlist", it) }
            onListenMusic?.let { action(QtIcons.MusicNote, "Listen in Music", it) }
            onDownload?.let { if (!item.isLive) action(QtIcons.Download, "Download", it) }
            onShare?.let { action(QtIcons.Share, "Share", it) }
            onNotInterested?.let { action(QtIcons.Close, "Not interested", it) }
            onReport?.let { action(QtIcons.Feedback, "Report", it) }
        }
    }
}

/** Compact list row: thumbnail on the left. Used for search results and related videos. */
@Composable
fun MediaRow(
    item: MediaItem,
    onClick: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, role = null, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.kind == ItemKind.CHANNEL) {
            Box(Modifier.width(148.dp), contentAlignment = Alignment.Center) { Avatar(item.thumbnail, 76) }
        } else {
            Thumbnail(item.thumbnail, Modifier.width(148.dp).aspectRatio(16f / 9f), corner = 16) {
                when (item.kind) {
                    ItemKind.PLAYLIST -> Box(
                        Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.38f).height(200.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(QtIcons.PlaylistPlay, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            if (item.streamCount >= 0) Text("${item.streamCount}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    else -> { CornerLabel(if (item.isLive) "LIVE" else Format.duration(item.durationSec), live = item.isLive); WatchedBar(item.url) }
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
            Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                item.subtitle(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (onDownload != null && item.kind == ItemKind.VIDEO && !item.isLive) DownloadIconButton(onDownload)
        else if (onMore != null) QtIconButton(QtIcons.MoreVert, "More", onMore, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 38.dp, iconSize = 20.dp, style = QtIconStyle.PLAIN)
    }
}

/** Square card used in horizontal music rows. */
@Composable
fun MediaTile(item: MediaItem, onClick: () -> Unit, onDownload: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.width(160.dp).pressable(scaleDown = 0.96f, role = null, onClick = onClick)) {
        Thumbnail(item.thumbnail, Modifier.fillMaxWidth().aspectRatio(1f), corner = 20) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.45f)))))
            if (item.kind == ItemKind.PLAYLIST) Icon(
                QtIcons.PlaylistPlay, null, tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).size(22.dp),
            ) else CornerLabel(Format.duration(item.durationSec))
            QtIconButton(
                icon = QtIcons.Download,
                contentDescription = "Download",
                onClick = onDownload,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                tint = Color.White,
                container = Color.Black.copy(alpha = 0.44f),
                size = 34.dp,
                iconSize = 18.dp,
                style = QtIconStyle.PLAIN,
            )
        }
        Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
        Text(item.subtitle(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}
