package com.edureminder.quicktube.chat.matrix.rtc

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.edureminder.quicktube.chat.matrix.data.MatrixCallState
import com.edureminder.quicktube.chat.matrix.data.MatrixRtcCapability
import com.edureminder.quicktube.chat.matrix.data.MatrixValidation
import io.livekit.android.LiveKit
import io.livekit.android.events.ParticipantEvent
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room as LiveKitRoom
import io.livekit.android.room.track.CameraPosition
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.Room as MatrixRoom
import org.matrix.rustcomponents.sdk.RtcTransport

/**
 * Genuine MatrixRTC + LiveKit WebRTC voice and video calling engine.
 *
 * Uses:
 * - Official Matrix SDK `discoverRtcTransports()` (with `.well-known` MSC4143 fallback for `matrix.org`).
 * - Official Matrix SDK `requestOpenidToken()` exchanged with `lk-jwt-service` (`/sfu/get`).
 * - Official `io.livekit:livekit-android` for real-time audio/video streaming over encrypted WSS/WebRTC.
 * - MSC3401 `org.matrix.msc3401.call.member` state events so Matrix/Element clients see call presence.
 */
class MatrixRtcManager(
    context: Context,
    private val signaling: MatrixRtcSignaling = MatrixRtcSignaling(),
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val mutableCallState = MutableStateFlow<MatrixCallState>(MatrixCallState.Idle)
    val callState: StateFlow<MatrixCallState> = mutableCallState.asStateFlow()

    private val mutableActiveLiveKitRoom = MutableStateFlow<LiveKitRoom?>(null)
    val activeLiveKitRoom: StateFlow<LiveKitRoom?> = mutableActiveLiveKitRoom.asStateFlow()

    private val mutableLocalVideoTrack = MutableStateFlow<LocalVideoTrack?>(null)
    val localVideoTrack: StateFlow<LocalVideoTrack?> = mutableLocalVideoTrack.asStateFlow()

    private val mutableRemoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<String, VideoTrack>> = mutableRemoteVideoTracks.asStateFlow()

    private val callMutex = Mutex()
    private var eventCollectorJob: Job? = null
    private var localParticipantEventJob: Job? = null
    private var activeMatrixRoom: MatrixRoom? = null
    private var activeMemberStateKey: String? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerphone: Boolean = false
    private var hasSavedAudioState: Boolean = false

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Inspects the connected homeserver for MatrixRTC / LiveKit transport support. */
    suspend fun discoverCapabilities(client: Client): MatrixRtcCapability = withContext(Dispatchers.IO) {
        val supported = runCatching { client.isLivekitRtcSupported() }.getOrDefault(false)
        val transports = runCatching { client.discoverRtcTransports() }.getOrNull().orEmpty()
        val livekit = transports.filterIsInstance<RtcTransport.LiveKit>().firstOrNull()
        val fallbackServiceUrl = if (livekit == null) {
            val serverName = runCatching { client.userIdServerName() }.getOrNull().orEmpty()
            if (serverName.isNotEmpty()) signaling.discoverWellKnownLiveKitServiceUrl(serverName) else null
        } else {
            null
        }
        val effectiveServiceUrl = livekit?.serviceUrl?.takeIf { it.isNotBlank() } ?: fallbackServiceUrl
        val summary = when {
            effectiveServiceUrl != null -> "LiveKit voice & video calling ready ($effectiveServiceUrl)."
            transports.isNotEmpty() -> "Homeserver advertises ${transports.size} custom RTC transport(s)."
            supported -> "Homeserver supports LiveKit JWT API, but no rtc_foci service URL was found."
            else -> "Homeserver does not advertise MatrixRTC / LiveKit calling support."
        }
        MatrixRtcCapability(
            livekitSupported = effectiveServiceUrl != null,
            transportSummary = summary,
            livekitUrl = livekit?.url,
            serviceUrl = effectiveServiceUrl,
        )
    }

    /** Checks active room call membership reported by MatrixRTC state events. */
    fun inspectRoomCall(room: MatrixRoom): Pair<Boolean, List<String>> = runCatching {
        room.hasActiveRoomCall() to room.activeRoomCallParticipants()
    }.getOrDefault(false to emptyList())

    /** Declines an incoming MatrixRTC call notification via the SDK. */
    suspend fun declineIncomingCall(room: MatrixRoom, eventId: String) = withContext(Dispatchers.IO) {
        runCatching { room.declineCall(eventId) }
        mutableCallState.value = MatrixCallState.Ended("Call declined.")
    }

    /**
     * Starts or joins a genuine LiveKit voice or video call for [room].
     * Automatically cleans up any previous call before connecting.
     */
    suspend fun startOrJoinCall(
        client: Client,
        room: MatrixRoom,
        roomId: String,
        roomTitle: String,
        isVideo: Boolean,
    ) {
        if (!hasMicrophonePermission()) {
            runCatching { room.close() }
            mutableCallState.value = MatrixCallState.Error(
                roomId = roomId,
                isVideo = isVideo,
                message = "Allow microphone permission to place voice or video calls.",
            )
            return
        }
        if (isVideo && !hasCameraPermission()) {
            runCatching { room.close() }
            mutableCallState.value = MatrixCallState.Error(
                roomId = roomId,
                isVideo = isVideo,
                message = "Allow camera permission to place video calls.",
            )
            return
        }

        callMutex.withLock {
            releaseLiveKitAndAudioLocked(sendLeaveEvent = true)
            activeMatrixRoom = room
            activeMemberStateKey = null
            mutableCallState.value = MatrixCallState.Connecting(
                roomId = roomId,
                roomTitle = roomTitle,
                isVideo = isVideo,
            )

            try {
                val capability = discoverCapabilities(client)
                val serviceUrl = capability.serviceUrl
                    ?: throw IllegalStateException("This Matrix homeserver does not provide a LiveKit calling service.")

                val (userId, deviceId, openIdToken) = withContext(Dispatchers.IO) {
                    Triple(client.userId(), client.deviceId(), client.requestOpenidToken())
                }

                val credentials = signaling.requestLiveKitCredentials(
                    serviceUrl = serviceUrl,
                    roomId = roomId,
                    deviceId = deviceId,
                    openIdAccessToken = openIdToken.accessToken,
                    openIdTokenType = openIdToken.tokenType,
                    matrixServerName = openIdToken.matrixServerName,
                    expiresInSeconds = openIdToken.expiresInSeconds.toLong(),
                )

                // Best-effort MatrixRTC room membership announcement so other clients see the call.
                val stateKey = "_${userId}_$deviceId"
                activeMemberStateKey = stateKey
                withContext(Dispatchers.IO) {
                    runCatching {
                        val memberJson = MatrixRtcSignaling.buildCallMemberStateJson(
                            deviceId = deviceId,
                            serviceUrl = serviceUrl,
                        )
                        room.sendStateEventRaw(
                            MatrixRtcSignaling.EVENT_CALL_MEMBER,
                            stateKey,
                            memberJson,
                            null,
                        )
                    }
                }

                val liveKitRoom = LiveKit.create(appContext)
                mutableActiveLiveKitRoom.value = liveKitRoom
                observeRoomEvents(liveKitRoom, roomId, roomTitle, isVideo)

                configureAudioForCall(speakerOn = isVideo)
                liveKitRoom.connect(url = credentials.url, token = credentials.jwt)

                val localParticipant = liveKitRoom.localParticipant
                localParticipant.setMicrophoneEnabled(true)
                if (isVideo) {
                    localParticipant.setCameraEnabled(true)
                    val localTrack = localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack
                    mutableLocalVideoTrack.value = localTrack
                }

                val remoteTracks = collectRemoteVideoTracks(liveKitRoom)
                mutableRemoteVideoTracks.value = remoteTracks
                mutableCallState.value = MatrixCallState.ActiveCall(
                    roomId = roomId,
                    isVideo = isVideo,
                    participants = buildParticipantList(liveKitRoom),
                    roomTitle = roomTitle,
                    isMicMuted = false,
                    isCameraEnabled = isVideo,
                    isSpeakerOn = isVideo,
                    isFrontCamera = true,
                    isReconnecting = false,
                    startedAtMs = System.currentTimeMillis(),
                )
            } catch (ce: CancellationException) {
                releaseLiveKitAndAudioLocked(sendLeaveEvent = true)
                mutableCallState.value = MatrixCallState.Idle
                throw ce
            } catch (failure: Exception) {
                releaseLiveKitAndAudioLocked(sendLeaveEvent = true)
                mutableCallState.value = MatrixCallState.Error(
                    roomId = roomId,
                    isVideo = isVideo,
                    message = MatrixValidation.sanitizeErrorMessage(
                        failure.message,
                        "Could not connect the call. Check your connection and try again.",
                    ),
                )
            }
        }
    }

    /** Toggles the local microphone mute state on the live WebRTC stream. */
    fun toggleMic() {
        val lkRoom = mutableActiveLiveKitRoom.value ?: return
        val current = mutableCallState.value as? MatrixCallState.ActiveCall ?: return
        val targetRoomId = current.roomId
        val nextMuted = !current.isMicMuted
        scope.launch {
            runCatching { lkRoom.localParticipant.setMicrophoneEnabled(!nextMuted) }
                .onSuccess {
                    if (lkRoom !== mutableActiveLiveKitRoom.value) return@onSuccess
                    mutableCallState.update { state ->
                        if (state is MatrixCallState.ActiveCall && state.roomId == targetRoomId) {
                            state.copy(isMicMuted = nextMuted)
                        } else {
                            state
                        }
                    }
                }
        }
    }

    /** Enables or disables the local camera stream on the live WebRTC call. */
    fun toggleCamera() {
        val lkRoom = mutableActiveLiveKitRoom.value ?: return
        val current = mutableCallState.value as? MatrixCallState.ActiveCall ?: return
        if (!hasCameraPermission() && !current.isCameraEnabled) return
        val targetRoomId = current.roomId
        val nextEnabled = !current.isCameraEnabled
        scope.launch {
            runCatching { lkRoom.localParticipant.setCameraEnabled(nextEnabled) }
                .onSuccess {
                    if (lkRoom !== mutableActiveLiveKitRoom.value) return@onSuccess
                    val localTrack = if (nextEnabled) {
                        lkRoom.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack
                    } else {
                        null
                    }
                    mutableLocalVideoTrack.value = localTrack
                    mutableCallState.update { state ->
                        if (state is MatrixCallState.ActiveCall && state.roomId == targetRoomId) {
                            state.copy(isCameraEnabled = nextEnabled)
                        } else {
                            state
                        }
                    }
                }
        }
    }

    /** Switches between front and rear cameras while video is active. */
    fun switchCamera() {
        val current = mutableCallState.value as? MatrixCallState.ActiveCall ?: return
        val localTrack = mutableLocalVideoTrack.value ?: return
        val targetRoomId = current.roomId
        val nextFront = !current.isFrontCamera
        val target = if (nextFront) CameraPosition.FRONT else CameraPosition.BACK
        runCatching { localTrack.switchCamera(position = target) }
            .onSuccess {
                mutableCallState.update { state ->
                    if (state is MatrixCallState.ActiveCall && state.roomId == targetRoomId) {
                        state.copy(isFrontCamera = nextFront)
                    } else {
                        state
                    }
                }
            }
    }

    /** Toggles audio routing between speakerphone and earpiece. */
    fun toggleSpeaker() {
        val current = mutableCallState.value as? MatrixCallState.ActiveCall ?: return
        val targetRoomId = current.roomId
        val nextSpeaker = !current.isSpeakerOn
        applySpeakerRouting(nextSpeaker)
        mutableCallState.update { state ->
            if (state is MatrixCallState.ActiveCall && state.roomId == targetRoomId) {
                state.copy(isSpeakerOn = nextSpeaker)
            } else {
                state
            }
        }
    }

    /** Ends the active call, releases camera/mic/audio routing, and leaves the MatrixRTC state event. */
    fun endCall(
        sendLeaveEvent: Boolean = true,
        finalState: MatrixCallState? = MatrixCallState.Idle,
    ) {
        scope.launch {
            callMutex.withLock {
                releaseLiveKitAndAudioLocked(sendLeaveEvent = sendLeaveEvent)
                if (finalState != null) {
                    mutableCallState.value = finalState
                }
            }
        }
    }

    fun endOrDismissCall() {
        endCall(sendLeaveEvent = true, finalState = MatrixCallState.Idle)
    }

    /** Suspends until LiveKit, audio routing, and the MatrixRTC leave event finish tearing down. */
    suspend fun awaitEndOrDismissCall() {
        callMutex.withLock {
            releaseLiveKitAndAudioLocked(sendLeaveEvent = true)
            mutableCallState.value = MatrixCallState.Idle
        }
    }

    private fun observeRoomEvents(
        lkRoom: LiveKitRoom,
        roomId: String,
        roomTitle: String,
        isVideo: Boolean,
    ) {
        eventCollectorJob?.cancel()
        localParticipantEventJob?.cancel()
        localParticipantEventJob = scope.launch {
            lkRoom.localParticipant.events.collect { event ->
                if (lkRoom !== mutableActiveLiveKitRoom.value) return@collect
                when (event) {
                    is ParticipantEvent.LocalTrackPublished,
                    is ParticipantEvent.LocalTrackUnpublished -> {
                        val localTrack = lkRoom.localParticipant
                            .getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack
                        mutableLocalVideoTrack.value = localTrack
                    }
                    else -> Unit
                }
            }
        }
        eventCollectorJob = scope.launch {
            lkRoom.events.collect { event ->
                if (lkRoom !== mutableActiveLiveKitRoom.value) return@collect
                when (event) {
                    is RoomEvent.Connected -> {
                        mutableCallState.update { state ->
                            if (state is MatrixCallState.ActiveCall && state.roomId == roomId) {
                                state.copy(
                                    isReconnecting = false,
                                    participants = buildParticipantList(lkRoom),
                                )
                            } else {
                                state
                            }
                        }
                    }
                    is RoomEvent.Reconnecting -> {
                        mutableCallState.update { state ->
                            if (state is MatrixCallState.ActiveCall && state.roomId == roomId) {
                                state.copy(isReconnecting = true)
                            } else {
                                state
                            }
                        }
                    }
                    is RoomEvent.Reconnected -> {
                        mutableCallState.update { state ->
                            if (state is MatrixCallState.ActiveCall && state.roomId == roomId) {
                                state.copy(
                                    isReconnecting = false,
                                    participants = buildParticipantList(lkRoom),
                                )
                            } else {
                                state
                            }
                        }
                    }
                    is RoomEvent.ParticipantConnected,
                    is RoomEvent.ParticipantDisconnected -> {
                        mutableRemoteVideoTracks.value = collectRemoteVideoTracks(lkRoom)
                        mutableCallState.update { state ->
                            if (state is MatrixCallState.ActiveCall && state.roomId == roomId) {
                                state.copy(participants = buildParticipantList(lkRoom))
                            } else {
                                state
                            }
                        }
                    }
                    is RoomEvent.TrackPublished -> {
                        if (event.participant === lkRoom.localParticipant) {
                            mutableLocalVideoTrack.value = lkRoom.localParticipant
                                .getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack
                        }
                    }
                    is RoomEvent.TrackUnpublished -> {
                        if (event.participant === lkRoom.localParticipant) {
                            mutableLocalVideoTrack.value = lkRoom.localParticipant
                                .getTrackPublication(Track.Source.CAMERA)?.track as? LocalVideoTrack
                        }
                    }
                    is RoomEvent.TrackSubscribed,
                    is RoomEvent.TrackUnsubscribed -> {
                        mutableRemoteVideoTracks.value = collectRemoteVideoTracks(lkRoom)
                        mutableCallState.update { state ->
                            if (state is MatrixCallState.ActiveCall && state.roomId == roomId) {
                                state.copy(participants = buildParticipantList(lkRoom))
                            } else {
                                state
                            }
                        }
                    }
                    is RoomEvent.Disconnected -> {
                        if (lkRoom !== mutableActiveLiveKitRoom.value) return@collect
                        val reasonText = if (event.error != null) "Call disconnected." else "Call ended."
                        callMutex.withLock {
                            if (lkRoom !== mutableActiveLiveKitRoom.value) return@withLock
                            releaseLiveKitAndAudioLocked(sendLeaveEvent = true)
                            mutableCallState.value = MatrixCallState.Ended(reasonText)
                        }
                    }
                    is RoomEvent.FailedToConnect -> {
                        if (lkRoom !== mutableActiveLiveKitRoom.value) return@collect
                        callMutex.withLock {
                            if (lkRoom !== mutableActiveLiveKitRoom.value) return@withLock
                            releaseLiveKitAndAudioLocked(sendLeaveEvent = true)
                            mutableCallState.value = MatrixCallState.Error(
                                roomId = roomId,
                                isVideo = isVideo,
                                message = MatrixValidation.sanitizeErrorMessage(
                                    event.error.message,
                                    "Could not connect to $roomTitle.",
                                ),
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun buildParticipantList(lkRoom: LiveKitRoom): List<String> =
        lkRoom.remoteParticipants.values.map { participant ->
            participant.name?.takeIf { it.isNotBlank() }
                ?: participant.identity?.value?.takeIf { it.isNotBlank() }
                ?: "Participant"
        }

    private fun collectRemoteVideoTracks(lkRoom: LiveKitRoom): Map<String, VideoTrack> = buildMap {
        lkRoom.remoteParticipants.values.forEach { participant ->
            val key = participant.identity?.value ?: participant.sid?.value ?: return@forEach
            val videoTrack = (participant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack)
                ?: (participant.getTrackPublication(Track.Source.SCREEN_SHARE)?.track as? VideoTrack)
            if (videoTrack != null) put(key, videoTrack)
        }
    }

    private suspend fun releaseLiveKitAndAudioLocked(sendLeaveEvent: Boolean) {
        val myJob = currentCoroutineContext()[Job]
        val roomJob = eventCollectorJob
        val localJob = localParticipantEventJob
        eventCollectorJob = null
        localParticipantEventJob = null
        if (roomJob != null && roomJob !== myJob) roomJob.cancel()
        if (localJob != null && localJob !== myJob) localJob.cancel()

        val lkRoom = mutableActiveLiveKitRoom.value
        mutableActiveLiveKitRoom.value = null
        mutableLocalVideoTrack.value = null
        mutableRemoteVideoTracks.value = emptyMap()

        if (lkRoom != null) {
            runCatching { lkRoom.localParticipant.setCameraEnabled(false) }
            runCatching { lkRoom.localParticipant.setMicrophoneEnabled(false) }
            runCatching { lkRoom.disconnect() }
            runCatching { lkRoom.release() }
        }

        restoreAudioState()

        val matrixRoom = activeMatrixRoom
        val stateKey = activeMemberStateKey
        activeMatrixRoom = null
        activeMemberStateKey = null
        if (matrixRoom != null) {
            try {
                if (sendLeaveEvent && !stateKey.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            matrixRoom.sendStateEventRaw(
                                MatrixRtcSignaling.EVENT_CALL_MEMBER,
                                stateKey,
                                MatrixRtcSignaling.buildCallLeaveStateJson(),
                                null,
                            )
                        }
                    }
                }
            } finally {
                runCatching { matrixRoom.close() }
            }
        }
    }

    private fun configureAudioForCall(speakerOn: Boolean) {
        val manager = audioManager ?: return
        if (!hasSavedAudioState) {
            previousAudioMode = manager.mode
            @Suppress("DEPRECATION")
            previousSpeakerphone = manager.isSpeakerphoneOn
            hasSavedAudioState = true
        }
        runCatching { manager.mode = AudioManager.MODE_IN_COMMUNICATION }
        applySpeakerRouting(speakerOn)
    }

    private fun applySpeakerRouting(speakerOn: Boolean) {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (speakerOn) {
                    val speaker = manager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) manager.setCommunicationDevice(speaker)
                } else {
                    val earpiece = manager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                    if (earpiece != null) manager.setCommunicationDevice(earpiece)
                    else manager.clearCommunicationDevice()
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.isSpeakerphoneOn = speakerOn }
        }
    }

    private fun restoreAudioState() {
        if (!hasSavedAudioState) return
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { manager.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.isSpeakerphoneOn = previousSpeakerphone }
        }
        runCatching { manager.mode = previousAudioMode }
        hasSavedAudioState = false
    }
}
