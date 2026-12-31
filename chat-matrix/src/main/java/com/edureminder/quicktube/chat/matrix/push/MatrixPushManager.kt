package com.edureminder.quicktube.chat.matrix.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.edureminder.quicktube.chat.matrix.data.MatrixPushConfig
import com.edureminder.quicktube.chat.matrix.data.MatrixValidation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.HttpPusherData
import org.matrix.rustcomponents.sdk.PushFormat
import org.matrix.rustcomponents.sdk.PusherIdentifiers
import org.matrix.rustcomponents.sdk.PusherKind
import java.util.LinkedHashSet
import java.util.Locale

/** Pure-JVM bounded deduplication tracker to prevent duplicate message notifications. */
class MatrixNotificationDeduplicator(private val maxEntries: Int = 200) {
    private val seen = LinkedHashSet<String>()

    @Synchronized
    fun shouldShow(eventId: String?): Boolean {
        val key = eventId?.trim().orEmpty()
        if (key.isEmpty()) return true
        if (key in seen) return false
        seen.add(key)
        while (seen.size > maxEntries) {
            val oldest = seen.iterator().next()
            seen.remove(oldest)
        }
        return true
    }

    @Synchronized
    fun clear() = seen.clear()
}

/**
 * Repository-side Matrix push notification architecture.
 *
 * Manages notification channels, Android 13+ permission checks, deduplication, deep-link
 * intents, and SDK HTTP pusher registration/removal. Never fabricates a push gateway or
 * stores Firebase credentials in source control.
 */
class MatrixPushManager(context: Context) {
    private val appContext = context.applicationContext

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MESSAGES,
                "Private Chat Messages",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Encrypted private messages from Matrix rooms"
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CALLS,
                "Private Chat Calls",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Incoming voice and video call alerts"
            },
        )
    }

    fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) true
        else ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

    /** Registers an HTTP pusher with the Matrix homeserver once a real gateway URL & token are provided. */
    suspend fun registerHttpPusher(
        client: Client,
        config: MatrixPushConfig,
        deviceDisplayName: String = "DUO Tube",
    ): Boolean = withContext(Dispatchers.IO) {
        if (!MatrixValidation.isValidHttpsEndpoint(config.pushGatewayUrl) || config.pushKey.isBlank()) {
            return@withContext false
        }
        val identifiers = PusherIdentifiers(pushkey = config.pushKey.trim(), appId = config.appId.trim())
        val httpData = HttpPusherData(
            url = config.pushGatewayUrl.trim(),
            format = PushFormat.EVENT_ID_ONLY,
            defaultPayload = null,
        )
        val kind = PusherKind.Http(httpData)
        client.setPusher(
            identifiers = identifiers,
            kind = kind,
            appDisplayName = "DUO Tube",
            deviceDisplayName = deviceDisplayName,
            profileTag = null,
            lang = Locale.getDefault().language.ifBlank { "en" },
            append = false,
        )
        true
    }

    /** Removes a previously registered HTTP pusher during logout/cleanup. */
    suspend fun deleteHttpPusher(client: Client, config: MatrixPushConfig) = withContext(Dispatchers.IO) {
        if (config.pushKey.isBlank() || config.appId.isBlank()) return@withContext
        val identifiers = PusherIdentifiers(pushkey = config.pushKey.trim(), appId = config.appId.trim())
        runCatching { client.deletePusher(identifiers) }
    }

    /** Displays a privacy-safe notification (no decrypted message body leaked on lock screen). */
    fun showMessageNotification(
        roomId: String,
        roomTitle: String,
        eventId: String?,
        previewText: String,
        isEncrypted: Boolean,
    ): Boolean {
        if (!hasNotificationPermission()) return false
        if (!deduplicator.shouldShow(eventId)) return false
        ensureNotificationChannels()

        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MATRIX_ROOM_ID, roomId)
        }
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                appContext,
                roomId.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_MESSAGES)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(roomTitle.ifBlank { "Private Chat" })
            .setContentText(if (isEncrypted) "New encrypted message" else previewText.take(120))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply { if (pendingIntent != null) setContentIntent(pendingIntent) }
            .build()

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(roomId.hashCode(), notification)
            true
        }.getOrDefault(false)
    }

    fun isFirebaseConfigured(): Boolean = runCatching {
        val resId = appContext.resources.getIdentifier("google_app_id", "string", appContext.packageName)
        resId != 0
    }.getOrDefault(false)

    fun clearDedupCache() = deduplicator.clear()

    companion object {
        const val CHANNEL_MESSAGES = "matrix_messages"
        const val CHANNEL_CALLS = "matrix_calls"
        const val EXTRA_MATRIX_ROOM_ID = "duo_matrix_room_id"
        private val deduplicator = MatrixNotificationDeduplicator()
    }
}
