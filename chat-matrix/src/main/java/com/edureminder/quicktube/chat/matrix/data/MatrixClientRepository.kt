package com.edureminder.quicktube.chat.matrix.data

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.edureminder.quicktube.chat.matrix.MatrixPlatformInit
import com.edureminder.quicktube.chat.matrix.push.MatrixFirebaseMessagingService
import com.edureminder.quicktube.chat.matrix.push.MatrixPushManager
import com.edureminder.quicktube.chat.matrix.rtc.MatrixRtcManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.ClientBuilder
import org.matrix.rustcomponents.sdk.DateDividerMode
import org.matrix.rustcomponents.sdk.EmbeddedEventDetails
import org.matrix.rustcomponents.sdk.EnableRecoveryProgress
import org.matrix.rustcomponents.sdk.EnableRecoveryProgressListener
import org.matrix.rustcomponents.sdk.EventOrTransactionId
import org.matrix.rustcomponents.sdk.EventSendState
import org.matrix.rustcomponents.sdk.EventTimelineItem
import org.matrix.rustcomponents.sdk.MediaSource
import org.matrix.rustcomponents.sdk.MessageType
import org.matrix.rustcomponents.sdk.MsgLikeKind
import org.matrix.rustcomponents.sdk.ProfileDetails
import org.matrix.rustcomponents.sdk.RecoveryState
import org.matrix.rustcomponents.sdk.Room
import org.matrix.rustcomponents.sdk.RoomList
import org.matrix.rustcomponents.sdk.RoomListDynamicEntriesController
import org.matrix.rustcomponents.sdk.RoomListEntriesDynamicFilterKind
import org.matrix.rustcomponents.sdk.RoomListEntriesListener
import org.matrix.rustcomponents.sdk.RoomListEntriesUpdate
import org.matrix.rustcomponents.sdk.RoomListEntriesWithDynamicAdaptersResult
import org.matrix.rustcomponents.sdk.RoomListLoadingState
import org.matrix.rustcomponents.sdk.RoomListLoadingStateListener
import org.matrix.rustcomponents.sdk.RoomListService
import org.matrix.rustcomponents.sdk.Session
import org.matrix.rustcomponents.sdk.SessionVerificationController
import org.matrix.rustcomponents.sdk.SessionVerificationControllerDelegate
import org.matrix.rustcomponents.sdk.SessionVerificationData
import org.matrix.rustcomponents.sdk.SessionVerificationRequestDetails
import org.matrix.rustcomponents.sdk.SlidingSyncVersion
import org.matrix.rustcomponents.sdk.SyncService
import org.matrix.rustcomponents.sdk.SyncServiceState
import org.matrix.rustcomponents.sdk.SyncServiceStateObserver
import org.matrix.rustcomponents.sdk.TaskHandle
import org.matrix.rustcomponents.sdk.Timeline
import org.matrix.rustcomponents.sdk.TimelineConfiguration
import org.matrix.rustcomponents.sdk.TimelineDiff
import org.matrix.rustcomponents.sdk.TimelineFilter
import org.matrix.rustcomponents.sdk.TimelineFocus
import org.matrix.rustcomponents.sdk.TimelineItem
import org.matrix.rustcomponents.sdk.TimelineItemContent
import org.matrix.rustcomponents.sdk.TimelineListener
import org.matrix.rustcomponents.sdk.UploadSource
import org.matrix.rustcomponents.sdk.VerificationState
import org.matrix.rustcomponents.sdk.messageEventContentFromMarkdown
import org.matrix.rustcomponents.sdk.use
import uniffi.matrix_sdk_ui.TimelineReadReceiptTracking
import java.io.File
import java.security.InvalidAlgorithmParameterException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Active room or thread timeline handle with index-aligned real-time diff updates. */
class MatrixConversation internal constructor(
    val roomId: String,
    val roomName: String,
    val isEncrypted: Boolean,
    val threadRootEventId: String?,
    private val room: Room,
    private val timeline: Timeline,
    private val listenerHandle: TaskHandle,
    private val mediaManager: MatrixMediaManager,
    private val mutableMessages: MutableStateFlow<List<MatrixMessage>>,
    private val mutableUploadProgress: MutableStateFlow<MatrixUploadProgress?>,
    private val onDownloadMedia: suspend (MatrixMediaInfo) -> File,
    private val onDownloadThumbnail: suspend (MediaSource) -> ByteArray?,
    private val onOpenThread: suspend (String) -> MatrixConversation,
    private val onDeclineCall: suspend (Room, String) -> Unit,
) {
    val messages: StateFlow<List<MatrixMessage>> = mutableMessages.asStateFlow()
    val uploadProgress: StateFlow<MatrixUploadProgress?> = mutableUploadProgress.asStateFlow()
    @Volatile private var closed = false

    suspend fun send(text: String, replyToEventId: String? = null) = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "Message cannot be empty." }
        val content = messageEventContentFromMarkdown(trimmed)
        try {
            if (!replyToEventId.isNullOrBlank()) {
                val handle = timeline.sendReply(content, replyToEventId)
                runCatching { handle.destroy() }
            } else {
                val handle = timeline.send(content)
                runCatching { handle.destroy() }
            }
        } finally {
            runCatching { content.destroy() }
        }
    }

    /** Stages and sends image, video, audio, or generic file attachments off the UI thread. */
    suspend fun sendAttachmentFromUri(
        uri: Uri,
        caption: String? = null,
        inReplyToEventId: String? = null,
    ) = withContext(Dispatchers.IO) {
        var prepared: PreparedAttachment? = null
        try {
            mutableUploadProgress.value = MatrixUploadProgress(
                filename = "Preparing attachment…",
                kind = MatrixMediaKind.FILE,
                statusText = "Preparing…",
            )
            prepared = mediaManager.prepareOutgoingAttachment(uri)
            mutableUploadProgress.value = MatrixUploadProgress(
                filename = prepared.displayName,
                kind = prepared.kind,
                statusText = "Uploading ${MatrixValidation.formatFileSize(prepared.sizeBytes)}…",
            )
            val params = mediaManager.buildUploadParameters(prepared, caption, inReplyToEventId)
            val handle = when (prepared.kind) {
                MatrixMediaKind.IMAGE -> timeline.sendImage(
                    params,
                    UploadSource.File(prepared.file.absolutePath),
                    mediaManager.buildImageInfo(prepared),
                )
                MatrixMediaKind.VIDEO -> timeline.sendVideo(
                    params,
                    UploadSource.File(prepared.file.absolutePath),
                    mediaManager.buildVideoInfo(prepared),
                )
                MatrixMediaKind.AUDIO -> timeline.sendAudio(
                    params,
                    mediaManager.buildAudioInfo(prepared),
                )
                MatrixMediaKind.FILE -> timeline.sendFile(
                    params,
                    mediaManager.buildFileInfo(prepared),
                )
            }
            try {
                handle.join()
            } finally {
                runCatching { handle.destroy() }
            }
        } finally {
            mutableUploadProgress.value = null
            mediaManager.deleteTempFile(prepared?.file)
        }
    }

    suspend fun toggleReaction(message: MatrixMessage, emoji: String): Boolean = withContext(Dispatchers.IO) {
        val key = MatrixValidation.validateReactionKey(emoji)
        val itemId = when {
            !message.eventId.isNullOrBlank() -> EventOrTransactionId.EventId(message.eventId)
            !message.transactionId.isNullOrBlank() -> EventOrTransactionId.TransactionId(message.transactionId)
            else -> throw IllegalStateException("This message cannot receive reactions yet.")
        }
        timeline.toggleReaction(itemId, key)
    }

    suspend fun loadMoreHistory(count: Int = 40) = withContext(Dispatchers.IO) {
        timeline.paginateBackwards(count.coerceIn(10, 100).toUShort())
    }

    suspend fun downloadMedia(media: MatrixMediaInfo): File = onDownloadMedia(media)

    suspend fun downloadThumbnail(source: MediaSource): ByteArray? = onDownloadThumbnail(source)

    suspend fun openThread(rootEventId: String): MatrixConversation {
        require(rootEventId.isNotBlank()) { "Cannot open thread without a root message." }
        return onOpenThread(rootEventId)
    }

    suspend fun declineCall(eventId: String) = onDeclineCall(room, eventId)

    fun close() {
        if (closed) return
        closed = true
        mutableUploadProgress.value = null
        runCatching { listenerHandle.destroy() }
        runCatching { timeline.close() }
        runCatching { room.close() }
    }
}

class MatrixClientRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataDirectory = File(appContext.filesDir, "matrix/session-data")
    private val cacheDirectory = File(appContext.cacheDir, "matrix/session-cache")
    private val sessionStore = EncryptedMatrixSessionStore(
        context = appContext,
        onCorruptedSessionCleared = { wipeSessionStorage() },
    )
    private val mediaManager = MatrixMediaManager(appContext)
    private val deviceApi = MatrixDeviceApi()
    val pushManager = MatrixPushManager(appContext)
    val rtcManager = MatrixRtcManager(appContext)

    private val sessionMutex = Mutex()
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val roomsRefreshRequests = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    @Volatile private var client: Client? = null
    @Volatile private var syncService: SyncService? = null
    @Volatile private var syncStateHandle: TaskHandle? = null
    @Volatile private var roomListService: RoomListService? = null
    @Volatile private var roomList: RoomList? = null
    @Volatile private var roomListLoadingHandle: TaskHandle? = null
    @Volatile private var roomListEntriesResult: RoomListEntriesWithDynamicAdaptersResult? = null
    @Volatile private var roomListEntriesHandle: TaskHandle? = null
    @Volatile private var roomListController: RoomListDynamicEntriesController? = null
    @Volatile private var activeSession: Session? = null
    @Volatile private var verificationController: SessionVerificationController? = null
    @Volatile private var activePushConfig: MatrixPushConfig = MatrixPushConfig()

    private val mutableVerificationStatus = MutableStateFlow(MatrixVerificationStatus())
    val verificationStatus: StateFlow<MatrixVerificationStatus> = mutableVerificationStatus.asStateFlow()

    private val mutableRoomsState = MutableStateFlow<List<MatrixRoomSummary>>(emptyList())
    val roomsState: StateFlow<List<MatrixRoomSummary>> = mutableRoomsState.asStateFlow()

    private val mutableSyncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = mutableSyncError.asStateFlow()

    val callState: StateFlow<MatrixCallState> = rtcManager.callState

    init {
        repoScope.launch {
            roomsRefreshRequests.collect {
                delay(200L)
                refreshRoomsSnapshot()
            }
        }
    }

    suspend fun login(homeserver: String, username: String, password: String): MatrixAccount =
        withContext(Dispatchers.IO) {
            val cleanUser = MatrixValidation.normalizeLoginUsername(username)
            require(cleanUser.isNotEmpty()) { "Enter your Matrix ID or username." }
            require(password.isNotEmpty()) { "Enter your password." }
            val inferred = MatrixValidation.inferHomeserverFromMatrixId(cleanUser)
            val effectiveHomeserver = if (
                inferred != null &&
                (homeserver.isBlank() || MatrixValidation.isMatrixOrgServer(homeserver))
            ) {
                inferred
            } else {
                homeserver
            }
            val server = MatrixValidation.validateHomeserver(effectiveHomeserver)

            sessionMutex.withLock {
                // Tear down any previous client and wipe stale/corrupted SQLite state before a fresh sign-in.
                resetClientStateLocked(clearStoredSession = false, wipeStorage = true)
                dataDirectory.mkdirs()
                cacheDirectory.mkdirs()

                val newClient = buildClient(server)
                var savedSession = false
                try {
                    val loginDetails = try {
                        newClient.homeserverLoginDetails()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    }
                    if (loginDetails != null) {
                        val supportsPassword = loginDetails.supportsPasswordLogin()
                        val supportsBrowser = loginDetails.supportsOauthLogin() || loginDetails.supportsSsoLogin()
                        runCatching { loginDetails.close() }
                        if (!supportsPassword && supportsBrowser) {
                            throw IllegalStateException(
                                "This homeserver requires browser (SSO/OAuth) sign-in instead of password login.",
                            )
                        }
                    }
                    newClient.login(cleanUser, password, "DUO Tube", null)
                    val session = newClient.session()
                    sessionStore.save(session)
                    savedSession = true
                    activeSession = session
                    client = newClient
                    startSync(newClient)
                    attachVerificationListener(newClient)
                    pushManager.ensureNotificationChannels()
                    val account = loadAccountSummary(newClient, session)
                    roomsRefreshRequests.tryEmit(Unit)
                    account
                } catch (ce: CancellationException) {
                    stopSyncAndObservers()
                    client = null
                    activeSession = null
                    verificationController = null
                    mutableRoomsState.value = emptyList()
                    mutableSyncError.value = null
                    mutableVerificationStatus.value = MatrixVerificationStatus()
                    if (savedSession) sessionStore.clear()
                    runCatching { newClient.close() }
                    throw ce
                } catch (error: Throwable) {
                    stopSyncAndObservers()
                    client = null
                    activeSession = null
                    verificationController = null
                    mutableRoomsState.value = emptyList()
                    mutableSyncError.value = null
                    mutableVerificationStatus.value = MatrixVerificationStatus()
                    if (savedSession) sessionStore.clear()
                    runCatching { newClient.close() }
                    throw IllegalStateException(
                        MatrixValidation.friendlyLoginError(error.message, server),
                    )
                }
            }
        }

    suspend fun restoreSession(): MatrixAccount? = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            client?.let { active ->
                val session = activeSession ?: sessionStore.read()
                return@withLock if (session != null) loadAccountSummary(active, session)
                else MatrixAccount(active.userId(), active.homeserver(), active.deviceId())
            }
            val session = sessionStore.read() ?: return@withLock null
            dataDirectory.mkdirs()
            cacheDirectory.mkdirs()
            val restored = buildClient(MatrixValidation.validateHomeserver(session.homeserverUrl))
            try {
                restored.restoreSession(session)
                activeSession = session
                client = restored
                startSync(restored)
                attachVerificationListener(restored)
                pushManager.ensureNotificationChannels()
                val account = loadAccountSummary(restored, session)
                roomsRefreshRequests.tryEmit(Unit)
                account
            } catch (ce: CancellationException) {
                stopSyncAndObservers()
                client = null
                activeSession = null
                verificationController = null
                mutableRoomsState.value = emptyList()
                mutableSyncError.value = null
                mutableVerificationStatus.value = MatrixVerificationStatus()
                runCatching { restored.close() }
                throw ce
            } catch (error: Throwable) {
                stopSyncAndObservers()
                client = null
                activeSession = null
                verificationController = null
                mutableRoomsState.value = emptyList()
                mutableSyncError.value = null
                mutableVerificationStatus.value = MatrixVerificationStatus()
                runCatching { restored.close() }
                throw IllegalStateException(
                    MatrixValidation.sanitizeErrorMessage(error.message, "Could not restore the Matrix session."),
                )
            }
        }
    }

    suspend fun joinRoom(roomIdOrAlias: String): MatrixRoomSummary = withContext(Dispatchers.IO) {
        val value = MatrixValidation.validateRoomIdOrAlias(roomIdOrAlias)
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val joined = active.joinRoomByIdOrAlias(value, emptyList())
        try {
            val summary = toRoomSummary(joined)
            roomsRefreshRequests.tryEmit(Unit)
            summary
        } finally {
            runCatching { joined.close() }
        }
    }

    suspend fun rooms(): List<MatrixRoomSummary> = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val list = readRooms(active)
        mutableRoomsState.value = list
        list
    }

    suspend fun openRoom(roomId: String, threadRootEventId: String? = null): MatrixConversation =
        withContext(Dispatchers.IO) {
            val active = requireNotNull(client) { "Connect a Matrix account first." }
            val myUserId = active.userId()
            val room = requireNotNull(active.getRoom(roomId)) { "This room is no longer available." }
            var timeline: Timeline? = null
            var handle: TaskHandle? = null
            try {
                val roomName = room.displayName()?.takeIf(String::isNotBlank) ?: room.id()
                val encrypted = runCatching { room.isEncrypted() }.getOrDefault(false)
                val openedTimeline = if (!threadRootEventId.isNullOrBlank()) {
                    val config = TimelineConfiguration(
                        focus = TimelineFocus.Thread(threadRootEventId),
                        filter = TimelineFilter.All,
                        internalIdPrefix = "thread-$threadRootEventId",
                        dateDividerMode = DateDividerMode.DAILY,
                        trackReadReceipts = TimelineReadReceiptTracking.DISABLED,
                        reportUtds = false,
                    )
                    room.timelineWithConfiguration(config)
                } else {
                    room.timeline()
                }
                timeline = openedTimeline

                val buffer = TimelineIndexBuffer<MatrixMessage>()
                val messages = MutableStateFlow<List<MatrixMessage>>(emptyList())
                val uploadProgress = MutableStateFlow<MatrixUploadProgress?>(null)

                val listener = object : TimelineListener {
                    override fun onUpdate(diff: List<TimelineDiff>) {
                        synchronized(buffer) {
                            diff.forEach { change ->
                                when (change) {
                                    is TimelineDiff.Reset -> buffer.reset(change.values.map { toMessage(it, myUserId) })
                                    is TimelineDiff.Append -> buffer.append(change.values.map { toMessage(it, myUserId) })
                                    is TimelineDiff.PushBack -> buffer.pushBack(toMessage(change.value, myUserId))
                                    is TimelineDiff.PushFront -> buffer.pushFront(toMessage(change.value, myUserId))
                                    is TimelineDiff.Clear -> buffer.clear()
                                    is TimelineDiff.PopFront -> buffer.popFront()
                                    is TimelineDiff.PopBack -> buffer.popBack()
                                    is TimelineDiff.Insert -> buffer.insert(change.index.toInt(), toMessage(change.value, myUserId))
                                    is TimelineDiff.Set -> buffer.set(change.index.toInt(), toMessage(change.value, myUserId))
                                    is TimelineDiff.Remove -> buffer.remove(change.index.toInt())
                                    is TimelineDiff.Truncate -> buffer.truncate(change.length.toInt())
                                }
                                runCatching { change.destroy() }
                            }
                            messages.value = buffer.visibleItems()
                        }
                    }
                }
                val listenerHandle = openedTimeline.addListener(listener)
                handle = listenerHandle
                runCatching { openedTimeline.paginateBackwards(50u.toUShort()) }

                MatrixConversation(
                    roomId = roomId,
                    roomName = roomName,
                    isEncrypted = encrypted,
                    threadRootEventId = threadRootEventId,
                    room = room,
                    timeline = openedTimeline,
                    listenerHandle = listenerHandle,
                    mediaManager = mediaManager,
                    mutableMessages = messages,
                    mutableUploadProgress = uploadProgress,
                    onDownloadMedia = { media -> mediaManager.downloadMedia(active, media) },
                    onDownloadThumbnail = { src -> mediaManager.downloadThumbnail(active, src) },
                    onOpenThread = { rootId -> openRoom(roomId, rootId) },
                    onDeclineCall = { r, eventId -> rtcManager.declineIncomingCall(r, eventId) },
                )
            } catch (ce: CancellationException) {
                runCatching { handle?.destroy() }
                runCatching { timeline?.close() }
                runCatching { room.close() }
                throw ce
            } catch (error: Throwable) {
                runCatching { handle?.destroy() }
                runCatching { timeline?.close() }
                runCatching { room.close() }
                throw IllegalStateException(
                    MatrixValidation.sanitizeErrorMessage(error.message, "Could not open this conversation."),
                )
            }
        }

    /** Attaches the verification delegate immediately so incoming requests are never missed. */
    private suspend fun attachVerificationListener(active: Client) {
        if (verificationController != null) return
        try {
            val controller = active.getSessionVerificationController()
            controller.setDelegate(object : SessionVerificationControllerDelegate {
                override fun didReceiveVerificationRequest(details: SessionVerificationRequestDetails) {
                    val senderLabel = details.senderProfile.displayName ?: details.senderProfile.userId
                    mutableVerificationStatus.value = MatrixVerificationStatus(
                        message = "Incoming verification request from $senderLabel",
                        senderId = details.senderProfile.userId,
                        flowId = details.flowId,
                        isActive = true,
                    )
                }

                override fun didAcceptVerificationRequest() {
                    mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                        message = "Request accepted. Start the SAS comparison.",
                        awaitingStartSas = true,
                        isActive = true,
                    )
                }

                override fun didStartSasVerification() {
                    mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                        message = "Compare the security code on both devices.",
                        awaitingStartSas = false,
                        isActive = true,
                    )
                }

                override fun didReceiveVerificationData(data: SessionVerificationData) {
                    val display = when (data) {
                        is SessionVerificationData.Emojis -> data.emojis.joinToString("  ") { "${it.symbol()} ${it.description()}" }
                        is SessionVerificationData.Decimals -> data.values.joinToString(" · ")
                    }
                    mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
                        message = "Compare this code on both devices. Confirm only if every item matches.",
                        sasDisplay = display,
                        awaitingStartSas = false,
                        isActive = true,
                    )
                    runCatching { data.destroy() }
                }

                override fun didFail() {
                    mutableVerificationStatus.value = MatrixVerificationStatus(
                        message = "Verification failed. Please try again.",
                    )
                }

                override fun didCancel() {
                    mutableVerificationStatus.value = MatrixVerificationStatus(
                        message = "Verification was cancelled.",
                    )
                }

                override fun didFinish() {
                    mutableVerificationStatus.value = MatrixVerificationStatus(
                        message = "Device verification completed.",
                        isFinished = true,
                    )
                }
            })
            verificationController = controller
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Non-fatal during initial sign-in; startDeviceVerification retries lazily.
        }
    }

    suspend fun startDeviceVerification() = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        attachVerificationListener(active)
        val controller = requireNotNull(verificationController) { "Verification controller is unavailable." }
        mutableVerificationStatus.value = MatrixVerificationStatus(
            message = "Sending verification request…",
            isActive = true,
        )
        controller.requestDeviceVerification()
        mutableVerificationStatus.value = mutableVerificationStatus.value.copy(
            message = "Verification request sent. Accept it on your other device.",
            isActive = true,
        )
    }

    suspend fun acceptIncomingVerification() = withContext(Dispatchers.IO) {
        val controller = requireNotNull(verificationController) { "No verification request is active." }
        val status = mutableVerificationStatus.value
        val sender = requireNotNull(status.senderId) { "No incoming verification request is waiting." }
        val flow = requireNotNull(status.flowId) { "Verification request is missing its flow ID." }
        controller.acknowledgeVerificationRequest(sender, flow)
        mutableVerificationStatus.value = status.copy(
            message = "Accepting verification request…",
            isActive = true,
        )
        controller.acceptVerificationRequest()
        // Do not call startSasVerification() immediately before acceptance propagates;
        // didAcceptVerificationRequest() sets awaitingStartSas = true so the user or delegate triggers it safely.
    }

    suspend fun declineIncomingVerification() = withContext(Dispatchers.IO) {
        verificationController?.let { runCatching { it.declineVerification() } }
        mutableVerificationStatus.value = MatrixVerificationStatus("Verification request declined.")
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
        verificationController?.let { runCatching { it.cancelVerification() } }
        mutableVerificationStatus.value = MatrixVerificationStatus("Verification cancelled.")
    }

    suspend fun recoveryState(): RecoveryState = withContext(Dispatchers.IO) {
        requireNotNull(client) { "Connect a Matrix account first." }.encryption().recoveryState()
    }

    suspend fun verificationState(): VerificationState = withContext(Dispatchers.IO) {
        requireNotNull(client) { "Connect a Matrix account first." }.encryption().verificationState()
    }

    suspend fun enableRecovery(): String = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val progressListener = object : EnableRecoveryProgressListener {
            override fun onUpdate(status: EnableRecoveryProgress) {
                // SDK manages backup progress; never log or persist the generated recovery key.
            }
        }
        active.encryption().enableRecovery(
            waitForBackupsToUpload = true,
            key = null,
            progressListener = progressListener,
        )
    }

    suspend fun recoverFromKey(recoveryKey: String) = withContext(Dispatchers.IO) {
        val trimmed = recoveryKey.trim()
        require(trimmed.isNotEmpty()) { "Enter your Matrix recovery key." }
        requireNotNull(client) { "Connect a Matrix account first." }
            .encryption()
            .recover(trimmed)
    }

    suspend fun listDevices(): List<MatrixDeviceInfo> = withContext(Dispatchers.IO) {
        val session = requireNotNull(activeSession ?: sessionStore.read()) { "Connect a Matrix account first." }
        deviceApi.listDevices(session.homeserverUrl, session.accessToken, session.deviceId)
    }

    suspend fun renameDevice(deviceId: String, newName: String) = withContext(Dispatchers.IO) {
        val session = requireNotNull(activeSession ?: sessionStore.read()) { "Connect a Matrix account first." }
        deviceApi.renameDevice(session.homeserverUrl, session.accessToken, deviceId, newName)
    }

    suspend fun deleteDevice(deviceId: String) = withContext(Dispatchers.IO) {
        val session = requireNotNull(activeSession ?: sessionStore.read()) { "Connect a Matrix account first." }
        require(deviceId != session.deviceId) { "Use Sign out to remove the current device." }
        deviceApi.deleteDevice(session.homeserverUrl, session.accessToken, deviceId)
    }

    suspend fun discoverRtcCapabilities(): MatrixRtcCapability = withContext(Dispatchers.IO) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        rtcManager.discoverCapabilities(active)
    }

    suspend fun prepareRoomCall(roomId: String, roomTitle: String = "", isVideo: Boolean) {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val room = findRoom(active, roomId)
            ?: throw IllegalStateException("Open the room before starting a call.")
        val displayTitle = roomTitle.ifBlank { runCatching { room.displayName() }.getOrNull().orEmpty().ifBlank { "Private Call" } }
        rtcManager.startOrJoinCall(
            client = active,
            room = room,
            roomId = roomId,
            roomTitle = displayTitle,
            isVideo = isVideo,
        )
    }

    fun pushStatus(): MatrixPushConfig = activePushConfig.copy(
        firebaseAvailable = pushManager.isFirebaseConfigured(),
    )

    suspend fun registerPushGateway(gatewayUrl: String, pushToken: String): Boolean {
        val active = requireNotNull(client) { "Connect a Matrix account first." }
        val config = MatrixPushConfig(
            pushGatewayUrl = gatewayUrl.trim(),
            pushKey = pushToken.trim(),
            firebaseAvailable = pushManager.isFirebaseConfigured(),
        )
        val ok = pushManager.registerHttpPusher(active, config)
        if (ok) activePushConfig = config.copy(registered = true)
        return ok
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            // Finish LiveKit teardown and send MSC3401 leave event while client and room DB are still open.
            runCatching { rtcManager.awaitEndOrDismissCall() }
            pushManager.clearDedupCache()

            val activeClient = client
            val pushCfg = activePushConfig
            if (activeClient != null && pushCfg.registered) {
                runCatching { pushManager.deleteHttpPusher(activeClient, pushCfg) }
            }

            activePushConfig = MatrixPushConfig()
            MatrixFirebaseMessagingService.clearStoredToken(appContext)
            resetClientStateLocked(clearStoredSession = true, wipeStorage = true, logoutRemote = true)
            mediaManager.clearAllCaches()
        }
    }

    private suspend fun resetClientStateLocked(
        clearStoredSession: Boolean,
        wipeStorage: Boolean,
        logoutRemote: Boolean = false,
    ) {
        val activeClient = client
        val activeVerification = verificationController
        client = null
        activeSession = null
        verificationController = null
        mutableVerificationStatus.value = MatrixVerificationStatus()
        mutableRoomsState.value = emptyList()
        mutableSyncError.value = null

        stopSyncAndObservers()
        runCatching { activeVerification?.close() }
        if (activeClient != null) {
            if (logoutRemote) {
                runCatching { activeClient.logout() }
            }
            runCatching { activeClient.close() }
        }
        if (clearStoredSession) {
            sessionStore.clear()
        }
        if (wipeStorage) {
            wipeSessionStorage()
        }
    }

    private suspend fun stopSyncAndObservers() {
        val stateHandle = syncStateHandle
        val loadingHandle = roomListLoadingHandle
        val entriesHandle = roomListEntriesHandle
        val entriesResult = roomListEntriesResult
        val controller = roomListController
        val list = roomList
        val listService = roomListService
        val activeSync = syncService

        syncStateHandle = null
        roomListLoadingHandle = null
        roomListEntriesHandle = null
        roomListEntriesResult = null
        roomListController = null
        roomList = null
        roomListService = null
        syncService = null

        runCatching { entriesHandle?.destroy() }
        runCatching { loadingHandle?.destroy() }
        runCatching { stateHandle?.destroy() }
        runCatching { controller?.close() }
        runCatching { entriesResult?.close() }
        runCatching { list?.close() }
        runCatching { listService?.close() }
        if (activeSync != null) {
            runCatching { activeSync.stop() }
            runCatching { activeSync.close() }
        }
    }

    private fun wipeSessionStorage() {
        runCatching { dataDirectory.deleteRecursively() }
        runCatching { cacheDirectory.deleteRecursively() }
    }

    private fun findRoom(active: Client, roomId: String): Room? {
        var matched: Room? = null
        for (room in active.rooms()) {
            if (matched == null && room.id() == roomId) {
                matched = room
            } else {
                runCatching { room.close() }
            }
        }
        return matched
    }

    private suspend fun readRooms(active: Client): List<MatrixRoomSummary> =
        active.rooms().map { room ->
            try {
                toRoomSummary(room)
            } finally {
                runCatching { room.close() }
            }
        }.sortedBy { it.name.lowercase() }

    private suspend fun refreshRoomsSnapshot() {
        val active = client ?: return
        try {
            val list = readRooms(active)
            if (client === active) {
                mutableRoomsState.value = list
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Transient snapshot failures during shutdown/sync reset are ignored; next sync event retries.
        }
    }

    private suspend fun buildClient(homeserver: String): Client {
        // Defensive guard in case a caller reaches buildClient outside Application.onCreate().
        MatrixPlatformInit.ensureInitialized(appContext)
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
        syncService = service
        syncStateHandle = service.state(object : SyncServiceStateObserver {
            override fun onUpdate(state: SyncServiceState) {
                when (state) {
                    SyncServiceState.RUNNING -> {
                        mutableSyncError.value = null
                        roomsRefreshRequests.tryEmit(Unit)
                    }
                    SyncServiceState.ERROR -> {
                        mutableSyncError.value = "Sync interrupted. Check your connection and try refreshing."
                    }
                    SyncServiceState.OFFLINE -> {
                        mutableSyncError.value = "Offline — waiting to reconnect."
                    }
                    SyncServiceState.IDLE,
                    SyncServiceState.TERMINATED,
                    -> Unit
                }
            }
        })
        service.start()

        try {
            val rls = service.roomListService()
            roomListService = rls
            val allRooms = rls.allRooms()
            roomList = allRooms
            val loadingResult = allRooms.loadingState(object : RoomListLoadingStateListener {
                override fun onUpdate(state: RoomListLoadingState) {
                    if (state is RoomListLoadingState.Loaded) {
                        roomsRefreshRequests.tryEmit(Unit)
                    }
                }
            })
            roomListLoadingHandle = loadingResult.stateStream
            val entriesResult = allRooms.entriesWithDynamicAdapters(
                pageSize = 200u,
                listener = object : RoomListEntriesListener {
                    override fun onUpdate(roomEntriesUpdate: List<RoomListEntriesUpdate>) {
                        roomEntriesUpdate.forEach { runCatching { it.destroy() } }
                        roomsRefreshRequests.tryEmit(Unit)
                    }
                },
            )
            roomListEntriesResult = entriesResult
            roomListEntriesHandle = entriesResult.entriesStream()
            val controller = entriesResult.controller()
            roomListController = controller
            controller.setFilter(RoomListEntriesDynamicFilterKind.All(emptyList()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Room list observers are best-effort; SyncServiceStateObserver still triggers refreshes.
        }
    }

    private suspend fun loadAccountSummary(active: Client, session: Session): MatrixAccount {
        val displayName = runCatching { active.displayName() }.getOrNull()
        val avatarUrl = runCatching { active.cachedAvatarUrl() }.getOrNull()
        return MatrixAccount(
            userId = session.userId,
            homeserver = session.homeserverUrl,
            deviceId = session.deviceId,
            displayName = displayName,
            avatarUrl = avatarUrl,
        )
    }

    private suspend fun toRoomSummary(room: Room): MatrixRoomSummary {
        val (hasCall, participants) = rtcManager.inspectRoomCall(room)
        return MatrixRoomSummary(
            id = room.id(),
            name = room.displayName()?.takeIf(String::isNotBlank) ?: room.id(),
            encrypted = runCatching { room.isEncrypted() }.getOrDefault(false),
            isDirect = runCatching { room.isDirect() }.getOrDefault(false),
            memberCount = runCatching { room.joinedMembersCount().toLong() }.getOrDefault(0L),
            hasActiveCall = hasCall,
            activeCallParticipants = participants,
        )
    }

    private fun toMessage(item: TimelineItem, myUserId: String): MatrixMessage? {
        val event: EventTimelineItem = item.asEvent() ?: return null
        return try {
            val content = event.content as? TimelineItemContent.MsgLike ?: return null
            val msgLike = content.content
            val idPair = extractEventIds(event.eventOrTransactionId)
            val senderName = when (val profile = event.senderProfile) {
                is ProfileDetails.Ready -> profile.displayName?.takeIf(String::isNotBlank) ?: event.sender
                else -> event.sender
            }
            val timestampMs = event.timestamp.toLong()
            val (sendStatus, sendError) = mapSendState(event.localSendState)
            val reactions = event.reactions.map { r ->
                val senders = r.senders.map { it.senderId }
                MatrixReaction(
                    key = r.key,
                    senderIds = senders,
                    reactedByMe = myUserId in senders,
                )
            }
            val replyRef = extractReplyRef(msgLike.inReplyTo)
            val threadSummary = msgLike.threadSummary
            val threadReplyCount = threadSummary?.let { runCatching { it.numReplies().toInt() }.getOrDefault(0) } ?: 0
            val threadPreview = threadSummary?.let { extractEmbeddedPreview(it.latestEvent()) }

            val baseId = idPair.first ?: idPair.second ?: "${event.sender}-$timestampMs"

            when (val kind = msgLike.kind) {
                is MsgLikeKind.Message -> {
                    val msg = kind.content
                    val media = extractMediaInfo(msg.msgType, msg.body)
                    MatrixMessage(
                        id = baseId,
                        eventId = idPair.first,
                        transactionId = idPair.second,
                        sender = event.sender,
                        senderDisplayName = senderName,
                        body = msg.body,
                        isOwn = event.isOwn,
                        timestampMs = timestampMs,
                        isEdited = msg.isEdited,
                        sendStatus = sendStatus,
                        sendError = sendError,
                        canBeRepliedTo = event.canBeRepliedTo && !idPair.first.isNullOrBlank(),
                        media = media,
                        reactions = reactions,
                        replyTo = replyRef,
                        threadRootId = msgLike.threadRoot,
                        threadReplyCount = threadReplyCount,
                        threadLatestPreview = threadPreview,
                    )
                }
                is MsgLikeKind.Redacted -> MatrixMessage(
                    id = baseId,
                    eventId = idPair.first,
                    transactionId = idPair.second,
                    sender = event.sender,
                    senderDisplayName = senderName,
                    body = "Message removed",
                    isOwn = event.isOwn,
                    timestampMs = timestampMs,
                    isRedacted = true,
                )
                is MsgLikeKind.UnableToDecrypt -> MatrixMessage(
                    id = baseId,
                    eventId = idPair.first,
                    transactionId = idPair.second,
                    sender = event.sender,
                    senderDisplayName = senderName,
                    body = "Unable to decrypt this message. Verify this device or restore your recovery key.",
                    isOwn = event.isOwn,
                    timestampMs = timestampMs,
                    isUndecryptable = true,
                )
                else -> null
            }
        } finally {
            runCatching { event.destroy() }
        }
    }

    private fun extractEventIds(id: EventOrTransactionId): Pair<String?, String?> = when (id) {
        is EventOrTransactionId.EventId -> id.eventId to null
        is EventOrTransactionId.TransactionId -> null to id.transactionId
    }

    private fun mapSendState(state: EventSendState?): Pair<MatrixSendStatus, String?> = when (state) {
        is EventSendState.NotSentYet -> MatrixSendStatus.SENDING to null
        is EventSendState.SendingFailed -> MatrixSendStatus.FAILED to "Failed to send"
        is EventSendState.Sent, null -> MatrixSendStatus.SENT to null
    }

    private fun extractMediaInfo(msgType: MessageType?, fallbackBody: String): MatrixMediaInfo? = when (msgType) {
        is MessageType.Image -> MatrixMediaInfo(
            kind = MatrixMediaKind.IMAGE,
            filename = MatrixValidation.sanitizeFilename(msgType.content.filename ?: fallbackBody, "image"),
            mimeType = MatrixValidation.normalizeMimeType(msgType.content.info?.mimetype ?: "image/*"),
            sizeBytes = msgType.content.info?.size?.toLong(),
            width = msgType.content.info?.width?.toInt(),
            height = msgType.content.info?.height?.toInt(),
            source = msgType.content.source,
            thumbnailSource = msgType.content.info?.thumbnailSource,
        )
        is MessageType.Video -> MatrixMediaInfo(
            kind = MatrixMediaKind.VIDEO,
            filename = MatrixValidation.sanitizeFilename(msgType.content.filename ?: fallbackBody, "video"),
            mimeType = MatrixValidation.normalizeMimeType(msgType.content.info?.mimetype ?: "video/mp4"),
            sizeBytes = msgType.content.info?.size?.toLong(),
            durationMs = msgType.content.info?.duration?.toMillis(),
            width = msgType.content.info?.width?.toInt(),
            height = msgType.content.info?.height?.toInt(),
            source = msgType.content.source,
            thumbnailSource = msgType.content.info?.thumbnailSource,
        )
        is MessageType.Audio -> MatrixMediaInfo(
            kind = MatrixMediaKind.AUDIO,
            filename = MatrixValidation.sanitizeFilename(msgType.content.filename ?: fallbackBody, "audio"),
            mimeType = MatrixValidation.normalizeMimeType(msgType.content.info?.mimetype ?: "audio/mpeg"),
            sizeBytes = msgType.content.info?.size?.toLong(),
            durationMs = msgType.content.info?.duration?.toMillis(),
            source = msgType.content.source,
        )
        is MessageType.File -> MatrixMediaInfo(
            kind = MatrixMediaKind.FILE,
            filename = MatrixValidation.sanitizeFilename(msgType.content.filename ?: fallbackBody, "file"),
            mimeType = MatrixValidation.normalizeMimeType(msgType.content.info?.mimetype ?: "application/octet-stream"),
            sizeBytes = msgType.content.info?.size?.toLong(),
            source = msgType.content.source,
        )
        else -> null
    }

    private fun extractReplyRef(inReplyTo: org.matrix.rustcomponents.sdk.InReplyToDetails?): MatrixReplyRef? {
        if (inReplyTo == null) return null
        val targetId = runCatching { inReplyTo.eventId() }.getOrNull() ?: return null
        val embedded = runCatching { inReplyTo.event() }.getOrNull()
        val preview = when (embedded) {
            is EmbeddedEventDetails.Ready -> {
                val sender = when (val p = embedded.senderProfile) {
                    is ProfileDetails.Ready -> p.displayName?.takeIf(String::isNotBlank) ?: embedded.sender
                    else -> embedded.sender
                }
                val text = ((embedded.content as? TimelineItemContent.MsgLike)?.content?.kind as? MsgLikeKind.Message)
                    ?.content?.body ?: "Message"
                return MatrixReplyRef(targetId, sender, text.take(120))
            }
            else -> "Replied message"
        }
        return MatrixReplyRef(targetId, "", preview)
    }

    private fun extractEmbeddedPreview(details: EmbeddedEventDetails?): String? = when (details) {
        is EmbeddedEventDetails.Ready -> {
            ((details.content as? TimelineItemContent.MsgLike)?.content?.kind as? MsgLikeKind.Message)
                ?.content?.body?.take(80)
        }
        else -> null
    }
}

private class EncryptedMatrixSessionStore(
    context: Context,
    private val onCorruptedSessionCleared: () -> Unit = {},
) {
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
        return try {
            val parts = stored.split('.', limit = 2)
            require(parts.size == 2) { "Invalid session payload." }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)),
            )
            val json = JSONObject(String(Base64.decode(parts[1], Base64.NO_WRAP).let(cipher::doFinal), Charsets.UTF_8))
            Session(
                accessToken = json.getString("accessToken"),
                refreshToken = json.optString("refreshToken").takeIf(String::isNotEmpty),
                userId = json.getString("userId"),
                deviceId = json.getString("deviceId"),
                homeserverUrl = json.getString("homeserverUrl"),
                oauthData = json.optString("oauthData").takeIf(String::isNotEmpty),
                slidingSyncVersion = SlidingSyncVersion.valueOf(json.getString("slidingSyncVersion")),
            )
        } catch (error: Exception) {
            if (isPermanentSessionCorruption(error)) {
                // Safely drop corrupted ciphertext and paired SQLite state so the user can sign in cleanly.
                clear()
                onCorruptedSessionCleared()
            }
            // Transient Keystore/provider errors leave stored credentials and DB intact for retry.
            null
        }
    }

    private fun isPermanentSessionCorruption(error: Throwable): Boolean = when (error) {
        is IllegalArgumentException,
        is JSONException,
        is AEADBadTagException,
        is BadPaddingException,
        is IllegalBlockSizeException,
        is UnrecoverableKeyException,
        is InvalidKeyException,
        is InvalidAlgorithmParameterException,
        -> true
        else -> false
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
