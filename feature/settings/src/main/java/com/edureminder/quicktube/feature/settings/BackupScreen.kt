package com.edureminder.quicktube.feature.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.common.BackupCrypto
import com.edureminder.quicktube.core.data.BackupFile
import com.edureminder.quicktube.core.data.BackupManager
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BackupBlue = Color(0xFF4C8DFF)
private val BackupGreen = Color(0xFF2FCB7A)
private val BackupAmber = Color(0xFFFFB020)

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val manager = koinInject<BackupManager>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ex = LocalQtExtras.current

    var busy by remember { mutableStateOf(false) }
    var askExportPassphrase by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var pendingPlainJson by remember { mutableStateOf<String?>(null) }
    var pendingImportEncrypted by remember { mutableStateOf<String?>(null) }
    var importPassphrase by remember { mutableStateOf("") }
    var restoredSummary by remember { mutableStateOf<BackupFile?>(null) }

    val dateSlug = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    val createEncryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val payload = pendingPlainJson
        pendingPlainJson = null
        val pass = exportPassphrase
        exportPassphrase = ""
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            runCatching {
                val encrypted = withContext(Dispatchers.Default) { BackupCrypto.encrypt(payload, pass) }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(encrypted) }
                        ?: error("Could not open destination file")
                }
            }.onSuccess {
                Toast.makeText(context, "Encrypted .duobak backup saved", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                Toast.makeText(context, "Export failed: ${err.message ?: "Error"}", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val payload = pendingPlainJson
        pendingPlainJson = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
                        ?: error("Could not open destination file")
                }
            }.onSuccess {
                Toast.makeText(context, "JSON backup saved", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                Toast.makeText(context, "Export failed: ${err.message ?: "Error"}", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val content = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read file")
                }
            }.getOrElse { err ->
                busy = false
                Toast.makeText(context, "Read failed: ${err.message ?: "Error"}", Toast.LENGTH_LONG).show()
                return@launch
            }
            if (BackupCrypto.isEncrypted(content)) {
                busy = false
                importPassphrase = ""
                pendingImportEncrypted = content
            } else {
                runCatching { manager.import(content) }
                    .onSuccess { restoredSummary = it }
                    .onFailure { err ->
                        Toast.makeText(context, err.message ?: "Invalid DUO backup file", Toast.LENGTH_LONG).show()
                    }
                busy = false
            }
        }
    }

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { QtTopBar("Backup & Restore", onBack) },
        ) { pad ->
            LazyColumn(
                Modifier.fillMaxSize().readableWidth().padding(pad),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        intensity = QtGlassIntensity.ELEVATED,
                        tint = ex.brandStart,
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                com.edureminder.quicktube.core.designsystem.IconTile(QtIcons.CloudUpload, tint = ex.brandStart, size = 44.dp)
                                Column {
                                    Text("Encrypted .duobak Vault Backups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Saves playlists, subscriptions, watch history, bookmarks, sites & Liquid Glass settings with AES-256-GCM.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                "Private PINs, cookies, and downloaded media files stay on this device and are never included in backups.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (busy) {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.size(10.dp))
                                    Text("Processing backup…", style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                PillButton(
                                    text = "Export Encrypted Backup (.duobak)",
                                    icon = QtIcons.Lock,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        exportPassphrase = ""
                                        askExportPassphrase = true
                                    },
                                )
                            }
                        }
                    }
                }

                item { GroupLabel("Options") }
                item {
                    QtCard {
                        NavRow(
                            icon = QtIcons.Restore,
                            title = "Restore from backup",
                            summary = "Import a .duobak encrypted file or legacy .json backup",
                            tint = BackupGreen,
                        ) {
                            if (!busy) openBackupLauncher.launch(arrayOf("*/*"))
                        }
                        RowDivider()
                        NavRow(
                            icon = QtIcons.Download,
                            title = "Export plain JSON",
                            summary = "Unencrypted human-readable export for manual editing",
                            tint = BackupBlue,
                        ) {
                            if (!busy) {
                                busy = true
                                scope.launch {
                                    runCatching { manager.export() }
                                        .onSuccess { json ->
                                            pendingPlainJson = json
                                            createJsonLauncher.launch("duo-backup-$dateSlug.json")
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "Could not prepare export", Toast.LENGTH_SHORT).show()
                                        }
                                    busy = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (askExportPassphrase) {
        AlertDialog(
            onDismissRequest = { askExportPassphrase = false },
            title = { Text("Set backup passphrase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You will need this passphrase to decrypt the .duobak file on another phone.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = exportPassphrase,
                        onValueChange = { exportPassphrase = it },
                        label = { Text("Passphrase (min 6 characters)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = exportPassphrase.length >= 6,
                    onClick = {
                        askExportPassphrase = false
                        busy = true
                        scope.launch {
                            runCatching { manager.export() }
                                .onSuccess { json ->
                                    pendingPlainJson = json
                                    createEncryptedLauncher.launch("duo-backup-$dateSlug.duobak")
                                }
                                .onFailure {
                                    Toast.makeText(context, "Could not generate backup", Toast.LENGTH_SHORT).show()
                                }
                            busy = false
                        }
                    },
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { askExportPassphrase = false }) { Text("Cancel") }
            },
        )
    }

    pendingImportEncrypted?.let { payload ->
        AlertDialog(
            onDismissRequest = { pendingImportEncrypted = null },
            title = { Text("Decrypt .duobak backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the passphrase used when this backup was created.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = importPassphrase,
                        onValueChange = { importPassphrase = it },
                        label = { Text("Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = importPassphrase.isNotEmpty(),
                    onClick = {
                        val pass = importPassphrase
                        pendingImportEncrypted = null
                        importPassphrase = ""
                        busy = true
                        scope.launch {
                            runCatching { manager.importEncrypted(payload, pass) }
                                .onSuccess { restoredSummary = it }
                                .onFailure {
                                    Toast.makeText(context, "Wrong passphrase or corrupted backup", Toast.LENGTH_LONG).show()
                                }
                            busy = false
                        }
                    },
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportEncrypted = null }) { Text("Cancel") }
            },
        )
    }

    restoredSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { restoredSummary = null },
            title = { Text("Backup restored") },
            text = { Text("Added from backup: ${summary.summary().ifBlank { "Settings synced" }}.") },
            confirmButton = { TextButton(onClick = { restoredSummary = null }) { Text("Done") } },
        )
    }
}
