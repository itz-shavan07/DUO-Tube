package com.edureminder.quicktube.chat.matrix.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.chat.matrix.data.MatrixMessage
import com.edureminder.quicktube.chat.matrix.data.MatrixReaction
import com.edureminder.quicktube.chat.matrix.data.MatrixReplyRef
import com.edureminder.quicktube.core.designsystem.icon.QtIcons

internal val quickReactionEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "🎉", "👏", "🙏", "👀")

@Composable
internal fun MatrixReplyQuote(reply: MatrixReplyRef, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(width = 3.dp, height = 28.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
        Column(Modifier.weight(1f)) {
            if (reply.sender.isNotBlank()) {
                Text(
                    reply.sender,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                reply.preview,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun MatrixReactionRow(
    reactions: List<MatrixReaction>,
    onToggle: (String) -> Unit,
    onInspect: (MatrixReaction) -> Unit,
) {
    if (reactions.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        reactions.forEach { r ->
            val bg = if (r.reactedByMe) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
            val borderColor = if (r.reactedByMe) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(0.8.dp, borderColor, RoundedCornerShape(50))
                    .combinedClickable(
                        onClick = { onToggle(r.key) },
                        onLongClick = { onInspect(r) },
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(r.key, style = MaterialTheme.typography.labelMedium)
                Text(
                    r.count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (r.reactedByMe) FontWeight.Bold else FontWeight.Normal,
                    color = if (r.reactedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
internal fun MatrixThreadBadge(
    replyCount: Int,
    latestPreview: String?,
    onClick: () -> Unit,
) {
    Row(
        Modifier.padding(top = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(QtIcons.Lyrics, contentDescription = "Open thread", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        Text(
            buildString {
                append(if (replyCount == 1) "1 reply" else "$replyCount replies")
                if (!latestPreview.isNullOrBlank()) append(" · $latestPreview")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MatrixMessageActionsSheet(
    message: MatrixMessage,
    inThread: Boolean,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onOpenThread: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                message.body.ifBlank { message.media?.filename ?: "Message" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickReactionEmojis.forEach { emoji ->
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                onReact(emoji)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(emoji, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (message.canBeRepliedTo) {
                TextButton(onClick = { onReply(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Reply to message")
                }
            }
            if (!inThread && !message.eventId.isNullOrBlank() && !message.isRedacted) {
                TextButton(onClick = { onOpenThread(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (message.threadReplyCount > 0) "Open thread (${message.threadReplyCount})" else "Start thread")
                }
            }
        }
    }
}

@Composable
internal fun MatrixReactionParticipantsDialog(
    reaction: MatrixReaction,
    onToggleOwn: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${reaction.key}  Reactions (${reaction.count})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                reaction.senderIds.forEach { sender ->
                    Text(sender, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onToggleOwn(); onDismiss() }) {
                Text(if (reaction.reactedByMe) "Remove mine" else "Add mine")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
