package com.edureminder.quicktube.feature.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.model.ContentType
import com.edureminder.quicktube.core.model.DownloadTask
import com.edureminder.quicktube.core.model.VaultAuthMode
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.LoadingBox
import com.edureminder.quicktube.core.ui.VaultAuthPad
import com.edureminder.quicktube.core.ui.VaultRecoveryDialog
import com.edureminder.quicktube.core.ui.canAuthenticateBiometric
import com.edureminder.quicktube.core.ui.findActivity
import com.edureminder.quicktube.core.ui.promptDeviceBiometric
import org.koin.compose.viewmodel.koinViewModel
import java.io.File

@Composable
fun VaultScreen(onBack: () -> Unit, onOpenPlayer: () -> Unit) {
    val vm = koinViewModel<VaultViewModel>()
    val pin by vm.pin.collectAsStateWithLifecycle()
    val appSettings by vm.appSettings.collectAsStateWithLifecycle()
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showMenu by remember { mutableStateOf(false) }
    var changingLock by remember { mutableStateOf(false) }
    var setupMode by remember(appSettings.vaultAuthMode) { mutableStateOf(appSettings.vaultAuthMode) }
    var pendingSetupSecret by remember { mutableStateOf<String?>(null) }
    var createdRecoveryKey by remember { mutableStateOf<String?>(null) }
    var showRecoveryPrompt by remember { mutableStateOf(false) }
    var recoveringNewLock by remember { mutableStateOf(false) }
    var showRecoveryManage by remember { mutableStateOf(false) }

    // Always block screenshots and recents preview while Vault is visible.
    DisposableEffect(activity, appSettings.screenshotProtection) {
        val window = activity?.window
        val hadSecure = window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            vm.lock()
            if (!hadSecure && !appSettings.screenshotProtection) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (appSettings.vaultAutoLockOnBackground) {
            vm.lock()
            changingLock = false
        }
    }

    val biometricAvailable = remember(context) { canAuthenticateBiometric(context) }

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                QtTopBar("Vault", onBack) {
                    if (unlocked && !changingLock && !recoveringNewLock) {
                        Box {
                            QtIconButton(QtIcons.MoreVert, "Vault options", { showMenu = true })
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Change lock") },
                                    leadingIcon = { Icon(QtIcons.Lock, null) },
                                    onClick = {
                                        showMenu = false
                                        setupMode = appSettings.vaultAuthMode
                                        changingLock = true
                                    },
                                )
                                if (biometricAvailable) {
                                    DropdownMenuItem(
                                        text = { Text(if (appSettings.vaultBiometricEnabled) "Turn off fingerprint / face" else "Turn on fingerprint / face") },
                                        leadingIcon = { Icon(QtIcons.Shield, null) },
                                        onClick = {
                                            showMenu = false
                                            vm.setBiometricEnabled(!appSettings.vaultBiometricEnabled)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Recovery & backup key") },
                                    leadingIcon = { Icon(QtIcons.Help, null) },
                                    onClick = { showMenu = false; showRecoveryManage = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Lock now") },
                                    leadingIcon = { Icon(QtIcons.Lock, null) },
                                    onClick = { showMenu = false; vm.lock() },
                                )
                            }
                        }
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when {
                    pin == "loading" -> LoadingBox()

                    pin == null -> {
                        VaultAuthPad(
                            title = "Choose a lock for your Vault",
                            mode = setupMode,
                            confirmStep = true,
                            allowModeSwitch = true,
                            onModeChange = { setupMode = it },
                        ) { secret ->
                            pendingSetupSecret = secret
                            true
                        }
                    }

                    recoveringNewLock -> {
                        VaultAuthPad(
                            title = "Create a new Vault lock",
                            mode = setupMode,
                            confirmStep = true,
                            allowModeSwitch = true,
                            onModeChange = { setupMode = it },
                        ) { secret ->
                            vm.changeCredential(secret, setupMode)
                            vm.unlockWithBiometric()
                            recoveringNewLock = false
                            Toast.makeText(context, "New Vault lock saved", Toast.LENGTH_SHORT).show()
                            true
                        }
                    }

                    changingLock -> {
                        VaultAuthPad(
                            title = "Set a new lock",
                            mode = setupMode,
                            confirmStep = true,
                            allowModeSwitch = true,
                            onModeChange = { setupMode = it },
                        ) { secret ->
                            vm.changeCredential(secret, setupMode)
                            changingLock = false
                            Toast.makeText(context, "Vault lock updated", Toast.LENGTH_SHORT).show()
                            true
                        }
                    }

                    !unlocked -> {
                        val onBiometric = if (appSettings.vaultBiometricEnabled && biometricAvailable && activity != null) {
                            {
                                promptDeviceBiometric(
                                    activity = activity,
                                    title = "Unlock DUO Vault",
                                    subtitle = "Verify your identity to access private files",
                                    negativeLabel = "Use lock code",
                                    onSuccess = { vm.unlockWithBiometric() },
                                    onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                                )
                            }
                        } else null
                        val lockLabel = when (appSettings.vaultAuthMode) {
                            VaultAuthMode.PIN -> "Enter PIN to unlock"
                            VaultAuthMode.PATTERN -> "Draw pattern to unlock"
                            VaultAuthMode.NUMERIC -> "Enter numeric code to unlock"
                            VaultAuthMode.PASSWORD -> "Enter password to unlock"
                        }
                        VaultAuthPad(
                            title = lockLabel,
                            mode = appSettings.vaultAuthMode,
                            lockoutUntilMs = appSettings.vaultLockoutUntilMs,
                            autoBiometricPrompt = true,
                            onBiometricClick = onBiometric,
                            onForgotClick = if (vm.hasRecoveryConfigured()) {
                                { showRecoveryPrompt = true }
                            } else null,
                            onComplete = { vm.tryUnlock(it) },
                        )
                    }

                    else -> VaultContent(vm, onOpenPlayer)
                }
            }
        }
    }

    pendingSetupSecret?.let { secret ->
        var question by remember { mutableStateOf("") }
        var answer by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Add backup recovery") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Optional: add a security question if you ever forget your lock. We will also generate a private recovery key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it.take(120) },
                        label = { Text("Security question (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (question.isNotBlank()) {
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it.take(80) },
                            label = { Text("Your answer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.setCredential(secret, setupMode, question, answer) { key ->
                            createdRecoveryKey = key
                        }
                        pendingSetupSecret = null
                    },
                ) { Text("Continue") }
            },
        )
    }

    createdRecoveryKey?.let { key ->
        AlertDialog(
            onDismissRequest = { createdRecoveryKey = null },
            title = { Text("Save your recovery key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Keep this one-time recovery key somewhere safe. You can use it to reset your lock if you forget it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            key,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("DUO Recovery Key", key))
                    Toast.makeText(context, "Recovery key copied", Toast.LENGTH_SHORT).show()
                    createdRecoveryKey = null
                }) { Text("Copy & Done") }
            },
            dismissButton = {
                TextButton(onClick = { createdRecoveryKey = null }) { Text("Done") }
            },
        )
    }

    if (showRecoveryPrompt) {
        VaultRecoveryDialog(
            securityQuestion = appSettings.vaultSecurityQuestion,
            hasRecoveryKey = !appSettings.vaultRecoveryHash.isNullOrBlank(),
            hasSecurityQuestion = appSettings.vaultSecurityQuestion.isNotBlank() && !appSettings.vaultSecurityAnswerHash.isNullOrBlank(),
            lockoutUntilMs = appSettings.vaultLockoutUntilMs,
            onVerify = { vm.tryRecover(it) },
            onRecovered = {
                showRecoveryPrompt = false
                setupMode = appSettings.vaultAuthMode
                recoveringNewLock = true
            },
            onDismiss = { showRecoveryPrompt = false },
        )
    }

    if (showRecoveryManage) {
        var q by remember { mutableStateOf(appSettings.vaultSecurityQuestion) }
        var a by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRecoveryManage = false },
            title = { Text("Recovery & backup key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Update your security question or create a fresh 16-character recovery key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = q,
                        onValueChange = { q = it.take(120) },
                        label = { Text("Security question") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = a,
                        onValueChange = { a = it.take(80) },
                        label = { Text("New answer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PillButton(
                        text = "Generate new recovery key",
                        onClick = {
                            showRecoveryManage = false
                            vm.regenerateRecoveryKey { newKey -> createdRecoveryKey = newKey }
                        },
                        secondary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = q.isNotBlank() && a.isNotBlank(),
                    onClick = {
                        vm.updateSecurityQuestion(q, a) {
                            Toast.makeText(context, "Security question updated", Toast.LENGTH_SHORT).show()
                        }
                        showRecoveryManage = false
                    },
                ) { Text("Save question") }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryManage = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun VaultContent(vm: VaultViewModel, onOpenPlayer: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf<DownloadTask?>(null) }
    var previewPhoto by remember { mutableStateOf<DownloadTask?>(null) }
    val types = listOf(ContentType.VIDEO, ContentType.AUDIO, ContentType.IMAGE)

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            vm.importFromUris(uris) { count ->
                Toast.makeText(
                    context,
                    if (count > 0) "Imported $count item${if (count == 1) "" else "s"} into Vault" else "Could not import selected files",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                listOf("Video", "Music", "Photo").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
            }
            val list = items.filter { it.type == types[tab] || (tab == 2 && it.type == ContentType.OTHER) }
            if (list.isEmpty()) {
                EmptyBox(
                    "Keep your private files here",
                    "Tap + Import below to add videos, music, or photos directly,\nor lock downloads from the Player library.",
                    Modifier.fillMaxSize(),
                    QtIcons.Lock,
                )
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp),
                ) {
                    items(list, key = { it.id }) { t ->
                        val protectedItem = remember(t.id, t.filePath) { vm.isEncrypted(t) }
                        val ex = LocalQtExtras.current
                        Row(
                            Modifier
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                                .fillMaxWidth()
                                .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.REGULAR)
                                .combinedClickable(
                                    onClick = {
                                        when (t.type) {
                                            ContentType.VIDEO, ContentType.AUDIO -> {
                                                vm.play(t)
                                                onOpenPlayer()
                                            }
                                            ContentType.IMAGE -> previewPhoto = t
                                            else -> menu = t
                                        }
                                    },
                                    onLongClick = { menu = t },
                                )
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TaskThumb(t, Modifier.width(106.dp).aspectRatio(16f / 9f))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(t.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (protectedItem) "${Format.bytes(t.totalBytes)} · Protected" else Format.bytes(t.totalBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (protectedItem) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            QtIconButton(QtIcons.LockOpen, "Move out of vault", { vm.unlockItems(listOf(t.id)) }, style = QtIconStyle.TINTED)
                        }
                    }
                }
            }
        }

        PillButton(
            text = "Import",
            onClick = { importPicker.launch(arrayOf("video/*", "audio/*", "image/*")) },
            icon = QtIcons.Add,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 18.dp),
        )
    }

    previewPhoto?.let { photo ->
        var resolvedFile by remember(photo.id) { mutableStateOf<File?>(null) }
        LaunchedEffect(photo.id) {
            resolvedFile = vm.resolvePreviewFile(photo)
        }
        Dialog(
            onDismissRequest = { previewPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    resolvedFile?.let { f ->
                        AsyncImage(f, photo.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } ?: LoadingBox(Modifier.fillMaxSize())
                    Row(
                        Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.58f))
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            photo.title,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                        )
                        QtIconButton(QtIcons.Delete, "Delete", { vm.delete(listOf(photo.id)); previewPhoto = null }, tint = Color.White, style = QtIconStyle.PLAIN)
                        QtIconButton(QtIcons.Close, "Close", { previewPhoto = null }, tint = Color.White, style = QtIconStyle.PLAIN)
                    }
                }
            }
        }
    }

    menu?.let { t ->
        AlertDialog(
            onDismissRequest = { menu = null },
            title = { Text(t.title, maxLines = 2) },
            text = { Text("Move this file back to the Player library, or delete it?") },
            confirmButton = { TextButton(onClick = { vm.unlockItems(listOf(t.id)); menu = null }) { Text("Move out") } },
            dismissButton = {
                TextButton(onClick = { vm.delete(listOf(t.id)); menu = null }) {
                    Icon(QtIcons.Delete, null)
                    Text("Delete")
                }
            },
        )
    }
}

@Composable
fun PinPad(
    title: String,
    confirmStep: Boolean = false,
    lockoutUntilMs: Long = 0L,
    onBiometricClick: (() -> Unit)? = null,
    onComplete: (String) -> Boolean,
) {
    VaultAuthPad(
        title = title,
        mode = VaultAuthMode.PIN,
        confirmStep = confirmStep,
        lockoutUntilMs = lockoutUntilMs,
        onBiometricClick = onBiometricClick,
        onComplete = onComplete,
    )
}
