package com.edureminder.quicktube.feature.tools

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.ContentType
import com.edureminder.quicktube.core.model.DownloadTask
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.LoadingBox
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun VaultScreen(onBack: () -> Unit, onOpenPlayer: () -> Unit) {
    val vm = koinViewModel<VaultViewModel>()
    val pin by vm.pin.collectAsStateWithLifecycle()
    val appSettings by vm.appSettings.collectAsStateWithLifecycle()
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showMenu by remember { mutableStateOf(false) }
    var changingPin by remember { mutableStateOf(false) }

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
            changingPin = false
        }
    }

    val biometricAvailable = remember(context) { canAuthenticateBiometric(context) }

    QtGlassBackdrop {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QtTopBar("Vault", onBack) {
                if (unlocked && !changingPin) {
                    Box {
                        QtIconButton(QtIcons.MoreVert, "Vault options", { showMenu = true })
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Change PIN") },
                                leadingIcon = { Icon(QtIcons.Lock, null) },
                                onClick = { showMenu = false; changingPin = true },
                            )
                            if (biometricAvailable) {
                                DropdownMenuItem(
                                    text = { Text(if (appSettings.vaultBiometricEnabled) "Disable biometric unlock" else "Enable biometric unlock") },
                                    leadingIcon = { Icon(QtIcons.Shield, null) },
                                    onClick = {
                                        showMenu = false
                                        vm.setBiometricEnabled(!appSettings.vaultBiometricEnabled)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (appSettings.vaultEncryptFiles) "Disable AES file encryption" else "Encrypt new files (AES-256)") },
                                leadingIcon = { Icon(QtIcons.Shield, null) },
                                onClick = {
                                    showMenu = false
                                    val next = !appSettings.vaultEncryptFiles
                                    vm.setVaultEncryption(next)
                                    Toast.makeText(
                                        context,
                                        if (next) "Newly vaulted files (<=24 MB) will be AES-256-GCM encrypted" else "New files will move unencrypted",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                },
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
                pin == null -> PinPad("Create a 4-digit PIN", confirmStep = true) { vm.setPin(it); true }
                changingPin -> PinPad("Enter a new 4-digit PIN", confirmStep = true) {
                    vm.changePin(it)
                    changingPin = false
                    Toast.makeText(context, "Vault PIN updated", Toast.LENGTH_SHORT).show()
                    true
                }
                !unlocked -> {
                    val onBiometric = if (appSettings.vaultBiometricEnabled && biometricAvailable && activity != null) {
                        {
                            promptBiometricUnlock(
                                activity = activity,
                                onSuccess = { vm.unlockWithBiometric() },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                            )
                        }
                    } else null
                    PinPad(
                        title = "Enter PIN",
                        lockoutUntilMs = appSettings.vaultLockoutUntilMs,
                        onBiometricClick = onBiometric,
                        onComplete = { vm.tryUnlock(it) },
                    )
                }
                else -> VaultContent(vm, onOpenPlayer)
            }
        }
    }
    }
}

@Composable
private fun VaultContent(vm: VaultViewModel, onOpenPlayer: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf<DownloadTask?>(null) }
    val types = listOf(ContentType.VIDEO, ContentType.AUDIO, ContentType.IMAGE)
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab) {
            listOf("Video", "Music", "Photo").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        val list = items.filter { it.type == types[tab] || (tab == 2 && it.type == ContentType.OTHER) }
        if (list.isEmpty()) EmptyBox("Keep your private files here", "Files in Vault won't be seen in Play tab.\nUse “Lock into Vault” from a file's menu.",
            Modifier.fillMaxSize(), QtIcons.Lock)
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
            items(list, key = { it.id }) { t ->
                val encrypted = remember(t.id, t.filePath) { vm.isEncrypted(t) }
                val ex = LocalQtExtras.current
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 5.dp).fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(ex.cardRadius), QtGlassIntensity.REGULAR)
                        .combinedClickable(onClick = {
                            if (t.type == ContentType.VIDEO || t.type == ContentType.AUDIO) { vm.play(t); onOpenPlayer() } else menu = t
                        }, onLongClick = { menu = t }).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TaskThumb(t, Modifier.width(106.dp).aspectRatio(16f / 9f))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(t.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (encrypted) "${Format.bytes(t.totalBytes)} · AES-256" else Format.bytes(t.totalBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (encrypted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    QtIconButton(QtIcons.LockOpen, "Move out of vault", { vm.unlockItems(listOf(t.id)) }, style = com.edureminder.quicktube.core.designsystem.QtIconStyle.TINTED)
                }
            }
        }
    }
    menu?.let { t ->
        AlertDialog(
            onDismissRequest = { menu = null },
            title = { Text(t.title, maxLines = 2) },
            text = { Text("Move this file back to the Play tab, or delete it?") },
            confirmButton = { TextButton(onClick = { vm.unlockItems(listOf(t.id)); menu = null }) { Text("Unlock") } },
            dismissButton = {
                TextButton(onClick = { vm.delete(listOf(t.id)); menu = null }) {
                    Icon(QtIcons.Delete, null); Text("Delete")
                }
            },
        )
    }
}

/** Numeric iOS Passcode Liquid Glass keypad with optional confirmation, brute-force cooldown, and biometric trigger. */
@Composable
fun PinPad(
    title: String,
    confirmStep: Boolean = false,
    lockoutUntilMs: Long = 0L,
    onBiometricClick: (() -> Unit)? = null,
    onComplete: (String) -> Boolean,
) {
    val ex = LocalQtExtras.current
    var entered by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = !confirmStep && remainingSec > 0L

    LaunchedEffect(lockoutUntilMs) {
        while (System.currentTimeMillis() < lockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    fun press(d: String) {
        if (isLockedOut || entered.length >= 4) return
        entered += d
        error = null
        if (entered.length == 4) {
            if (confirmStep && first == null) { first = entered; entered = "" }
            else if (confirmStep && first != entered) { error = "PINs don't match"; first = null; entered = "" }
            else if (!onComplete(entered)) { error = "Wrong PIN"; entered = "" }
        }
    }

    val statusText = when {
        isLockedOut -> "Too many attempts · Try again in ${remainingSec}s"
        error != null -> error!!
        else -> " "
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(64.dp).liquidGlass(CircleShape, QtGlassIntensity.ELEVATED, tint = ex.brandStart),
            contentAlignment = Alignment.Center,
        ) {
            Icon(QtIcons.Lock, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            if (confirmStep && first != null) "Confirm your PIN" else title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(statusText, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) { i ->
                val filled = i < entered.length
                Box(
                    Modifier.size(16.dp)
                        .then(
                            if (filled) Modifier.shadow(10.dp, CircleShape, ambientColor = ex.brandStart, spotColor = ex.brandStart)
                                .clip(CircleShape).background(ex.brand)
                            else Modifier.clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f))
                                .border(1.2.dp, Color.White.copy(alpha = if (ex.isDark) 0.32f else 0.7f), CircleShape),
                        ),
                )
            }
        }
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "<")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.padding(vertical = 7.dp)) {
                row.forEach { k ->
                    if (k.isEmpty()) {
                        Spacer(Modifier.size(72.dp))
                    } else {
                        Box(
                            Modifier.size(72.dp)
                                .liquidGlass(CircleShape, QtGlassIntensity.ELEVATED)
                                .pressable(enabled = !isLockedOut, scaleDown = 0.90f, haptic = true) {
                                    if (k == "<") entered = entered.dropLast(1) else press(k)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (k == "<") Icon(QtIcons.Backspace, "Delete", tint = MaterialTheme.colorScheme.onSurface)
                            else Text(k, fontSize = 26.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        if (onBiometricClick != null) {
            Spacer(Modifier.height(14.dp))
            PillButton(
                "Unlock with biometrics",
                onClick = onBiometricClick,
                icon = QtIcons.Shield,
                secondary = true,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun canAuthenticateBiometric(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val bm = context.getSystemService(BiometricManager::class.java) ?: return false
    val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
    } else {
        @Suppress("DEPRECATION")
        bm.canAuthenticate()
    }
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun promptBiometricUnlock(
    activity: Activity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val executor = ContextCompat.getMainExecutor(activity)
    val builder = BiometricPrompt.Builder(activity)
        .setTitle("Unlock DUO Vault")
        .setSubtitle("Verify your identity to access private files")
        .setNegativeButton("Use PIN", executor) { _, _ -> }
    val prompt = builder.build()
    prompt.authenticate(
        CancellationSignal(),
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                ) {
                    onError(errString?.toString() ?: "Biometric authentication failed")
                }
            }
        },
    )
}
