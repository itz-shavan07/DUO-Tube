package com.edureminder.quicktube.chat.matrix.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.edureminder.quicktube.chat.matrix.data.MatrixAccount
import com.edureminder.quicktube.chat.matrix.data.MatrixClientRepository
import com.edureminder.quicktube.chat.matrix.data.MatrixDeviceInfo
import com.edureminder.quicktube.chat.matrix.data.MatrixModelHelpers
import com.edureminder.quicktube.chat.matrix.data.MatrixRtcCapability
import com.edureminder.quicktube.chat.matrix.data.MatrixValidation
import com.edureminder.quicktube.chat.matrix.data.MatrixVerificationStatus
import com.edureminder.quicktube.core.designsystem.Badge
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import kotlinx.coroutines.launch

/** Account, device management, verification, recovery backup, push & MatrixRTC settings screen. */
@Composable
internal fun MatrixAccountDevicesScreen(
    account: MatrixAccount,
    repository: MatrixClientRepository,
    verificationStatus: MatrixVerificationStatus,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var devices by remember { mutableStateOf<List<MatrixDeviceInfo>>(emptyList()) }
    var devicesLoading by remember { mutableStateOf(false) }
    var devicesError by remember { mutableStateOf<String?>(null) }
    var recoveryStateLabel by remember { mutableStateOf("Checking…") }
    var verificationStateLabel by remember { mutableStateOf("Checking…") }
    var recoveryKey by remember { mutableStateOf<String?>(null) }
    var recoveryInput by remember { mutableStateOf("") }
    var rtcCapability by remember { mutableStateOf<MatrixRtcCapability?>(null) }
    var renameTarget by remember { mutableStateOf<MatrixDeviceInfo?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var removeTarget by remember { mutableStateOf<MatrixDeviceInfo?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmOverwriteRecovery by remember { mutableStateOf(false) }
    var pushStatus by remember(account.userId) { mutableStateOf(repository.pushStatus()) }
    var hasNotifPerm by remember { mutableStateOf(repository.pushManager.hasNotificationPermission()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPerm = granted || repository.pushManager.hasNotificationPermission()
        pushStatus = repository.pushStatus()
        Toast.makeText(
            context,
            if (granted) "Notification permission granted" else "Notifications remain disabled",
            Toast.LENGTH_SHORT,
        ).show()
    }

    LifecycleResumeEffect(account.userId) {
        hasNotifPerm = repository.pushManager.hasNotificationPermission()
        pushStatus = repository.pushStatus()
        onPauseOrDispose {}
    }

    fun createRecoveryKey() {
        scope.launch {
            busy = true; error = null; recoveryKey = null
            try {
                recoveryKey = repository.enableRecovery()
                recoveryStateLabel = repository.recoveryState().name.lowercase()
            } catch (f: Exception) {
                error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not create recovery key.")
            } finally { busy = false }
        }
    }

    fun refreshDevices() {
        scope.launch {
            devicesLoading = true
            devicesError = null
            try {
                devices = repository.listDevices()
            } catch (failure: Exception) {
                devicesError = MatrixValidation.sanitizeErrorMessage(failure.message, "Could not load devices.")
            } finally {
                devicesLoading = false
            }
        }
    }

    LaunchedEffect(account.userId) {
        recoveryStateLabel = runCatching { repository.recoveryState().name.lowercase() }.getOrDefault("unavailable")
        verificationStateLabel = runCatching { repository.verificationState().name.lowercase() }.getOrDefault("unknown")
        rtcCapability = runCatching { repository.discoverRtcCapabilities() }.getOrNull()
        refreshDevices()
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        QtTopBar(
            title = "Account & Devices",
            onBack = onBack,
            subtitle = account.userId,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (error != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.REGULAR, tint = MaterialTheme.colorScheme.error) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(14.dp))
                    }
                }
            }

            // Account card
            item {
                GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.ELEVATED) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconTile(QtIcons.Lock, tint = MaterialTheme.colorScheme.primary, size = 44.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    account.displayName?.takeIf(String::isNotBlank) ?: account.userId,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(account.userId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Badge(verificationStateLabel.replaceFirstChar(Char::uppercase), color = if (verificationStateLabel == "verified") Color(0xFF2FCB7A) else MaterialTheme.colorScheme.primary)
                        }
                        Text("Homeserver: ${account.homeserver}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (account.deviceId.isNotBlank()) {
                            Text("Current device: ${account.deviceId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Key backup: $recoveryStateLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            enabled = !busy,
                            onClick = { confirmLogout = true },
                        ) {
                            Text("Sign out from this device", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Device verification card
            item {
                GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.REGULAR) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Device verification (SAS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(verificationStatus.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        verificationStatus.sasDisplay?.let { sas ->
                            Text("Verify every emoji/number matches your other device before confirming.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            SelectionContainer { Text(sas, style = MaterialTheme.typography.titleMedium) }
                            Button(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true; error = null
                                        try {
                                            repository.approveVerification()
                                            verificationStateLabel = runCatching { repository.verificationState().name.lowercase() }.getOrDefault(verificationStateLabel)
                                        } catch (f: Exception) {
                                            error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not confirm verification.")
                                        } finally { busy = false }
                                    }
                                },
                            ) { Text("Confirm codes match") }
                        }
                        if (verificationStatus.awaitingStartSas) {
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true; error = null
                                    try { repository.startSasVerification() }
                                    catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not start SAS comparison.") }
                                    finally { busy = false }
                                }
                            }) { Text("Start code comparison") }
                        }
                        if (verificationStatus.senderId != null && verificationStatus.sasDisplay == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true; error = null
                                        try { repository.acceptIncomingVerification() }
                                        catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not accept request.") }
                                        finally { busy = false }
                                    }
                                }) { Text("Accept request") }
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch { repository.declineIncomingVerification() }
                                }) { Text("Decline") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true; error = null
                                    try { repository.startDeviceVerification() }
                                    catch (f: Exception) { error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not start verification.") }
                                    finally { busy = false }
                                }
                            }) { Text("Verify another device") }
                            if (verificationStatus.isActive) {
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch { repository.cancelVerification() }
                                }) { Text("Cancel") }
                            }
                        }
                    }
                }
            }

            // Recovery key backup card
            item {
                GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.REGULAR) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Encryption recovery key", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Status: $recoveryStateLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            enabled = !busy,
                            onClick = {
                                if (recoveryStateLabel == "enabled") {
                                    confirmOverwriteRecovery = true
                                } else {
                                    createRecoveryKey()
                                }
                            },
                        ) { Text(if (recoveryStateLabel == "enabled") "Regenerate recovery key" else "Create recovery key") }
                        recoveryKey?.let { key ->
                            Text(
                                "Save this key offline. It is shown only once and is never stored by DUO Tube.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            SelectionContainer { Text(key, style = MaterialTheme.typography.bodyMedium) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val clip = ClipData.newPlainText("Matrix recovery key", key).apply {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                description.extras = PersistableBundle().apply {
                                                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                                }
                                            }
                                        }
                                        clipboard?.setPrimaryClip(clip)
                                        Toast.makeText(context, "Recovery key copied", Toast.LENGTH_SHORT).show()
                                    },
                                ) { Text("Copy") }
                                TextButton(onClick = { recoveryKey = null }) { Text("I've saved it — clear") }
                            }
                        }
                        OutlinedTextField(
                            value = recoveryInput,
                            onValueChange = { recoveryInput = it },
                            label = { Text("Restore with existing recovery key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            enabled = !busy && recoveryInput.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true; error = null
                                    try {
                                        repository.recoverFromKey(recoveryInput)
                                        recoveryInput = ""
                                        recoveryStateLabel = repository.recoveryState().name.lowercase()
                                        Toast.makeText(context, "Encryption keys restored", Toast.LENGTH_SHORT).show()
                                    } catch (f: Exception) {
                                        error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not restore keys.")
                                    } finally { busy = false }
                                }
                            },
                        ) { Text("Restore encryption keys") }
                    }
                }
            }

            // Push & MatrixRTC infrastructure status
            item {
                GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.SUBTLE) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Push notifications & calling status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (pushStatus.firebaseAvailable && pushStatus.registered) {
                                "Push gateway registered."
                            } else {
                                "Push notifications require Firebase (google-services.json) and a Matrix push gateway (e.g. Sygnal or UnifiedPush). In-app sync works normally."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                            TextButton(onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Grant notification permission")
                            }
                        }
                        Text(
                            "MatrixRTC: ${rtcCapability?.transportSummary ?: "Checking homeserver support…"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Devices section header
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Signed-in devices (${devices.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(enabled = !devicesLoading, onClick = ::refreshDevices) { Text("Refresh") }
                }
            }
            if (devicesLoading && devices.isEmpty()) {
                item { CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), strokeWidth = 2.dp) }
            } else if (devicesError != null) {
                item { Text(devicesError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            } else {
                items(devices, key = { it.deviceId }) { d ->
                    GlassCard(Modifier.fillMaxWidth(), intensity = QtGlassIntensity.REGULAR) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(d.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (d.isCurrent) Badge("This device", color = Color(0xFF2FCB7A))
                            }
                            Text("ID: ${d.deviceId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (d.lastSeenTs != null) {
                                Text("Last seen: ${MatrixModelHelpers.formatDateTime(d.lastSeenTs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { renameTarget = d; renameDraft = d.displayName }) { Text("Rename") }
                                if (!d.isCurrent) {
                                    TextButton(onClick = { removeTarget = d }) {
                                        Text("Sign out", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename device") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Display name") },
                )
            },
            confirmButton = {
                TextButton(enabled = renameDraft.isNotBlank(), onClick = {
                    renameTarget = null
                    scope.launch {
                        try {
                            repository.renameDevice(target.deviceId, renameDraft)
                            refreshDevices()
                        } catch (f: Exception) {
                            error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not rename device.")
                        }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Sign out ${target.displayName}?") },
            text = { Text("This removes device ${target.deviceId} from your Matrix account.") },
            confirmButton = {
                TextButton(onClick = {
                    removeTarget = null
                    scope.launch {
                        try {
                            repository.deleteDevice(target.deviceId)
                            refreshDevices()
                        } catch (f: Exception) {
                            error = MatrixValidation.sanitizeErrorMessage(f.message, "Could not remove device.")
                        }
                    }
                }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel") } },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Sign out of Private Chat?") },
            text = { Text("DUO Tube will stop sync, clear your encrypted Matrix session, and remove cached chat media from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch {
                        busy = true
                        try {
                            repository.logout()
                            onSignedOut()
                        } catch (f: Exception) {
                            error = MatrixValidation.sanitizeErrorMessage(f.message, "Sign out failed.")
                        } finally { busy = false }
                    }
                }) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }

    if (confirmOverwriteRecovery) {
        AlertDialog(
            onDismissRequest = { confirmOverwriteRecovery = false },
            title = { Text("Replace existing recovery key?") },
            text = {
                Text("Key backup is already enabled. Creating a new recovery key will replace your previous key. Make sure you save the new key somewhere safe.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmOverwriteRecovery = false
                        createRecoveryKey()
                    },
                ) { Text("Replace key", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmOverwriteRecovery = false }) { Text("Cancel") } },
        )
    }
}
