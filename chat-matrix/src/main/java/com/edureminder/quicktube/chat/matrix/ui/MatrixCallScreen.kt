package com.edureminder.quicktube.chat.matrix.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.edureminder.quicktube.chat.matrix.data.MatrixCallState
import com.edureminder.quicktube.chat.matrix.rtc.MatrixRtcSignaling
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room as LiveKitRoom
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay

/**
 * Full-screen Liquid Glass WebRTC voice & video call overlay backed by LiveKit + MatrixRTC.
 */
@Composable
internal fun MatrixCallOverlay(
    callState: MatrixCallState,
    liveKitRoom: LiveKitRoom?,
    localVideoTrack: LocalVideoTrack?,
    remoteVideoTracks: Map<String, VideoTrack>,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: () -> Unit,
    onRetry: (roomId: String, isVideo: Boolean) -> Unit,
) {
    val activeStartMs = (callState as? MatrixCallState.ActiveCall)?.startedAtMs ?: 0L
    var elapsedSeconds by remember(activeStartMs) { mutableLongStateOf(0L) }
    var confirmEndCall by remember { mutableStateOf(false) }

    BackHandler {
        when (callState) {
            is MatrixCallState.ActiveCall -> confirmEndCall = true
            is MatrixCallState.Connecting, is MatrixCallState.Error -> onEndCall()
            else -> Unit
        }
    }

    LaunchedEffect(activeStartMs) {
        if (activeStartMs <= 0L) return@LaunchedEffect
        while (true) {
            elapsedSeconds = ((System.currentTimeMillis() - activeStartMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF06090F), Color(0xFF0E1624), Color(0xFF05070C)),
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        when (callState) {
            is MatrixCallState.Connecting -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Badge(if (callState.isVideo) "Video Call" else "Voice Call", color = MaterialTheme.colorScheme.primary)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        PulsingAvatar(QtIcons.Person)
                        Text(
                            callState.roomTitle.ifBlank { "Private Call" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF5CE1E6))
                            Text(
                                "Connecting via MatrixRTC…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                    CallCircleButton(
                        icon = QtIcons.Close,
                        label = "Cancel",
                        container = Color(0xFFE53935),
                        content = Color.White,
                        onClick = onEndCall,
                    )
                }
            }

            is MatrixCallState.ActiveCall -> {
                val primaryRemoteTrack = remoteVideoTracks.values.firstOrNull()
                if (primaryRemoteTrack != null && liveKitRoom != null) {
                    LiveKitVideoSurface(
                        liveKitRoom = liveKitRoom,
                        track = primaryRemoteTrack,
                        mirror = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // Clean voice-call / waiting-for-peer backdrop
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        PulsingAvatar(if (callState.isVideo) QtIcons.Videocam else QtIcons.HeadsetMic)
                        Text(
                            callState.roomTitle.ifBlank { "Private Call" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(top = 20.dp),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            when {
                                callState.isReconnecting -> "Reconnecting…"
                                callState.participants.isEmpty() -> "Waiting for others to join…"
                                else -> callState.participants.joinToString(", ")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(top = 8.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Top status overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    GlassCard(intensity = QtGlassIntensity.REGULAR) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text(
                                callState.roomTitle.ifBlank { "Private Call" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                buildString {
                                    append(MatrixRtcSignaling.formatCallDuration(elapsedSeconds))
                                    append(" · ")
                                    append(if (callState.isReconnecting) "Reconnecting" else "LiveKit WebRTC")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF2FCB7A),
                            )
                        }
                    }
                    Badge(
                        if (callState.participants.isEmpty()) "1 in call" else "${callState.participants.size + 1} in call",
                        color = Color(0xFF2FCB7A),
                    )
                }

                // Floating self-camera PiP
                if (callState.isCameraEnabled && localVideoTrack != null && liveKitRoom != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 74.dp, end = 16.dp)
                            .size(width = 104.dp, height = 146.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                            .background(Color.Black),
                    ) {
                        LiveKitVideoSurface(
                            liveKitRoom = liveKitRoom,
                            track = localVideoTrack,
                            mirror = callState.isFrontCamera,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Bottom glass control dock
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    intensity = QtGlassIntensity.ELEVATED,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallCircleButton(
                            icon = if (callState.isMicMuted) QtIcons.PMute else QtIcons.Mic,
                            label = if (callState.isMicMuted) "Unmute" else "Mute",
                            container = if (callState.isMicMuted) Color.White else Color.White.copy(alpha = 0.16f),
                            content = if (callState.isMicMuted) Color.Black else Color.White,
                            onClick = onToggleMic,
                        )
                        CallCircleButton(
                            icon = QtIcons.Videocam,
                            label = if (callState.isCameraEnabled) "Cam off" else "Cam on",
                            container = if (callState.isCameraEnabled) Color(0xFF2FCB7A).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
                            content = Color.White,
                            onClick = onToggleCamera,
                        )
                        if (callState.isCameraEnabled) {
                            CallCircleButton(
                                icon = QtIcons.Refresh,
                                label = "Flip",
                                container = Color.White.copy(alpha = 0.16f),
                                content = Color.White,
                                onClick = onSwitchCamera,
                            )
                        }
                        CallCircleButton(
                            icon = if (callState.isSpeakerOn) QtIcons.VolumeUp else QtIcons.VolumeOff,
                            label = if (callState.isSpeakerOn) "Speaker" else "Earpiece",
                            container = if (callState.isSpeakerOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
                            content = Color.White,
                            onClick = onToggleSpeaker,
                        )
                        CallCircleButton(
                            icon = QtIcons.Close,
                            label = "End",
                            container = Color(0xFFE53935),
                            content = Color.White,
                            onClick = onEndCall,
                        )
                    }
                }
            }

            is MatrixCallState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.ELEVATED) {
                        Column(
                            Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Call unavailable", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                callState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.82f),
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(onClick = onEndCall) { Text("Close") }
                                Button(onClick = { onRetry(callState.roomId, callState.isVideo) }) { Text("Retry") }
                            }
                        }
                    }
                }
            }

            else -> Unit
        }
    }

    if (confirmEndCall && callState is MatrixCallState.ActiveCall) {
        AlertDialog(
            onDismissRequest = { confirmEndCall = false },
            title = { Text("End this call?") },
            text = { Text("You are currently in a call. Leaving will disconnect your microphone and camera.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEndCall = false
                        onEndCall()
                    },
                ) { Text("End call", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEndCall = false }) { Text("Stay") }
            },
        )
    }
}

@Composable
private fun LiveKitVideoSurface(
    liveKitRoom: LiveKitRoom,
    track: VideoTrack,
    mirror: Boolean,
    modifier: Modifier = Modifier,
) {
    key(liveKitRoom, track) {
        val rendererRef = remember { arrayOfNulls<TextureViewRenderer>(1) }

        DisposableEffect(Unit) {
            onDispose {
                rendererRef[0]?.let { view ->
                    runCatching { track.removeRenderer(view) }
                    runCatching { view.release() }
                }
                rendererRef[0] = null
            }
        }

        AndroidView(
            modifier = modifier,
            factory = { context ->
                TextureViewRenderer(context).also { view ->
                    rendererRef[0] = view
                    runCatching { liveKitRoom.initVideoRenderer(view) }
                    view.setMirror(mirror)
                    runCatching { track.addRenderer(view) }
                }
            },
            update = { view ->
                view.setMirror(mirror)
            },
        )
    }
}

@Composable
private fun PulsingAvatar(icon: ImageVector) {
    val transition = rememberInfiniteTransition(label = "callPulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulseScale",
    )
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(124.dp)
                .scale(pulse)
                .clip(CircleShape)
                .background(Color(0xFF5CE1E6).copy(alpha = 0.14f)),
        )
        Surface(
            modifier = Modifier.size(92.dp),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    label: String,
    container: Color,
    content: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(container)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size(24.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}
