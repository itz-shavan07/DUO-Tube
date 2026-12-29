package com.edureminder.quicktube.chat.matrix.data

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.ClientBuilder
import org.matrix.rustcomponents.sdk.EnableRecoveryProgress
import org.matrix.rustcomponents.sdk.EnableRecoveryProgressListener
import org.matrix.rustcomponents.sdk.RecoveryState
import org.matrix.rustcomponents.sdk.SessionVerificationController
import org.matrix.rustcomponents.sdk.SessionVerificationControllerDelegate
import org.matrix.rustcomponents.sdk.SessionVerificationData
import org.matrix.rustcomponents.sdk.SessionVerificationRequestDetails
import org.matrix.rustcomponents.sdk.AttachmentKind
import org.matrix.rustcomponents.sdk.FileInfo
import org.matrix.rustcomponents.sdk.UploadParameters
import org.matrix.rustcomponents.sdk.UploadSource
import org.matrix.rustcomponents.sdk.Session
import org.matrix.rustcomponents.sdk.SlidingSyncVersion
import org.matrix.rustcomponents.sdk.SyncService
import org.matrix.rustcomponents.sdk.Timeline
import org.matrix.rustcomponents.sdk.TimelineDiff
import org.matrix.rustcomponents.sdk.TimelineItem
import org.matrix.rustcomponents.sdk.TimelineItemContent
import org.matrix.rustcomponents.sdk.MsgLikeKind
import org.matrix.rustcomponents.sdk.TimelineListener
import org.matrix.rustcomponents.sdk.TaskHandle
import org.matrix.rustcomponents.sdk.messageEventContentFromMarkdown
import org.matrix.rustcomponents.sdk.use
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class MatrixAccount(val userId: String, val homeserver: String)

data class MatrixRoomSummary(
    val id: String,
    val name: String,
    val encrypted: Boolean,
)

data class MatrixMessage(
    val sender: String,
    val body: String,
    val isOwn: Boolean,
)

data class MatrixVerificationStatus(
    val message: String = "Not started",
    val sasDisplay: String? = null,
    val senderId: String? = null,
    val flowId: String? = null,
)

class MatrixConversation internal constructor(
    private val room: org.matrix.rustcomponents.sdk.Room,
    private val timeline: Timeline,
    private val listenerHandle: TaskHandle,
    private val mutableMessages: MutableStateFlow<List<MatrixMessage>>,
) {
    val messages: StateFlow<List<MatrixMessage>> = mutableMessages.asStateFlow()

    suspend fun send(text: String) {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "Message cannot be empty." }
        val content = messageEventContentFromMarkdown(trimmed)
        try {
            timeline.send(content)
        } finally {
            runCatching { content.destroy() }
        }
    }

    suspend fun sendFile(file: File, mimeType: String) {
        require(file.isFile && file.length() > 0L) { "Selected file is empty or unavailable." }
        val info = FileInfo(
            mimetype = mimeType,
            size = file.length().toULong(),
            thumbnailInfo = null,
            thumbnailSource = null,
        )
        val attachment = AttachmentKind.File(info)
        val params = UploadParameters(
            source = UploadSource.File(file.absolutePath),
            caption = null,
            formattedCaption = null,
            mentions = null,
            inReplyTo = null,
            extraContentJson = null,
        )
        val handle = timeline.sendAttachment(params, attachment)
        try {
            handle.join()
        } finally {
            runCatching { handle.destroy() }
            runCatching { attachment.destroy() }
        }
    }

    fun close() {
        runCatching { listenerHandle.destroy() }
        runCatching { timeline.close() }
        runCatching { room.close() }
    }
}

class MatrixClientRepository(context: Context) {
    private val appContext = context.applicationContext
    private val sessionStore = EncryptedMatrixSessionStore(appContext)
    private val dataDirectory = File(appContext.filesDir, "matrix/session-data")
    private val cacheDirectory = File(appContext.cacheDir, "matrix/session-cache")

    @Volatile private var client: Client? = null
    @Volatile private var syncService: SyncService? = null
    @Volatile private var verificationController: SessionVerificationController? = null
    private val mutableVerificationStatus = MutableStateFlow(MatrixVerificationStatus())
    val verificationStatus: StateFlow<MatrixVerificationStatus> = mutableVerificationStatus.asStateFlow()

    suspend fun login(homeserver: String, username: String, password: String): MatrixAccount =
        withContext(Dispatchers.IO) {
            require(username.isNotBlank()) { "Enter your Matrix ID or username." }
            require(password.isNotEmpty()) { "Enter your password." }
            val server = validateHomeserver(homeserver)
            dataDirectory.mkdirs()
            cacheDirectory.mkdirs()

            val newClient = buildClient(server)
            try {
                newClient.login(username.trim(), password, "DUO Tube", null)
                val session = newClient.session()
                sessionStore.save(session)
                startSync(newClient)
                client = newClient
                MatrixAccount(session.userId, session.homeserverUrl)
            } catch (error: Throwable) {
                runCatching { newClient.close() }
                throw error
            }
        }

    suspend fun restoreSession(): MatrixAccount? = withContext(Dispatchers.IO) {
        client?.let { active ->
            return@withContext MatrixAccount(active.userId(), active.homeserver())
        }
        val session = sessionStore.read() ?: return@withContext null
        dataDirectory.mkdirs()
        cacheDirectory.mkdirs()
        val restored = buildClient(session.homeserverUrl)
        try {
            restored.restoreSession(session)
            startSync(restored)
            client = restored
            MatrixAccount(session.userId, session.homeserverUrl)
        } catch (error: Throwable) {
            runCatching { restored.close() }
            throw error
        }
    }

    suspend fun joinRoom(roomIdOrAlias: String): MatrixRoomSummary = withContext(Dispatchers.IO) {
        val value = roomIdOrAlias.trim()
        require(value.isNotEmpty()) { "Enter a Matrix room ID or alias." }
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val joined = active.joinRoomByIdOrAlias(value, emptyList())
        try {
            MatrixRoomSummary(
                id = joined.id(),
                name = joined.displayName()?.takeIf(String::isNotBlank) ?: joined.id(),
                encrypted = joined.isEncrypted(),
            )
        } finally {
            runCatching { joined.close() }
        }
    }

    suspend fun rooms(): List<MatrixRoomSummary> = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        active.rooms().map { room ->
            try {
                MatrixRoomSummary(
                    id = room.id(),
                    name = room.displayName()?.takeIf(String::isNotBlank) ?: room.id(),
                    encrypted = room.isEncrypted(),
                )
            } finally {
                runCatching { room.close() }
            }
        }.sortedBy { it.name.lowercase() }
    }

    suspend fun openRoom(roomId: String): MatrixConversation = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val room = requireNotNull(active.getRoom(roomId)) { "This room is no longer available." }
        try {
            val timeline = room.timeline()
            val messages = MutableStateFlow<List<MatrixMessage>>(emptyList())
            val listener = object : TimelineListener {
                override fun onUpdate(diff: List<TimelineDiff>) {
                    diff.forEach { change ->
                        when (change) {
                            is TimelineDiff.Reset -> messages.value = change.values.mapNotNull(::toMessage)
                            is TimelineDiff.Append -> messages.value = messages.value + change.values.mapNotNull(::toMessage)
                            is TimelineDiff.PushBack -> messages.value = messages.value + listOfNotNull(toMessage(change.value))
                            is TimelineDiff.PushFront -> messages.value = listOfNotNull(toMessage(change.value)) + messages.value
                            is TimelineDiff.Clear -> messages.value = emptyList()
                            is TimelineDiff.PopFront -> messages.value = messages.value.drop(1)
                            is TimelineDiff.PopBack -> messages.value = messages.value.dropLast(1)
                            is TimelineDiff.Insert -> messages.value = messages.value.toMutableList().apply {
                                add(change.index.toInt().coerceIn(0, size), toMessage(change.value) ?: return@apply)
                            }
                            is TimelineDiff.Set -> messages.value = messages.value.toMutableList().apply {
                                val index = change.index.toInt()
                                if (index in indices) toMessage(change.value)?.let { set(index, it) }
                            }
                            is TimelineDiff.Remove -> messages.value = messages.value.toMutableList().apply {
                                val index = change.index.toInt()
                                if (index in indices) removeAt(index)
                            }
                            is TimelineDiff.Truncate -> messages.value = messages.value.take(change.length.toInt())
                        }
                        runCatching { change.destroy() }
                    }
                }
            }
            val handle = timeline.addListener(listener)
            runCatching { timeline.paginateBackwards(50u.toUShort()) }
            MatrixConversation(room, timeline, handle, messages)
        } catch (error: Throwable) {
            runCatching { room.close() }
            throw error
        }
    }

    suspend fun startDeviceVerification() = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        verificationController?.let { runCatching { it.close() } }
        val controller = active.getSessionVerificationController()
        controller.setDelegate(object : SessionVerificationControllerDelegate {
            override fun didReceiveVerificationRequest(details: SessionVerificationRequestDetails) {
                mutableVerificationStatus.value = MatrixVerificationStatus(
                    message = "Incoming verification request from ${details.senderProfile.displayName ?: details.senderProfile.userId}",
                    senderId = details.senderProfile.userId,
                    flowId = details.flowId,
                )
            }

            override fun didAcceptVerificationRequest() {
                mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                    message = "Request accepted. Start the SAS comparison."
                )
            }

            override fun didStartSasVerification() {
                mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                    message = "Compare the security code on both devices."
                )
            }

            override fun didReceiveVerificationData(data: SessionVerificationData) {
                val display = when (data) {
                    is SessionVerificationData.Emojis -> data.emojis.joinToString(" ") { it.symbol() }
                    is SessionVerificationData.Decimals -> data.values.joinToString(" ")
                }
                mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                    message = "Compare this code with the other device.",
                    sasDisplay = display,
                )
                runCatching { data.destroy() }
            }

            override fun didFail() {
                mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                    message = "Verification failed. Try again."
                )
            }

            override fun didCancel() {
                mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                    message = "Verification was cancelled.",
                    sasDisplay = null,
                )
            }

            override fun didFinish() {
                mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                    message = "Device verification completed.",
                    sasDisplay = null,
                )
            }
        })
        verificationController = controller
        mutableVerificationStatus.value = MatrixVerificationStatus("Sending verification request…")
        controller.requestDeviceVerification()
        mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
            message = "Verification request sent. Accept it on your other device."
        )
    }

    suspend fun acceptIncomingVerification() = withContext(Dispatchers.IO) {
        val controller = requireNotNull(verificationController) { "No verification request is active." }
        val status = mutableVerificationStatus.value
        val sender = requireNotNull(status.senderId) { "No incoming verification request is waiting." }
        val flow = requireNotNull(status.flowId) { "Verification request is missing its flow ID." }
        controller.acknowledgeVerificationRequest(sender, flow)
        controller.acceptVerificationRequest()
        controller.startSasVerification()
    }

    suspend fun startSasVerification() = withContext(Dispatchers.IO) {
        requireNotNull(verificationController) { "Start a verification request first." }
            .startSasVerification()
    }

    suspend fun approveVerification() = withContext(Dispatchers.IO) {
        requireNotNull(verificationController) { "No verification is active." }
            .approveVerification()
    }

    suspend fun cancelVerification() = withContext(Dispatchers.IO) {
        verificationController?.cancelVerification()
        mutableVerificationStatus.value = MatrixVerificationStatus("Verification cancelled.")
    }

    suspend fun recoveryState(): RecoveryState = withContext(Dispatchers.IO) {
        requireNotNull(client) { "Connect a Matrix account first." }.encryption().recoveryState()
    }

    suspend fun enableRecovery(): String = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val progressListener = object : EnableRecoveryProgressListener {
            override fun onUpdate(status: EnableRecoveryProgress) {
                // The SDK owns backup progress and recovery-key generation.
                // Never log or persist the returned recovery key.
            }
        }
        active.encryption().enableRecovery(
            waitForBackupsToUpload = true,
            key = null,
            progressListener = progressListener,
        )
    }

    suspend fun recoverFromKey(recoveryKey: String) = withContext(Dispatchers.IO) {
        require(recoveryKey.isNotBlank()) { "Enter your Matrix recovery key." }
        requireNotNull(client) { "Connect a Matrix account first." }
            .encryption()
            .recover(recoveryKey.trim())
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val activeSync = syncService
        val activeClient = client
        val activeVerification = verificationController
        syncService = null
        client = null
        verificationController = null
        mutableVerificationStatus.value = MatrixVerificationStatus()
        runCatching { activeVerification?.close() }
        if (activeSync != null) {
            runCatching { activeSync.stop() }
            runCatching { activeSync.close() }
        }
        if (activeClient != null) {
            runCatching { activeClient.logout() }
            runCatching { activeClient.close() }
        }
        sessionStore.clear()
        dataDirectory.deleteRecursively()
        cacheDirectory.deleteRecursively()
    }

    private suspend fun buildClient(homeserver: String): Client {
        val configured = ClientBuilder().use { it.homeserverUrl(homeserver) }
        val withPaths = configured.use { it.sessionPaths(dataDirectory.absolutePath, cacheDirectory.absolutePath) }
        val withBackups = withPaths.use { it.autoEnableBackups(true) }
        val withCrossSigning = withBackups.use { it.autoEnableCrossSigning(true) }
        val withBackPagination = withCrossSigning.use { it.enableAutomaticBackPagination(true) }
        return withBackPagination.use { it.build() }
    }

    private suspend fun startSync(active: Client) {
        val withSharePosition = active.syncService().use { it.withSharePos(true) }
        val offlineCapable = withSharePosition.use { it.withOfflineMode() }
        val service = offlineCapable.use { it.finish() }
        service.start()
        syncService = service
    }

    private fun validateHomeserver(value: String): String {
        val uri = Uri.parse(value.trim())
        require(uri.scheme == "https" && !uri.host.isNullOrBlank()) {
            "Use a valid HTTPS homeserver address, such as https://matrix.org."
        }
        return uri.toString().trimEnd('/')
    }

    private fun toMessage(item: TimelineItem): MatrixMessage? {
        val event = item.asEvent() ?: return null
        return try {
            val msgLike = event.content as? TimelineItemContent.MsgLike ?: return null
            val message = msgLike.content.kind as? MsgLikeKind.Message ?: return null
            MatrixMessage(event.sender, message.content.body, event.isOwn)
        } finally {
            runCatching { event.destroy() }
        }
    }
}

private class EncryptedMatrixSessionStore(context: Context) {
    private val preferences = context.getSharedPreferences("matrix_session_v1", Context.MODE_PRIVATE)
    private val keyAlias = "duo.matrix.session.aes.v1"

    fun save(session: Session) {
        val json = JSONObject()
            .put("accessToken", session.accessToken)
            .put("refreshToken", session.refreshToken)
            .put("userId", session.userId)
            .put("deviceId", session.deviceId)
            .put("homeserverUrl", session.homeserverUrl)
            .put("oauthData", session.oauthData)
            .put("slidingSyncVersion", session.slidingSyncVersion.name)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val payload = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(preferences.edit().putString("payload", "$iv.$payload").commit()) {
            "Could not save the encrypted Matrix session."
        }
    }

    fun read(): Session? {
        val stored = preferences.getString("payload", null) ?: return null
        val parts = stored.split('.', limit = 2)
        require(parts.size == 2) { "Stored Matrix session data is invalid." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)),
        )
        val json = JSONObject(String(Base64.decode(parts[1], Base64.NO_WRAP).let(cipher::doFinal), Charsets.UTF_8))
        return Session(
            accessToken = json.getString("accessToken"),
            refreshToken = json.optString("refreshToken").takeIf(String::isNotEmpty),
            userId = json.getString("userId"),
            deviceId = json.getString("deviceId"),
            homeserverUrl = json.getString("homeserverUrl"),
            oauthData = json.optString("oauthData").takeIf(String::isNotEmpty),
            slidingSyncVersion = SlidingSyncVersion.valueOf(json.getString("slidingSyncVersion")),
        )
    }

    fun clear() {
        preferences.edit().remove("payload").commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }
}
