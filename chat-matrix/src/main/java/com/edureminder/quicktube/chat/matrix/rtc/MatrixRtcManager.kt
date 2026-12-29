package com.edureminder.quicktube.chat.matrix.rtc

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.edureminder.quicktube.chat.matrix.data.MatrixCallState
import com.edureminder.quicktube.chat.matrix.data.MatrixRtcCapability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.Room
import org.matrix.rustcomponents.sdk.RtcTransport

/**
 * Genuine MatrixRTC capability inspection and call state scaffold backed by
 * `org.matrix.rustcomponents:sdk-android:26.11.17`.
 *
 * Does NOT fabricate fake voice/video media streams. Actual audio/video media transport
 * requires an external LiveKit SFU server, JWT auth service (MSC4195), homeserver `rtc_foci`,
 * and adding the `livekit-android` WebRTC dependency.
 */
class MatrixRtcManager(context: Context) {
    private val appContext = context.applicationContext
    private val mutableCallState = MutableStateFlow<MatrixCallState>(MatrixCallState.Idle)
    val callState: StateFlow<MatrixCallState> = mutableCallState.asStateFlow()

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Inspects the connected homeserver for MatrixRTC / LiveKit transport support via the SDK. */
    suspend fun discoverCapabilities(client: Client): MatrixRtcCapability = withContext(Dispatchers.IO) {
        val supported = runCatching { client.isLivekitRtcSupported() }.getOrDefault(false)
        val transports = runCatching { client.discoverRtcTransports() }.getOrNull().orEmpty()
        val livekit = transports.filterIsInstance<RtcTransport.LiveKit>().firstOrNull()
        val summary = when {
            livekit != null -> "Homeserver advertises LiveKit RTC transport (${if (supported) "token API supported" else "token API unavailable"})."
            transports.isNotEmpty() -> "Homeserver advertises ${transports.size} custom RTC transport(s)."
            supported -> "Homeserver supports LiveKit JWT API, but no rtc_foci transport was advertised."
            else -> "Homeserver does not advertise MatrixRTC / LiveKit calling support."
        }
        MatrixRtcCapability(
            livekitSupported = supported && livekit != null,
            transportSummary = summary,
            livekitUrl = livekit?.url,
            serviceUrl = livekit?.serviceUrl,
        )
    }

    /** Checks active room call membership reported by MatrixRTC state events. */
    fun inspectRoomCall(room: Room): Pair<Boolean, List<String>> = runCatching {
        room.hasActiveRoomCall() to room.activeRoomCallParticipants()
    }.getOrDefault(false to emptyList())

    /** Declines an incoming MatrixRTC call notification via the SDK. */
    suspend fun declineIncomingCall(room: Room, eventId: String) = withContext(Dispatchers.IO) {
        runCatching { room.declineCall(eventId) }
        mutableCallState.value = MatrixCallState.Ended("Call declined.")
    }

    /** Validates capabilities and permissions honestly before entering a call flow. */
    suspend fun prepareCall(client: Client, roomId: String, isVideo: Boolean): MatrixRtcCapability {
        mutableCallState.value = MatrixCallState.CheckingCapabilities(roomId)
        val capability = discoverCapabilities(client)
        if (!capability.livekitSupported) {
            mutableCallState.value = MatrixCallState.InfrastructureRequired(
                roomId = roomId,
                reason = "Voice/video media transport requires a configured LiveKit SFU server, homeserver rtc_foci, and the livekit-android SDK.",
            )
            return capability
        }
        if (!hasMicrophonePermission() || (isVideo && !hasCameraPermission())) {
            mutableCallState.value = MatrixCallState.InfrastructureRequired(
                roomId = roomId,
                reason = if (isVideo) "Microphone and camera permissions are required for video calls."
                else "Microphone permission is required for voice calls.",
            )
            return capability
        }
        mutableCallState.value = MatrixCallState.InfrastructureRequired(
            roomId = roomId,
            reason = "Homeserver advertises LiveKit (${capability.livekitUrl ?: "configured"}), but the livekit-android media dependency is intentionally not bundled yet to keep APK size minimal.",
        )
        return capability
    }

    fun endOrDismissCall() {
        mutableCallState.value = MatrixCallState.Idle
    }
}
