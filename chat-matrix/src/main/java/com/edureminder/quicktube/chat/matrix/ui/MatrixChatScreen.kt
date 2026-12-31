package com.edureminder.quicktube.chat.matrix.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.chat.matrix.data.MatrixAccount
import com.edureminder.quicktube.chat.matrix.data.MatrixCallState
import com.edureminder.quicktube.chat.matrix.data.MatrixClientRepository
import com.edureminder.quicktube.chat.matrix.data.MatrixConversation
import com.edureminder.quicktube.chat.matrix.data.MatrixMediaDownloadState
import com.edureminder.quicktube.chat.matrix.data.MatrixMessage
import com.edureminder.quicktube.chat.matrix.data.MatrixModelHelpers
import com.edureminder.quicktube.chat.matrix.data.MatrixReaction
import com.edureminder.quicktube.chat.matrix.data.MatrixSendStatus
import com.edureminder.quicktube.chat.matrix.data.MatrixUploadProgress
import com.edureminder.quicktube.chat.matrix.data.MatrixValidation
import com.edureminder.quicktube.chat.matrix.data.MatrixVerificationStatus
import com.edureminder.quicktube.chat.matrix.security.enableChatWindowProtection
import com.edureminder.quicktube.chat.matrix.security.restoreChatWindowProtection
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val SendIcon: ImageVector by lazy {
    ImageVector.Builder("Send", 24.dp, 24.dp, 960f, 960f)
        .addGroup(translationY = 960f)
        .addPath(
            PathParser()
                .parsePathString("M120-160v-640l760 320-760 320Zm80-120 474-200-474-200v140l240 60-240 60v140Zm0 0v-400 400Z")
                .toNodes(),
            fill = SolidColor(Color.Black),
        )
        .clearGroup()
        .build()
}

@Composable
fun MatrixChatScreen(
    onBack: () -> Unit,
    initialRoomId: String? = null,
) {
    val repository: MatrixClientRepository = koinInject()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Apply FLAG_SECURE while Private Chat is visible and restore previous window state on exit.
    DisposableEffect(context) {
        val activity = context.findActivity()
        val wasSecure = activity?.enableChatWindowProtection() ?: false
        onDispose { activity?.restoreChatWindowProtection(wasSecure) }
    }

    var homeserver by remember { mutableStateOf("https://matrix.org") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<MatrixAccount?>(null) }
    val rooms by repository.roomsState.collectAsStateWithLifecycle()
    val syncError by repository.syncError.collectAsStateWithLifecycle()
    var roomSearch by remember { mutableStateOf("") }
    var joinRoomInput by remember { mutableStateOf("") }
    var joinError by remember { mutableStateOf<String?>(null) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showAccountDevices by remember { mutableStateOf(false) }
    var openedInitialRoomId by remember(initialRoomId) { mutableStateOf<String?>(null) }

    var conversation by remember { mutableStateOf<MatrixConversation?>(null) }
    var threadConversation by remember { mutableStateOf<MatrixConversation?>(null) }
    var messages by remember { mutableStateOf<List<MatrixMessage>>(emptyList()) }
    var uploadProgress by remember { mutableStateOf<MatrixUploadProgress?>(null) }

    var verificationStatus by remember { mutableStateOf(MatrixVerificationStatus()) }
    var callState by remember { mutableStateOf<MatrixCallState>(MatrixCallState.Idle) }
    var liveKitRoom by remember { mutableStateOf<io.livekit.android.room.Room?>(null) }
    var localVideoTrack by remember { mutableStateOf<io.livekit.android.room.track.LocalVideoTrack?>(null) }
    var remoteVideoTracks by remember { mutableStateOf<Map<String, io.livekit.android.room.track.VideoTrack>>(emptyMap()) }
    var pendingCall by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<MatrixMessage?>(null) }
    var actionTarget by remember { mutableStateOf<MatrixMessage?>(null) }
    var inspectReaction by remember { mutableStateOf<MatrixReaction?>(null) }
    val downloadStates = remember { mutableStateMapOf<String, MatrixMediaDownloadState>() }

    val activeConversation = threadConversation ?: conversation

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val req = pendingCall ?: return@rememberLauncherForActivityResult
        pendingCall = null
        val (targetRoomId, targetTitle, isVideo) = req
        val micOk = grants[Manifest.permission.RECORD_AUDIO] == true || repository.rtcManager.hasMicrophonePermission()
        val camOk = !isVideo || grants[Manifest.permission.CAMERA] == true || repository.rtcManager.hasCameraPermission()
        if (micOk && camOk) {
            if (callState is MatrixCallState.ActiveCall && (callState as MatrixCallState.ActiveCall).roomId == targetRoomId) {
                repository.rtcManager.toggleCamera()
            } else {
                scope.launch {
                    try {
                        repository.prepareRoomCall(targetRoomId, roomTitle = targetTitle, isVideo = isVideo)
                    } catch (f: Exception) {
                        error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not start the call.")
                    }
                }
            }
        } else {
            error = if (isVideo) "Allow microphone and camera permissions for video calls."
            else "Allow microphone permission for voice calls."
        }
    }

    fun launchRoomCall(roomId: String, roomTitle: String, isVideo: Boolean) {
        val missing = buildList {
            if (!repository.rtcManager.hasMicrophonePermission()) add(Manifest.permission.RECORD_AUDIO)
            if (isVideo && !repository.rtcManager.hasCameraPermission()) add(Manifest.permission.CAMERA)
        }
        if (missing.isEmpty()) {
            scope.launch {
                try {
                    repository.prepareRoomCall(roomId, roomTitle = roomTitle, isVideo = isVideo)
                } catch (f: Exception) {
                    error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not start the call.")
                }
            }
        } else {
            pendingCall = Triple(roomId, roomTitle, isVideo)
            callPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null && activeConversation != null) {
            val replyId = replyTarget?.eventId
            scope.launch {
                error = null
                try {
                    activeConversation.sendAttachmentFromUri(uri, inReplyToEventId = replyId)
                    replyTarget = null
                } catch (failure: Exception) {
                    error = MatrixValidation.sanitizeErrorMessage(failure.message, "Attachment could not be sent.")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        busy = true
        try {
            account = repository.restoreSession()
            if (account != null) {
                runCatching { repository.rooms() }
                if (!initialRoomId.isNullOrBlank()) {
                    val opened = runCatching { repository.openRoom(initialRoomId) }.getOrNull()
                    if (opened != null) {
                        conversation = opened
                        openedInitialRoomId = initialRoomId
                    }
                }
            }
        } catch (failure: Exception) {
            error = MatrixValidation.sanitizeErrorMessage(failure.message, "Could not restore the Matrix session.")
        } finally {
            busy = false
        }
    }

    LaunchedEffect(initialRoomId, account, rooms) {
        val target = initialRoomId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (account == null || conversation != null || openedInitialRoomId == target) return@LaunchedEffect
        if (rooms.any { it.id == target }) {
            try {
                conversation = repository.openRoom(target)
                openedInitialRoomId = target
            } catch (failure: Exception) {
                error = MatrixValidation.sanitizeErrorMessage(failure.message, "Could not open the room.")
            }
        }
    }

    LaunchedEffect(Unit) {
        repository.verificationStatus.collect { verificationStatus = it }
    }
    LaunchedEffect(Unit) {
        repository.callState.collect { callState = it }
    }
    LaunchedEffect(Unit) {
        repository.rtcManager.activeLiveKitRoom.collect { liveKitRoom = it }
    }
    LaunchedEffect(Unit) {
        repository.rtcManager.localVideoTrack.collect { localVideoTrack = it }
    }
    LaunchedEffect(Unit) {
        repository.rtcManager.remoteVideoTracks.collect { remoteVideoTracks = it }
    }

    LaunchedEffect(activeConversation) {
        messages = emptyList()
        uploadProgress = null
        activeConversation?.let { active ->
            launch { active.messages.collect { messages = it } }
            launch { active.uploadProgress.collect { uploadProgress = it } }
        }
    }

    DisposableEffect(conversation) {
        onDispose { conversation?.close() }
    }
    DisposableEffect(threadConversation) {
        onDispose { threadConversation?.close() }
    }

    fun handleBack() {
        val callBlocksBack = callState is MatrixCallState.Connecting ||
            callState is MatrixCallState.ActiveCall ||
            callState is MatrixCallState.Error
        when {
            callBlocksBack -> Unit
            threadConversation != null -> {
                threadConversation = null
                replyTarget = null
                draft = ""
            }
            conversation != null -> {
                conversation = null
                replyTarget = null
                draft = ""
            }
            showAccountDevices -> showAccountDevices = false
            else -> onBack()
        }
    }

    BackHandler(onBack = ::handleBack)

    QtGlassBackdrop(tint = MaterialTheme.colorScheme.primary) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            when {
                busy && account == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text("Connecting to Matrix…", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                account == null -> {
                    Column(
                        Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
                    ) {
                        QtTopBar("Private Chat", onBack, subtitle = "Matrix · End-to-end encrypted")
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (error != null) ErrorBanner(error.orEmpty()) { error = null }
                            GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.ELEVATED) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        IconTile(QtIcons.Shield, tint = MaterialTheme.colorScheme.primary, size = 44.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "Connect your Matrix account",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                "Session keys stay encrypted with Android Keystore.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        "Your password is only sent once over HTTPS to sign in and is never stored on disk.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    var showPassword by remember { mutableStateOf(false) }
                                    val isMatrixOrg = MatrixValidation.isMatrixOrgServer(homeserver)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { homeserver = "https://matrix.org" }) {
                                            Text("matrix.org", fontWeight = if (isMatrixOrg) FontWeight.Bold else FontWeight.Normal)
                                        }
                                        TextButton(onClick = { if (isMatrixOrg) homeserver = "https://" }) {
                                            Text("Custom server")
                                        }
                                    }
                                    OutlinedTextField(
                                        value = homeserver,
                                        onValueChange = { homeserver = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Homeserver URL (HTTPS)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                    )
                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = { username = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Username or @user:matrix.org") },
                                        placeholder = { Text("yourname") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Password") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            TextButton(onClick = { showPassword = !showPassword }) {
                                                Text(if (showPassword) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
                                            }
                                        },
                                    )
                                    Button(
                                        enabled = !busy && homeserver.isNotBlank() && username.isNotBlank() && password.isNotEmpty(),
                                        onClick = {
                                            val validatedServer = try {
                                                MatrixValidation.validateHomeserver(homeserver)
                                            } catch (invalid: IllegalArgumentException) {
                                                error = invalid.message ?: "Use a valid HTTPS homeserver address, such as https://matrix.org."
                                                null
                                            }
                                            if (validatedServer != null) {
                                                val pw = password
                                                scope.launch {
                                                    busy = true; error = null
                                                    try {
                                                        account = repository.login(validatedServer, username, pw)
                                                        password = ""
                                                        runCatching { repository.rooms() }
                                                    } catch (failure: Exception) {
                                                        error = MatrixValidation.sanitizeErrorMessage(
                                                            failure.message,
                                                            "Could not sign in. Please check your homeserver URL, credentials, and internet connection.",
                                                        )
                                                    } finally {
                                                        busy = false
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = RoundedCornerShape(25.dp),
                                    ) { Text(if (busy) "Signing in…" else "Sign in") }
                                    OutlinedButton(
                                        enabled = !busy,
                                        onClick = {
                                            val target = MatrixValidation.registrationUrlForHomeserver(homeserver)
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                            }.onFailure {
                                                error = "Could not open browser. Visit $target to create an account."
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(25.dp),
                                    ) { Text("Create new account") }
                                    Text(
                                        if (isMatrixOrg) {
                                            "New here? Tap \"Create new account\" to sign up on account.matrix.org, then come back and Sign in. If your matrix.org account uses Google/Apple/GitHub, set a password in account settings first."
                                        } else {
                                            "New here? Tap \"Create new account\" to register on Element, or create an account directly on your homeserver, then come back and Sign in."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (isMatrixOrg) {
                                        TextButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://account.matrix.org/account/")))
                                                }.onFailure {
                                                    error = "Open https://account.matrix.org/account/ in your browser."
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        ) { Text("Manage account / Set password") }
                                    }
                                }
                            }
                        }
                    }
                }

                showAccountDevices -> MatrixAccountDevicesScreen(
                    account = account!!,
                    repository = repository,
                    verificationStatus = verificationStatus,
                    onBack = { showAccountDevices = false },
                    onSignedOut = {
                        conversation = null
                        threadConversation = null
                        account = null
                        password = ""
                        roomSearch = ""
                        joinRoomInput = ""
                        joinError = null
                        draft = ""
                        replyTarget = null
                        actionTarget = null
                        inspectReaction = null
                        error = null
                        downloadStates.clear()
                        showAccountDevices = false
                    },
                )

                activeConversation == null -> {
                    val filteredRooms = remember(rooms, roomSearch) {
                        val q = roomSearch.trim().lowercase()
                        if (q.isEmpty()) rooms else rooms.filter { it.name.lowercase().contains(q) || it.id.lowercase().contains(q) }
                    }
                    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                        QtTopBar(
                            title = "Private Chat",
                            onBack = ::handleBack,
                            subtitle = account?.userId,
                            actions = {
                                QtIconButton(
                                    QtIcons.Add,
                                    "Join room",
                                    onClick = {
                                        joinError = null
                                        showJoinDialog = true
                                    },
                                    size = 42.dp,
                                    iconSize = 21.dp,
                                    style = QtIconStyle.TINTED,
                                )
                                QtIconButton(
                                    QtIcons.Refresh,
                                    "Refresh rooms",
                                    onClick = {
                                        scope.launch {
                                            busy = true; error = null
                                            try { repository.rooms() }
                                            catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not load rooms.") }
                                            finally { busy = false }
                                        }
                                    },
                                    enabled = !busy,
                                    size = 42.dp,
                                    iconSize = 20.dp,
                                    style = QtIconStyle.GLASS,
                                )
                                QtIconButton(
                                    QtIcons.AccountCircle,
                                    "Account & Devices",
                                    onClick = { showAccountDevices = true },
                                    size = 42.dp,
                                    iconSize = 21.dp,
                                    style = QtIconStyle.GLASS,
                                )
                            },
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (error != null) item { ErrorBanner(error.orEmpty()) { error = null } }
                            if (syncError != null) {
                                item {
                                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.SUBTLE, tint = MaterialTheme.colorScheme.error) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                syncError.orEmpty(),
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(
                                                enabled = !busy,
                                                onClick = {
                                                    scope.launch {
                                                        busy = true; error = null
                                                        try { repository.rooms() }
                                                        catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not load rooms.") }
                                                        finally { busy = false }
                                                    }
                                                },
                                            ) { Text("Retry") }
                                        }
                                    }
                                }
                            }
                            if (verificationStatus.senderId != null) {
                                item {
                                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.ELEVATED, tint = MaterialTheme.colorScheme.primary) {
                                        Row(
                                            Modifier.fillMaxWidth().clickable { showAccountDevices = true }.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            IconTile(QtIcons.Shield, tint = MaterialTheme.colorScheme.primary, size = 40.dp)
                                            Column(Modifier.weight(1f)) {
                                                Text("Incoming device verification", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text("Tap to review and compare security codes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                            if (rooms.isNotEmpty()) {
                                item {
                                    OutlinedTextField(
                                        value = roomSearch,
                                        onValueChange = { roomSearch = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = { Text("Search encrypted rooms") },
                                        leadingIcon = { Icon(QtIcons.Search, null, modifier = Modifier.size(20.dp)) },
                                        trailingIcon = if (roomSearch.isNotEmpty()) {
                                            {
                                                QtIconButton(
                                                    QtIcons.Close,
                                                    "Clear search",
                                                    onClick = { roomSearch = "" },
                                                    size = 36.dp,
                                                    iconSize = 18.dp,
                                                    style = QtIconStyle.PLAIN,
                                                )
                                            }
                                        } else null,
                                        singleLine = true,
                                        shape = RoundedCornerShape(28.dp),
                                    )
                                }
                            }
                            if (filteredRooms.isEmpty()) {
                                item {
                                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.SUBTLE) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(22.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            IconTile(QtIcons.Lock, tint = MaterialTheme.colorScheme.primary, size = 48.dp)
                                            Text(
                                                when {
                                                    busy -> "Syncing your encrypted rooms…"
                                                    rooms.isEmpty() -> "No rooms yet"
                                                    else -> "No matching rooms"
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                when {
                                                    busy -> "This usually takes a moment."
                                                    rooms.isEmpty() -> "Join a room by ID or alias to start an encrypted conversation."
                                                    else -> "Try clearing your search or refreshing."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (!busy && rooms.isEmpty()) {
                                                Button(
                                                    onClick = {
                                                        joinError = null
                                                        showJoinDialog = true
                                                    },
                                                    shape = RoundedCornerShape(24.dp),
                                                ) { Text("Join a room") }
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(filteredRooms, key = { it.id }) { room ->
                                    GlassCard(
                                        Modifier.fillMaxWidth().clickable(enabled = !busy) {
                                            scope.launch {
                                                busy = true; error = null
                                                try { conversation = repository.openRoom(room.id) }
                                                catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not open room.") }
                                                finally { busy = false }
                                            }
                                        },
                                        intensity = QtGlassIntensity.REGULAR,
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            IconTile(
                                                if (room.encrypted) QtIcons.Lock else QtIcons.Public,
                                                tint = if (room.encrypted) Color(0xFF2FCB7A) else MaterialTheme.colorScheme.primary,
                                                size = 44.dp,
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(
                                                        room.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    if (room.hasActiveCall) Badge("Call", color = Color(0xFF2FCB7A))
                                                }
                                                Text(
                                                    buildString {
                                                        append(if (room.encrypted) "Encrypted" else "Unencrypted")
                                                        if (room.memberCount > 0) append(" · ${room.memberCount} members")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Icon(QtIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showJoinDialog) {
                        AlertDialog(
                            onDismissRequest = {
                                if (!busy) {
                                    joinError = null
                                    showJoinDialog = false
                                }
                            },
                            title = { Text("Join room") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Enter a Matrix room ID or alias to join.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = joinRoomInput,
                                        onValueChange = {
                                            joinRoomInput = it
                                            joinError = null
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Room ID or alias") },
                                        placeholder = { Text("#room:matrix.org") },
                                        singleLine = true,
                                        isError = joinError != null,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    if (joinError != null) {
                                        Text(
                                            joinError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    enabled = !busy && joinRoomInput.isNotBlank(),
                                    onClick = {
                                        val target = joinRoomInput.trim()
                                        scope.launch {
                                            busy = true; joinError = null
                                            try {
                                                repository.joinRoom(target)
                                                joinRoomInput = ""
                                                showJoinDialog = false
                                            } catch (f: Exception) {
                                                joinError = MatrixValidation.sanitizeErrorMessage(f.message, "Could not join room.")
                                            } finally { busy = false }
                                        }
                                    },
                                ) { Text(if (busy) "Joining…" else "Join") }
                            },
                            dismissButton = {
                                TextButton(
                                    enabled = !busy,
                                    onClick = {
                                        joinError = null
                                        showJoinDialog = false
                                    },
                                ) { Text("Cancel") }
                            },
                        )
                    }
                }

                else -> {
                    val current = activeConversation
                    val inThread = threadConversation != null
                    val listState = rememberLazyListState()
                    var loadingEarlier by remember(current.roomId, inThread, current.threadRootEventId) { mutableStateOf(false) }
                    var prevRoomKey by remember(current.roomId, inThread, current.threadRootEventId) { mutableStateOf<String?>(null) }
                    var prevFirstMessageId by remember(current.roomId, inThread, current.threadRootEventId) { mutableStateOf<String?>(null) }
                    var prevLastMessageId by remember(current.roomId, inThread, current.threadRootEventId) { mutableStateOf<String?>(null) }
                    val roomKey = "${current.roomId}|${current.threadRootEventId.orEmpty()}"
                    val keyedMessages = remember(messages) {
                        val seen = HashMap<String, Int>(messages.size)
                        messages.map { msg ->
                            val count = seen.getOrDefault(msg.id, 0)
                            seen[msg.id] = count + 1
                            val key = if (count == 0) msg.id else "${msg.id}#$count"
                            key to msg
                        }
                    }
                    LaunchedEffect(roomKey, messages.firstOrNull()?.id, messages.lastOrNull()?.id) {
                        if (messages.isEmpty()) return@LaunchedEffect
                        val newFirst = messages.first().id
                        val newLast = messages.last().id
                        val isRoomOpen = prevRoomKey != roomKey
                        val hasNewTail = newLast != prevLastMessageId
                        val onlyPrepended = !isRoomOpen &&
                            prevLastMessageId != null &&
                            newLast == prevLastMessageId &&
                            newFirst != prevFirstMessageId
                        if ((isRoomOpen || hasNewTail) && !onlyPrepended) {
                            // item("load-more") occupies index 0, so the last message sits at index messages.size.
                            runCatching { listState.animateScrollToItem(messages.size) }
                        }
                        prevRoomKey = roomKey
                        prevFirstMessageId = newFirst
                        prevLastMessageId = newLast
                    }
                    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                        QtTopBar(
                            title = if (inThread) "Thread" else current.roomName,
                            onBack = ::handleBack,
                            subtitle = if (current.isEncrypted) "End-to-end encrypted" else "Unencrypted room",
                            actions = {
                                if (!inThread) {
                                    QtIconButton(QtIcons.HeadsetMic, "Voice call", onClick = {
                                        launchRoomCall(current.roomId, current.roomName, isVideo = false)
                                    }, style = QtIconStyle.GLASS)
                                    QtIconButton(QtIcons.Videocam, "Video call", onClick = {
                                        launchRoomCall(current.roomId, current.roomName, isVideo = true)
                                    }, style = QtIconStyle.GLASS)
                                }
                            },
                        )

                        if (error != null) ErrorBanner(error.orEmpty(), Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) { error = null }

                        val currentSummary = rooms.firstOrNull { it.id == current.roomId }
                        if (!inThread && currentSummary?.hasActiveCall == true && callState is MatrixCallState.Idle) {
                            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), intensity = QtGlassIntensity.REGULAR, tint = Color(0xFF2FCB7A)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Active call in this room", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { launchRoomCall(current.roomId, current.roomName, isVideo = false) }) { Text("Voice") }
                                    Button(onClick = { launchRoomCall(current.roomId, current.roomName, isVideo = true) }) { Text("Join") }
                                }
                            }
                        }

                        if (callState is MatrixCallState.Ended) {
                            val ended = callState as MatrixCallState.Ended
                            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), intensity = QtGlassIntensity.SUBTLE) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(ended.reason, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { repository.rtcManager.endOrDismissCall() }) { Text("Dismiss") }
                                }
                            }
                        }

                        if (callState is MatrixCallState.InfrastructureRequired) {
                            val info = callState as MatrixCallState.InfrastructureRequired
                            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), intensity = QtGlassIntensity.REGULAR, tint = MaterialTheme.colorScheme.primary) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(info.reason, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { repository.rtcManager.endOrDismissCall() }) { Text("Dismiss") }
                                }
                            }
                        }

                        if (uploadProgress != null) {
                            val up = uploadProgress!!
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${up.statusText} · ${up.filename}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "load-more") {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    TextButton(
                                        enabled = !loadingEarlier,
                                        onClick = {
                                            scope.launch {
                                                loadingEarlier = true
                                                error = null
                                                try {
                                                    current.loadMoreHistory()
                                                } catch (f: Exception) {
                                                    error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not load earlier messages.")
                                                } finally {
                                                    loadingEarlier = false
                                                }
                                            }
                                        },
                                    ) { Text(if (loadingEarlier) "Loading…" else "Load earlier messages") }
                                }
                            }
                            items(keyedMessages, key = { it.first }) { (_, msg) ->
                                MessageBubble(
                                    message = msg,
                                    inThread = inThread,
                                    downloadState = downloadStates[msg.id] ?: MatrixMediaDownloadState.Idle,
                                    onLongPress = { actionTarget = msg },
                                    onToggleReaction = { emoji ->
                                        scope.launch {
                                            try { current.toggleReaction(msg, emoji) }
                                            catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not update reaction.") }
                                        }
                                    },
                                    onInspectReaction = { r -> inspectReaction = r; actionTarget = msg },
                                    onOpenThread = {
                                        val rootId = msg.threadRootId ?: msg.eventId ?: return@MessageBubble
                                        scope.launch {
                                            try { threadConversation = current.openThread(rootId) }
                                            catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not open thread.") }
                                        }
                                    },
                                    onDownloadMedia = {
                                        val media = msg.media ?: return@MessageBubble
                                        downloadStates[msg.id] = MatrixMediaDownloadState.Loading()
                                        scope.launch {
                                            try {
                                                val file = current.downloadMedia(media)
                                                downloadStates[msg.id] = MatrixMediaDownloadState.Ready(file.absolutePath, media.mimeType)
                                            } catch (f: Exception) {
                                                downloadStates[msg.id] = MatrixMediaDownloadState.Failed(
                                                    MatrixValidation.sanitizeErrorMessage(f.message, "Download failed."),
                                                )
                                            }
                                        }
                                    },
                                    onRequestThumbnail = { src -> current.downloadThumbnail(src) },
                                )
                            }
                        }

                        // Reply preview banner
                        replyTarget?.let { target ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Replying to ${target.senderDisplayName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(target.body.ifBlank { target.media?.filename ?: "Attachment" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                QtIconButton(QtIcons.Close, "Cancel reply", onClick = { replyTarget = null }, size = 40.dp, iconSize = 18.dp, style = QtIconStyle.PLAIN)
                            }
                        }

                        // Android-friendly bottom-aligned composer with circular Send icon button
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QtIconButton(
                                QtIcons.Add,
                                "Attach media or file",
                                onClick = { attachmentPicker.launch("*/*") },
                                style = QtIconStyle.GLASS,
                                size = 48.dp,
                                iconSize = 22.dp,
                            )
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text(if (inThread) "Reply in thread…" else "Message") },
                                maxLines = 4,
                                shape = RoundedCornerShape(26.dp),
                            )
                            val canSend = draft.isNotBlank() && uploadProgress == null
                            QtIconButton(
                                icon = SendIcon,
                                contentDescription = "Send message",
                                enabled = canSend,
                                onClick = {
                                    val text = draft
                                    val replyId = replyTarget?.eventId
                                    draft = ""
                                    replyTarget = null
                                    scope.launch {
                                        try { current.send(text, replyToEventId = replyId) }
                                        catch (f: Exception) {
                                            error = MatrixValidation.sanitizeErrorMessage(f.message, "Message could not be sent.")
                                            draft = text
                                        }
                                    }
                                },
                                size = 48.dp,
                                iconSize = 22.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = if (canSend) QtIconStyle.FILLED else QtIconStyle.GLASS,
                            )
                        }
                    }
                }
            }

            if (
                callState is MatrixCallState.Connecting ||
                callState is MatrixCallState.ActiveCall ||
                callState is MatrixCallState.Error
            ) {
                MatrixCallOverlay(
                    callState = callState,
                    liveKitRoom = liveKitRoom,
                    localVideoTrack = localVideoTrack,
                    remoteVideoTracks = remoteVideoTracks,
                    onToggleMic = { repository.rtcManager.toggleMic() },
                    onToggleCamera = {
                        val needsCam = (callState as? MatrixCallState.ActiveCall)?.isCameraEnabled == false &&
                            !repository.rtcManager.hasCameraPermission()
                        if (needsCam) {
                            val active = callState as MatrixCallState.ActiveCall
                            pendingCall = Triple(active.roomId, active.roomTitle, true)
                            callPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        } else {
                            repository.rtcManager.toggleCamera()
                        }
                    },
                    onSwitchCamera = { repository.rtcManager.switchCamera() },
                    onToggleSpeaker = { repository.rtcManager.toggleSpeaker() },
                    onEndCall = { repository.rtcManager.endOrDismissCall() },
                    onRetry = { retryRoomId, retryVideo ->
                        val retryTitle = rooms.firstOrNull { it.id == retryRoomId }?.name
                            ?: conversation?.roomName.orEmpty()
                        launchRoomCall(retryRoomId, retryTitle, retryVideo)
                    },
                )
            }
        }
    }

    actionTarget?.let { target ->
        if (inspectReaction == null) {
            MatrixMessageActionsSheet(
                message = target,
                inThread = threadConversation != null,
                onReact = { emoji ->
                    scope.launch {
                        try { activeConversation?.toggleReaction(target, emoji) }
                        catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not update reaction.") }
                    }
                },
                onReply = { replyTarget = target },
                onOpenThread = {
                    val rootId = target.threadRootId ?: target.eventId ?: return@MatrixMessageActionsSheet
                    scope.launch {
                        try { threadConversation = conversation?.openThread(rootId) }
                        catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not open thread.") }
                    }
                },
                onDismiss = { actionTarget = null },
            )
        }
    }

    inspectReaction?.let { reaction ->
        val msg = actionTarget
        MatrixReactionParticipantsDialog(
            reaction = reaction,
            onToggleOwn = {
                if (msg != null) {
                    scope.launch {
                        runCatching { activeConversation?.toggleReaction(msg, reaction.key) }
                    }
                }
            },
            onDismiss = {
                inspectReaction = null
                actionTarget = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: MatrixMessage,
    inThread: Boolean,
    downloadState: MatrixMediaDownloadState,
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onInspectReaction: (MatrixReaction) -> Unit,
    onOpenThread: () -> Unit,
    onDownloadMedia: () -> Unit,
    onRequestThumbnail: suspend (org.matrix.rustcomponents.sdk.MediaSource) -> ByteArray?,
) {
    val bg = when {
        message.isRedacted -> MaterialTheme.colorScheme.surfaceContainerLow
        message.isUndecryptable -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        message.isOwn -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (message.isOwn) 18.dp else 6.dp,
        bottomEnd = if (message.isOwn) 6.dp else 18.dp,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isOwn) Alignment.End else Alignment.Start,
    ) {
        Box(
            Modifier.widthIn(max = 310.dp)
                .clip(bubbleShape)
                .background(bg)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { if (!message.isRedacted && !message.isUndecryptable) onLongPress() },
                )
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!message.isOwn) {
                    Text(message.senderDisplayName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                message.replyTo?.let { MatrixReplyQuote(it) }
                if (message.media != null && !message.isRedacted && !message.isUndecryptable) {
                    MatrixMediaBubbleContent(
                        media = message.media,
                        caption = message.body,
                        downloadState = downloadState,
                        onRequestDownload = onDownloadMedia,
                        onRequestThumbnail = onRequestThumbnail,
                    )
                } else {
                    Text(
                        message.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isUndecryptable) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (message.isEdited) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val ts = MatrixModelHelpers.formatTimestamp(message.timestampMs)
                    if (ts.isNotEmpty()) {
                        Text(ts, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (message.isOwn) {
                        when (message.sendStatus) {
                            MatrixSendStatus.SENDING -> Text("Sending…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            MatrixSendStatus.FAILED -> Text("Failed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            MatrixSendStatus.SENT -> Icon(
                                QtIcons.Check,
                                contentDescription = "Sent",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
        MatrixReactionRow(message.reactions, onToggle = onToggleReaction, onInspect = onInspectReaction)
        if (!inThread && message.threadReplyCount > 0) {
            MatrixThreadBadge(message.threadReplyCount, message.threadLatestPreview, onClick = onOpenThread)
        }
    }
}

@Composable
private fun ErrorBanner(message: String, modifier: Modifier = Modifier, onDismiss: () -> Unit) {
    GlassCard(modifier.fillMaxWidth(), intensity = QtGlassIntensity.REGULAR, tint = MaterialTheme.colorScheme.error) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}
