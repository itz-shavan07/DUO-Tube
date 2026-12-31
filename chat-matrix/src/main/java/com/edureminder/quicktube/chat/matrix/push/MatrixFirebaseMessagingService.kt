package com.edureminder.quicktube.chat.matrix.push

import android.content.Context
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Firebase Cloud Messaging receiver for Matrix private chat push notifications.
 *
 * Security invariants:
 * - Never logs FCM tokens, event IDs, room IDs, or message payloads.
 * - Notifications use [MatrixPushManager.showMessageNotification] with `VISIBILITY_PRIVATE`
 *   so encrypted message content is never leaked onto the lock screen.
 * - Actual delivery from a Matrix homeserver still requires configuring an HTTPS push gateway
 *   (e.g. Sygnal or UnifiedPush) via [MatrixPushManager.registerHttpPusher].
 */
class MatrixFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        if (token.isBlank()) return
        storePendingToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val roomId = data["room_id"]?.trim().orEmpty()
        if (roomId.isEmpty()) return

        val eventId = data["event_id"]?.trim()
        val roomTitle = data["room_name"]?.trim().orEmpty().ifBlank { "Private Chat" }
        val rawType = data["type"]?.trim().orEmpty()
        val rawBody = data["body"]?.trim().orEmpty()
        val isEventIdOnly = rawType.isEmpty() && rawBody.isEmpty()
        val isEncrypted = rawType == "m.room.encrypted" || data["content_encrypted"] == "true" || isEventIdOnly
        val preview = if (isEncrypted) "" else rawBody.ifBlank { "New encrypted message" }

        MatrixPushManager(applicationContext).showMessageNotification(
            roomId = roomId,
            roomTitle = roomTitle,
            eventId = eventId,
            previewText = preview,
            isEncrypted = isEncrypted,
        )
    }

    companion object {
        private const val PREFS_NAME = "duo_matrix_push"
        private const val KEY_PENDING_TOKEN = "fcm_token"

        fun storePendingToken(context: Context, token: String) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PENDING_TOKEN, token.trim())
                .apply()
        }

        fun getStoredToken(context: Context): String? =
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PENDING_TOKEN, null)
                ?.takeIf { it.isNotBlank() }

        fun clearStoredToken(context: Context) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PENDING_TOKEN)
                .apply()
        }
    }
}
