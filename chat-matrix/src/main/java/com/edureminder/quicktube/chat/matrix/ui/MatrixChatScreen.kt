package com.edureminder.quicktube.chat.matrix.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import com.edureminder.quicktube.chat.matrix.data.MatrixAccount
import com.edureminder.quicktube.chat.matrix.data.MatrixClientRepository
import com.edureminder.quicktube.chat.matrix.data.MatrixConversation
import com.edureminder.quicktube.chat.matrix.data.MatrixMessage
import com.edureminder.quicktube.chat.matrix.data.MatrixRoomSummary
import com.edureminder.quicktube.chat.matrix.data.MatrixVerificationStatus

@Composable
fun MatrixChatScreen(onBack: () -> Unit) {
    val repository: MatrixClientRepository = koinInject()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var homeserver by remember { mutableStateOf("https://matrix.org") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<MatrixAccount?>(null) }
    var rooms by remember { mutableStateOf<List<MatrixRoomSummary>>(emptyList()) }
    var conversation by remember { mutableStateOf<MatrixConversation?>(null) }
    var messages by remember { mutableStateOf<List<MatrixMessage>>(emptyList()) }
    var recoveryKey by remember { mutableStateOf<String?>(null) }
    var recoveryInput by remember { mutableStateOf("") }
    var joinRoomInput by remember { mutableStateOf("") }
    var recoveryStateLabel by remember { mutableStateOf("Unknown") }
    var verificationStatus by remember { mutableStateOf(MatrixVerificationStatus()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                error = null
                var temporaryFile: File? = null
                try {
                    val directory = File(context.cacheDir, "matrix-outgoing").apply { mkdirs() }
                    val safeName = (uri.lastPathSegment?.substringAfterLast('/') ?: "attachment")
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .take(100)
                        .ifBlank { "attachment" }
                    temporaryFile = File(directory, "${System.currentTimeMillis()}-$safeName")
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("Could not read the selected file.")
                    input.use { source ->
                        temporaryFile!!.outputStream().use { destination -> source.copyTo(destination) }
                    }
                    val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    require(temporaryFile!!.length() > 0L) { "Selected file is empty." }
                    require(temporaryFile!!.length() <= 100L * 1024L * 1024L) {
                        "Files larger than 100 MB are not supported."
                    }
                    conversation?.sendFile(temporaryFile!!, mimeType)
                } catch (failure: Exception) {
                    error = failure.message ?: "Attachment could not be sent."
                } finally {
                    temporaryFile?.delete()
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        busy = true
        try {
            account = repository.restoreSession()
            if (account != null) rooms = repository.rooms()
        } catch (failure: Exception) {
            error = failure.message ?: "Could not restore the Matrix session."
        } finally {
            busy = false
        }
    }

    LaunchedEffect(Unit) {
        repository.verificationStatus.collect { verificationStatus = it }
    }

    LaunchedEffect(account) {
        if (account != null) {
            try {
                recoveryStateLabel = repository.recoveryState().name.lowercase()
            } catch (failure: Exception) {
                recoveryStateLabel = "Unavailable"
            }
        } else {
            recoveryStateLabel = "Unknown"
            recoveryKey = null
            recoveryInput = ""
        }
    }

    LaunchedEffect(conversation) {
        messages = emptyList()
        conversation?.messages?.collect { messages = it }
    }

    DisposableEffect(conversation) {
        onDispose { conversation?.close() }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                if (conversation != null) {
                    conversation = null
                    draft = ""
                } else onBack()
            }) { Text("Back") }
            Column(Modifier.weight(1f)) {
                Text(
                    conversation?.let { "Conversation" } ?: "Private Chat",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    account?.userId ?: "Matrix · End-to-end encrypted messaging",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (account != null && conversation == null) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            try { rooms = repository.rooms() }
                            catch (failure: Exception) { error = failure.message ?: "Could not load rooms." }
                            finally { busy = false }
                        }
                    },
                ) { Text("Refresh") }
            }
        }

        if (error != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    error.orEmpty(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        when {
            busy && account == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Connecting to Matrix…")
            }
            account == null -> {
                Text("Connect your Matrix account", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Use an existing Matrix account. Your password is only used for sign-in; DUO stores the returned session encrypted with Android Keystore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = homeserver,
                    onValueChange = { homeserver = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Homeserver URL") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Matrix ID or username") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Button(
                    enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                account = repository.login(homeserver, username, password)
                                password = ""
                                rooms = repository.rooms()
                            } catch (failure: Exception) {
                                error = failure.message ?: "Matrix sign-in failed."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "Signing in…" else "Sign in") }
            }
            conversation == null -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Your rooms", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try { repository.logout(); account = null; rooms = emptyList() }
                                catch (failure: Exception) { error = failure.message ?: "Sign out failed." }
                                finally { busy = false }
                            }
                        },
                    ) { Text("Sign out") }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Device verification", style = MaterialTheme.typography.titleSmall)
                        Text(
                            verificationStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        verificationStatus.sasDisplay?.let { sas ->
                            Text(
                                "Compare this code on both devices. Approve only if every symbol or number matches.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            SelectionContainer {
                                Text(sas, style = MaterialTheme.typography.titleMedium)
                            }
                            Button(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        error = null
                                        try { repository.approveVerification() }
                                        catch (failure: Exception) { error = failure.message ?: "Could not approve verification." }
                                        finally { busy = false }
                                    }
                                },
                            ) { Text("Confirm codes match") }
                        }
                        if (verificationStatus.message.contains("Request accepted", ignoreCase = true)) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        error = null
                                        try { repository.startSasVerification() }
                                        catch (failure: Exception) { error = failure.message ?: "Could not start code comparison." }
                                        finally { busy = false }
                                    }
                                },
                            ) { Text("Start code comparison") }
                        }
                        if (verificationStatus.senderId != null) {
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        error = null
                                        try { repository.acceptIncomingVerification() }
                                        catch (failure: Exception) { error = failure.message ?: "Could not accept verification." }
                                        finally { busy = false }
                                    }
                                },
                            ) { Text("Accept incoming request") }
                        }
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try { repository.startDeviceVerification() }
                                    catch (failure: Exception) { error = failure.message ?: "Could not start device verification." }
                                    finally { busy = false }
                                }
                            },
                        ) { Text("Verify another device") }
                        TextButton(
                            enabled = !busy && verificationStatus.message != "Not started",
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try { repository.cancelVerification() }
                                    catch (failure: Exception) { error = failure.message ?: "Could not cancel verification." }
                                    finally { busy = false }
                                }
                            },
                        ) { Text("Cancel verification") }
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Encryption key backup", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Backup status: $recoveryStateLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    recoveryKey = null
                                    try {
                                        recoveryKey = repository.enableRecovery()
                                        recoveryStateLabel = repository.recoveryState().name.lowercase()
                                    } catch (failure: Exception) {
                                        error = failure.message ?: "Could not create an encryption recovery key."
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        ) { Text("Create recovery key") }
                        recoveryKey?.let { key ->
                            Text(
                                "Save this key securely. It is shown only now; DUO does not store it. Never share it with anyone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            SelectionContainer { Text(key, style = MaterialTheme.typography.bodyMedium) }
                        }
                        OutlinedTextField(
                            value = recoveryInput,
                            onValueChange = { recoveryInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Existing recovery key") },
                            singleLine = true,
                        )
                        TextButton(
                            enabled = !busy && recoveryInput.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try {
                                        repository.recoverFromKey(recoveryInput)
                                        recoveryInput = ""
                                        recoveryStateLabel = repository.recoveryState().name.lowercase()
                                    } catch (failure: Exception) {
                                        error = failure.message ?: "Could not restore encryption keys."
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        ) { Text("Restore encryption keys") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = joinRoomInput,
                        onValueChange = { joinRoomInput = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Room ID or alias") },
                        singleLine = true,
                    )
                    Button(
                        enabled = !busy && joinRoomInput.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    repository.joinRoom(joinRoomInput)?.let { joined ->
                                        rooms = (rooms.filterNot { it.id == joined.id } + joined).sortedBy { it.name.lowercase() }
                                        joinRoomInput = ""
                                    }
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Could not join this room."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text("Join") }
                }
                if (rooms.isEmpty()) {
                    Text(
                        if (busy) "Syncing rooms…" else "No rooms are available yet. Pull Refresh after your homeserver finishes syncing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rooms, key = { it.id }) { room ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) {
                                    scope.launch {
                                        busy = true
                                        error = null
                                        try { conversation = repository.openRoom(room.id) }
                                        catch (failure: Exception) { error = failure.message ?: "Could not open this room." }
                                        finally { busy = false }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(room.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (room.encrypted) "End-to-end encrypted" else "Not encrypted",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages) { message ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (message.isOwn) Arrangement.End else Arrangement.Start,
                        ) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (message.isOwn) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                ),
                            ) {
                                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(message.sender, style = MaterialTheme.typography.labelSmall)
                                    Text(message.body, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Message") },
                        maxLines = 4,
                    )
                    TextButton(
                        enabled = !busy,
                        onClick = { attachmentPicker.launch("*/*") },
                    ) { Text("Attach") }
                    Button(
                        enabled = draft.isNotBlank() && !busy,
                        onClick = {
                            val textToSend = draft
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    conversation?.send(textToSend)
                                    draft = ""
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Message could not be sent."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text("Send") }
                }
            }
        }
    }
}
