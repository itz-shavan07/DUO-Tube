package com.edureminder.quicktube.chat.matrix.data

import org.matrix.rustcomponents.sdk.MediaSource

data class MatrixAccount(
    val userId: String,
    val homeserver: String,
    val deviceId: String = "",
    val displayName: String? = null,
    val avatarUrl: String? = null,
)

data class MatrixRoomSummary(
    val id: String,
    val name: String,
    val encrypted: Boolean,
    val isDirect: Boolean = false,
    val memberCount: Long = 0L,
    val hasActiveCall: Boolean = false,
    val activeCallParticipants: List<String> = emptyList(),
)

enum class MatrixMediaKind { IMAGE, VIDEO, AUDIO, FILE }

enum class MatrixSendStatus { SENDING, SENT, FAILED }

data class MatrixMediaInfo(
    val kind: MatrixMediaKind,
    val filename: String,
    val mimeType: String,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val source: MediaSource? = null,
    val thumbnailSource: MediaSource? = null,
)

data class MatrixReaction(
    val key: String,
    val senderIds: List<String>,
    val reactedByMe: Boolean,
) {
    val count: Int get() = senderIds.size
}

data class MatrixReplyRef(
    val eventId: String,
    val sender: String,
    val preview: String,
)

data class MatrixMessage(
    val id: String,
    val eventId: String?,
    val transactionId: String?,
    val sender: String,
    val senderDisplayName: String,
    val body: String,
    val isOwn: Boolean,
    val timestampMs: Long = 0L,
    val isEdited: Boolean = false,
    val isRedacted: Boolean = false,
    val isUndecryptable: Boolean = false,
    val sendStatus: MatrixSendStatus = MatrixSendStatus.SENT,
    val sendError: String? = null,
    val canBeRepliedTo: Boolean = false,
    val media: MatrixMediaInfo? = null,
    val reactions: List<MatrixReaction> = emptyList(),
    val replyTo: MatrixReplyRef? = null,
    val threadRootId: String? = null,
    val threadReplyCount: Int = 0,
    val threadLatestPreview: String? = null,
)

sealed interface MatrixMediaDownloadState {
    data object Idle : MatrixMediaDownloadState
    data class Loading(val label: String = "Downloading…") : MatrixMediaDownloadState
    data class Ready(val localPath: String, val mimeType: String) : MatrixMediaDownloadState
    data class Failed(val message: String) : MatrixMediaDownloadState
}

data class MatrixUploadProgress(
    val filename: String,
    val kind: MatrixMediaKind,
    val fraction: Float? = null,
    val statusText: String = "Uploading…",
)

data class MatrixVerificationStatus(
    val message: String = "Not started",
    val sasDisplay: String? = null,
    val senderId: String? = null,
    val flowId: String? = null,
    val awaitingStartSas: Boolean = false,
    val isActive: Boolean = false,
    val isFinished: Boolean = false,
)

data class MatrixDeviceInfo(
    val deviceId: String,
    val displayName: String,
    val lastSeenIp: String? = null,
    val lastSeenTs: Long? = null,
    val isCurrent: Boolean = false,
)

data class MatrixPushConfig(
    val pushGatewayUrl: String = "",
    val pushKey: String = "",
    val appId: String = "com.savan5685k.duo.matrix",
    val registered: Boolean = false,
    val firebaseAvailable: Boolean = false,
)

data class MatrixRtcCapability(
    val livekitSupported: Boolean = false,
    val transportSummary: String = "Not checked",
    val livekitUrl: String? = null,
    val serviceUrl: String? = null,
)

sealed interface MatrixCallState {
    data object Idle : MatrixCallState
    data class CheckingCapabilities(val roomId: String) : MatrixCallState
    data class InfrastructureRequired(val roomId: String, val reason: String) : MatrixCallState
    data class IncomingCall(val roomId: String, val participants: List<String>) : MatrixCallState
    data class OutgoingCall(val roomId: String, val isVideo: Boolean) : MatrixCallState
    data class Connecting(
        val roomId: String,
        val roomTitle: String,
        val isVideo: Boolean,
    ) : MatrixCallState
    data class ActiveCall(
        val roomId: String,
        val isVideo: Boolean,
        val participants: List<String>,
        val roomTitle: String = "",
        val isMicMuted: Boolean = false,
        val isCameraEnabled: Boolean = isVideo,
        val isSpeakerOn: Boolean = isVideo,
        val isFrontCamera: Boolean = true,
        val isReconnecting: Boolean = false,
        val startedAtMs: Long = 0L,
    ) : MatrixCallState
    data class Error(val roomId: String, val isVideo: Boolean, val message: String) : MatrixCallState
    data class Ended(val reason: String) : MatrixCallState
}

/** Pure helper to aggregate a reaction toggle cleanly for unit tests and UI feedback. */
object MatrixModelHelpers {
    fun formatTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val formatter = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        return formatter.format(java.util.Date(timestampMs))
    }

    fun formatDateTime(timestampMs: Long?): String {
        if (timestampMs == null || timestampMs <= 0L) return "Unknown"
        val formatter = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault())
        return formatter.format(java.util.Date(timestampMs))
    }

    fun mergeReactions(
        existing: List<MatrixReaction>,
        emoji: String,
        myUserId: String,
    ): List<MatrixReaction> {
        val mutable = existing.toMutableList()
        val idx = mutable.indexOfFirst { it.key == emoji }
        if (idx < 0) {
            mutable.add(MatrixReaction(key = emoji, senderIds = listOf(myUserId), reactedByMe = true))
        } else {
            val current = mutable[idx]
            val nextSenders = if (myUserId in current.senderIds) {
                current.senderIds.filterNot { it == myUserId }
            } else {
                current.senderIds + myUserId
            }
            if (nextSenders.isEmpty()) mutable.removeAt(idx)
            else mutable[idx] = current.copy(senderIds = nextSenders, reactedByMe = myUserId in nextSenders)
        }
        return mutable
    }
}
