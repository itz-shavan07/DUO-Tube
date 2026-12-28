package com.edureminder.quicktube.feature.tools

import android.app.Application
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edureminder.quicktube.core.common.MediaProbe
import com.edureminder.quicktube.core.data.LibraryRepository
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.media.PlayItem
import com.edureminder.quicktube.core.media.PlayerController
import com.edureminder.quicktube.core.model.ContentType
import com.edureminder.quicktube.core.model.DownloadStatus
import com.edureminder.quicktube.core.model.DownloadTask
import com.edureminder.quicktube.core.model.VaultAuthMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ---------- Recycle bin ----------

class RecycleBinViewModel(private val library: LibraryRepository) : ViewModel() {
    val items = library.trash.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun restore(ids: List<Long>) = viewModelScope.launch { library.restore(ids) }
    fun deleteForever(ids: List<Long>) = viewModelScope.launch { library.deleteForever(ids) }
}

// ---------- Vault ----------

private typealias PinHash = com.edureminder.quicktube.core.common.PinHash

class VaultViewModel(
    private val app: Application,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val player: PlayerController,
    private val vaultCipher: com.edureminder.quicktube.core.data.VaultFileCipher? = null,
) : ViewModel() {
    val items = library.downloads.map { l -> l.filter { it.inVault && it.status == DownloadStatus.COMPLETED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pin = settings.settings.map { it.vaultPin }.stateIn(viewModelScope, SharingStarted.Eagerly, "loading")
    val appSettings = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, com.edureminder.quicktube.core.model.AppSettings())
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked

    fun setPin(p: String) = setCredential(p, VaultAuthMode.PIN, "", "") {}

    fun setCredential(
        secret: String,
        mode: VaultAuthMode,
        question: String,
        answer: String,
        onRecoveryKey: (String) -> Unit,
    ) = viewModelScope.launch {
        val recoveryKey = PinHash.generateRecoveryKey()
        val hashes = withContext(Dispatchers.Default) {
            Triple(
                PinHash.hash(secret),
                PinHash.hash(PinHash.normalizeRecoveryKey(recoveryKey)),
                if (question.isNotBlank() && answer.isNotBlank()) PinHash.hash(PinHash.normalizeAnswer(answer)) else null,
            )
        }
        settings.update {
            it.copy(
                vaultPin = hashes.first,
                vaultAuthMode = mode,
                vaultEncryptFiles = true,
                vaultRecoveryHash = hashes.second,
                vaultSecurityQuestion = question.trim(),
                vaultSecurityAnswerHash = hashes.third,
                vaultFailedAttempts = 0,
                vaultLockoutUntilMs = 0L,
            )
        }
        _unlocked.value = true
        onRecoveryKey(recoveryKey)
    }

    fun changePin(newPin: String) = changeCredential(newPin, appSettings.value.vaultAuthMode)

    fun changeCredential(secret: String, mode: VaultAuthMode) = viewModelScope.launch {
        val hashed = withContext(Dispatchers.Default) { PinHash.hash(secret) }
        settings.update {
            it.copy(
                vaultPin = hashed,
                vaultAuthMode = mode,
                vaultFailedAttempts = 0,
                vaultLockoutUntilMs = 0L,
            )
        }
    }

    fun regenerateRecoveryKey(onKey: (String) -> Unit) = viewModelScope.launch {
        val key = PinHash.generateRecoveryKey()
        val hashed = withContext(Dispatchers.Default) { PinHash.hash(PinHash.normalizeRecoveryKey(key)) }
        settings.update { it.copy(vaultRecoveryHash = hashed) }
        onKey(key)
    }

    fun updateSecurityQuestion(question: String, answer: String, onDone: () -> Unit = {}) = viewModelScope.launch {
        val q = question.trim()
        val hashed = if (q.isNotBlank() && answer.isNotBlank()) {
            withContext(Dispatchers.Default) { PinHash.hash(PinHash.normalizeAnswer(answer)) }
        } else null
        settings.update {
            it.copy(
                vaultSecurityQuestion = if (hashed != null) q else "",
                vaultSecurityAnswerHash = hashed,
            )
        }
        onDone()
    }

    fun remainingLockoutMs(nowMs: Long = System.currentTimeMillis()): Long =
        (appSettings.value.vaultLockoutUntilMs - nowMs).coerceAtLeast(0L)

    fun hasRecoveryConfigured(): Boolean {
        val s = appSettings.value
        return !s.vaultRecoveryHash.isNullOrBlank() ||
            (s.vaultSecurityQuestion.isNotBlank() && !s.vaultSecurityAnswerHash.isNullOrBlank())
    }

    fun tryUnlock(p: String): Boolean {
        val now = System.currentTimeMillis()
        if (remainingLockoutMs(now) > 0L) return false
        val stored = pin.value
        val ok = PinHash.matches(p, stored)
        if (ok) {
            _unlocked.value = true
            val needsUpgrade = stored != null && !PinHash.isStrongHash(stored)
            viewModelScope.launch {
                settings.update {
                    it.copy(
                        vaultPin = if (needsUpgrade) PinHash.hash(p) else it.vaultPin,
                        vaultFailedAttempts = 0,
                        vaultLockoutUntilMs = 0L,
                    )
                }
            }
            return true
        }
        recordFailedAttempt(now)
        return false
    }

    fun tryRecover(input: String): Boolean {
        val now = System.currentTimeMillis()
        if (remainingLockoutMs(now) > 0L) return false
        val s = appSettings.value
        val matchesKey = !s.vaultRecoveryHash.isNullOrBlank() &&
            PinHash.matches(PinHash.normalizeRecoveryKey(input), s.vaultRecoveryHash)
        val matchesAnswer = !s.vaultSecurityAnswerHash.isNullOrBlank() &&
            PinHash.matches(PinHash.normalizeAnswer(input), s.vaultSecurityAnswerHash)
        if (matchesKey || matchesAnswer) {
            viewModelScope.launch {
                settings.update { it.copy(vaultFailedAttempts = 0, vaultLockoutUntilMs = 0L) }
            }
            return true
        }
        recordFailedAttempt(now)
        return false
    }

    private fun recordFailedAttempt(now: Long) {
        val nextAttempts = appSettings.value.vaultFailedAttempts + 1
        val cooldown = PinHash.lockoutDurationMs(nextAttempts)
        viewModelScope.launch {
            settings.update {
                it.copy(
                    vaultFailedAttempts = nextAttempts,
                    vaultLockoutUntilMs = if (cooldown > 0L) now + cooldown else 0L,
                )
            }
        }
    }

    fun unlockWithBiometric() {
        _unlocked.value = true
        viewModelScope.launch {
            settings.update { it.copy(vaultFailedAttempts = 0, vaultLockoutUntilMs = 0L) }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        settings.update { it.copy(vaultBiometricEnabled = enabled) }
    }

    fun setVaultEncryption(enabled: Boolean) = viewModelScope.launch {
        settings.update { it.copy(vaultEncryptFiles = enabled) }
    }

    fun isEncrypted(task: DownloadTask): Boolean =
        task.filePath.endsWith(".duovlt") || vaultCipher?.isEncryptedFile(File(task.filePath)) == true

    fun clearTempPlayback() {
        runCatching { File(app.cacheDir, "vault_play").deleteRecursively() }
        runCatching { File(app.cacheDir, "vault_import").deleteRecursively() }
    }

    fun lock() {
        _unlocked.value = false
        clearTempPlayback()
    }

    fun unlockItems(ids: List<Long>) = viewModelScope.launch { library.setVault(ids, false) }
    fun delete(ids: List<Long>) = viewModelScope.launch { library.moveToTrash(ids) }

    fun importFromUris(uris: List<Uri>, done: (Int) -> Unit) = viewModelScope.launch {
        if (uris.isEmpty()) {
            done(0)
            return@launch
        }
        val imported = withContext(Dispatchers.IO) {
            val stageDir = File(app.cacheDir, "vault_import").apply { mkdirs() }
            var count = 0
            val importedIds = mutableListOf<Long>()
            uris.forEachIndexed { idx, uri ->
                runCatching {
                    val name = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}_$idx"
                    val safeName = name.replace(Regex("""[\\/:*?"<>|]"""), "_").ifBlank { "vault_item_$idx" }
                    val mime = resolveMime(uri, safeName)
                    val staged = File(stageDir, "${System.currentTimeMillis()}_${idx}_$safeName")
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        staged.outputStream().use { out -> input.copyTo(out, 1 shl 16) }
                    } ?: return@forEachIndexed
                    if (!staged.exists() || staged.length() <= 0L) {
                        staged.delete()
                        return@forEachIndexed
                    }
                    val contentType = resolveContentType(mime, safeName)
                    val durationSec = if (contentType == ContentType.VIDEO || contentType == ContentType.AUDIO) {
                        MediaProbe.durationSec(staged.absolutePath)
                    } else 0L
                    val title = safeName.substringBeforeLast('.').ifBlank { safeName }
                    val now = System.currentTimeMillis()
                    val taskId = library.addLocalFile(
                        DownloadTask(
                            title = title,
                            pageUrl = null,
                            sourceHost = "Device",
                            thumbnail = null,
                            url = staged.toURI().toString(),
                            audioUrl = null,
                            filePath = staged.absolutePath,
                            mimeType = mime,
                            type = contentType,
                            quality = null,
                            totalBytes = staged.length(),
                            downloadedBytes = staged.length(),
                            status = DownloadStatus.COMPLETED,
                            durationSec = durationSec,
                            createdAt = now,
                            completedAt = now,
                            inVault = false,
                        ),
                    )
                    importedIds += taskId
                    count++
                }
            }
            if (importedIds.isNotEmpty()) {
                library.setVault(importedIds, true)
            }
            stageDir.deleteRecursively()
            count
        }
        done(imported)
    }

    suspend fun resolvePreviewFile(task: DownloadTask): File = withContext(Dispatchers.IO) {
        val src = File(task.filePath)
        if (vaultCipher?.isEncryptedFile(src) == true) {
            val tmpDir = File(app.cacheDir, "vault_play").apply { mkdirs() }
            val plainName = src.name.removeSuffix(".duovlt").ifBlank { "media_${task.id}" }
            val dst = File(tmpDir, "${task.id}_$plainName")
            if (dst.exists() || vaultCipher.decryptInto(src, dst)) dst else src
        } else {
            src
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    private fun resolveMime(uri: Uri, name: String): String {
        val fromResolver = app.contentResolver.getType(uri)?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
        if (fromResolver != null) return fromResolver
        val ext = name.substringAfterLast('.', "").lowercase()
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        return when (ext) {
            "mp4", "mkv", "webm", "mov", "3gp", "ts" -> "video/mp4"
            "mp3", "m4a", "aac", "opus", "ogg", "wav", "flac" -> "audio/mp4"
            "jpg", "jpeg", "png", "webp", "gif", "heic" -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }

    private fun resolveContentType(mime: String, name: String): ContentType {
        val byMime = ContentType.fromMime(mime)
        if (byMime != ContentType.OTHER) return byMime
        return when (name.substringAfterLast('.', "").lowercase()) {
            "mp4", "mkv", "webm", "mov", "3gp", "ts" -> ContentType.VIDEO
            "mp3", "m4a", "aac", "opus", "ogg", "wav", "flac" -> ContentType.AUDIO
            "jpg", "jpeg", "png", "webp", "gif", "heic" -> ContentType.IMAGE
            else -> ContentType.OTHER
        }
    }

    fun play(task: DownloadTask) {
        viewModelScope.launch {
            val list = items.value.filter { it.type == task.type }
            val resolved = withContext(Dispatchers.IO) {
                val tmpDir = File(app.cacheDir, "vault_play").apply { mkdirs() }
                list.map { item ->
                    val src = File(item.filePath)
                    val playFile = if (vaultCipher?.isEncryptedFile(src) == true) {
                        val plainName = src.name.removeSuffix(".duovlt").ifBlank { "media_${item.id}" }
                        val dst = File(tmpDir, "${item.id}_$plainName")
                        if (dst.exists() || vaultCipher.decryptInto(src, dst)) dst else src
                    } else {
                        src
                    }
                    PlayItem(
                        "dl:${item.id}",
                        playFile.toURI().toString(),
                        item.title,
                        item.sourceHost.orEmpty(),
                        item.thumbnail,
                        item.type == ContentType.VIDEO,
                    )
                }
            }
            player.play(resolved, list.indexOf(task).coerceAtLeast(0))
        }
    }
}

// ---------- WhatsApp status saver ----------

data class StatusFile(val name: String, val uri: Uri, val isVideo: Boolean, val modified: Long, val size: Long)

class StatusSaverViewModel(
    private val app: Application,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
) : AndroidViewModel(app) {
    private val _statuses = MutableStateFlow<List<StatusFile>>(emptyList())
    val statuses: StateFlow<List<StatusFile>> = _statuses
    private val _needsAccess = MutableStateFlow(false)
    val needsAccess: StateFlow<Boolean> = _needsAccess
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading
    private val prefs = app.getSharedPreferences("status_saver", 0)

    /** Folder URIs WhatsApp (and WhatsApp Business) keep statuses in on Android 11+. */
    val initialTreeUri: Uri = Uri.parse(
        "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2F.Statuses",
    )
    val businessTreeUri: Uri = Uri.parse(
        "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fmedia%2Fcom.whatsapp.w4b%2FWhatsApp%20Business%2FMedia%2F.Statuses",
    )

    private fun isSupportedVideo(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXT
    }

    private fun isSupportedImage(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in IMAGE_EXT
    }

    fun refresh() = viewModelScope.launch {
        _loading.value = true
        val list = withContext(Dispatchers.IO) {
            val found = mutableListOf<StatusFile>()
            if (Build.VERSION.SDK_INT >= 30) {
                val saved = prefs.getString("tree", null)?.let(Uri::parse)
                val granted = saved != null && app.contentResolver.persistedUriPermissions.any { it.uri == saved && it.isReadPermission }
                if (!granted) { _needsAccess.value = true; return@withContext emptyList() }
                _needsAccess.value = false
                DocumentFile.fromTreeUri(app, saved!!)?.listFiles()?.forEach { f ->
                    val n = f.name ?: return@forEach
                    if (n.startsWith(".")) return@forEach
                    val video = isSupportedVideo(n)
                    if (video || isSupportedImage(n)) {
                        found += StatusFile(n, f.uri, video, f.lastModified(), f.length())
                    }
                }
            } else {
                listOf("WhatsApp/Media/.Statuses", "Android/media/com.whatsapp/WhatsApp/Media/.Statuses", "WhatsApp Business/Media/.Statuses")
                    .map { File(Environment.getExternalStorageDirectory(), it) }
                    .flatMap { it.listFiles()?.toList().orEmpty() }
                    .filter { it.isFile && !it.name.startsWith(".") }
                    .forEach { f ->
                        val video = isSupportedVideo(f.name)
                        if (video || isSupportedImage(f.name)) {
                            found += StatusFile(f.name, Uri.fromFile(f), video, f.lastModified(), f.length())
                        }
                    }
            }
            found.sortedByDescending { it.modified }
        }
        _statuses.value = list
        _loading.value = false
    }

    fun onTreeGranted(uri: Uri) {
        app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        prefs.edit().putString("tree", uri.toString()).apply()
        refresh()
    }

    fun mimeFor(file: StatusFile): String {
        val ext = file.name.substringAfterLast('.', "").lowercase()
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        return if (file.isVideo) "video/mp4" else "image/jpeg"
    }

    fun save(file: StatusFile, done: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val mime = mimeFor(file)
                val downloadRoot = settings.current().downloadDir
                val statusDir = File(downloadRoot, "Status")
                val directSuccess = runCatching {
                    statusDir.mkdirs()
                    val target = uniqueFile(statusDir, file.name)
                    app.contentResolver.openInputStream(file.uri)!!.use { input ->
                        target.outputStream().use { input.copyTo(it, 1 shl 16) }
                    }
                    if (!target.exists() || target.length() <= 0L) error("empty status save")
                    android.media.MediaScannerConnection.scanFile(app, arrayOf(target.absolutePath), arrayOf(mime), null)
                    val dur = if (file.isVideo) MediaProbe.durationSec(target.absolutePath) else 0L
                    library.addLocalFile(
                        DownloadTask(
                            title = "Status " + target.nameWithoutExtension,
                            pageUrl = null,
                            sourceHost = "WhatsApp",
                            thumbnail = null,
                            url = file.uri.toString(),
                            audioUrl = null,
                            filePath = target.absolutePath,
                            mimeType = mime,
                            type = ContentType.fromMime(mime),
                            quality = null,
                            totalBytes = target.length(),
                            downloadedBytes = target.length(),
                            durationSec = dur,
                            status = DownloadStatus.COMPLETED,
                            completedAt = System.currentTimeMillis(),
                        ),
                    )
                }.isSuccess

                if (directSuccess) return@runCatching true

                // Scoped Storage fallback for Android 10+ when direct File access is restricted.
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (file.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    if (file.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val relDir = if (file.isVideo) "${Environment.DIRECTORY_MOVIES}/DUO-Tube Status" else "${Environment.DIRECTORY_PICTURES}/DUO-Tube Status"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val inserted = app.contentResolver.insert(collection, values) ?: error("MediaStore insert failed")
                app.contentResolver.openInputStream(file.uri)!!.use { input ->
                    app.contentResolver.openOutputStream(inserted)!!.use { out -> input.copyTo(out, 1 shl 16) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    app.contentResolver.update(inserted, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                }
                library.addLocalFile(
                    DownloadTask(
                        title = "Status " + file.name.substringBeforeLast('.'),
                        pageUrl = null,
                        sourceHost = "WhatsApp",
                        thumbnail = null,
                        url = file.uri.toString(),
                        audioUrl = null,
                        filePath = inserted.toString(),
                        mimeType = mime,
                        type = ContentType.fromMime(mime),
                        quality = null,
                        totalBytes = file.size.coerceAtLeast(0L),
                        downloadedBytes = file.size.coerceAtLeast(0L),
                        status = DownloadStatus.COMPLETED,
                        completedAt = System.currentTimeMillis(),
                    ),
                )
                true
            }.isSuccess
        }
        done(ok)
    }

    fun prepareShareUri(file: StatusFile, onReady: (Uri?, String) -> Unit) = viewModelScope.launch {
        val mime = mimeFor(file)
        if (file.uri.scheme == "content") {
            onReady(file.uri, mime)
            return@launch
        }
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(file.uri.path ?: return@runCatching null)
                val uri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", f)
                uri
            }.getOrNull() ?: runCatching {
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (file.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    if (file.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val relDir = if (file.isVideo) "${Environment.DIRECTORY_MOVIES}/DUO-Tube Status" else "${Environment.DIRECTORY_PICTURES}/DUO-Tube Status"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val inserted = app.contentResolver.insert(collection, values) ?: return@runCatching null
                app.contentResolver.openInputStream(file.uri)!!.use { input ->
                    app.contentResolver.openOutputStream(inserted)!!.use { out -> input.copyTo(out, 1 shl 16) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    app.contentResolver.update(inserted, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                }
                inserted
            }.getOrNull()
        }
        onReady(resolved, mime)
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        val stem = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var idx = 1
        while (f.exists()) {
            f = File(dir, if (ext.isEmpty()) "$stem ($idx)" else "$stem ($idx).$ext")
            idx++
        }
        return f
    }

    companion object {
        private val VIDEO_EXT = setOf("mp4", "mkv", "webm", "3gp", "mov")
        private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp")
    }
}

// ---------- Large files ----------

data class LargeFile(val id: Long, val uri: Uri, val name: String, val size: Long, val mime: String, val path: String?)

class LargeFilesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _files = MutableStateFlow<List<LargeFile>?>(null)
    val files: StateFlow<List<LargeFile>?> = _files

    fun scan(minBytes: Long = 10L * 1024 * 1024) = viewModelScope.launch {
        _files.value = null
        _files.value = withContext(Dispatchers.IO) {
            val out = mutableListOf<LargeFile>()
            val collections = listOf(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            )
            for (c in collections) runCatching {
                app.contentResolver.query(
                    c, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.DATA),
                    "${MediaStore.MediaColumns.SIZE} >= ?", arrayOf(minBytes.toString()), "${MediaStore.MediaColumns.SIZE} DESC",
                )?.use { cur ->
                    while (cur.moveToNext()) {
                        val id = cur.getLong(0)
                        out += LargeFile(id, ContentUris.withAppendedId(c, id), cur.getString(1) ?: "file", cur.getLong(2), cur.getString(3) ?: "", cur.getString(4))
                    }
                }
            }
            out.sortedByDescending { it.size }
        }
    }

    fun removeLocal(uris: Set<Uri>) { _files.value = _files.value?.filterNot { it.uri in uris } }
}

// ---------- App uninstaller ----------

data class AppEntry(val packageName: String, val label: String, val version: String, val installed: Long, val apkSize: Long)

class AppManagerViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps: StateFlow<List<AppEntry>?> = _apps

    fun load() = viewModelScope.launch {
        _apps.value = withContext(Dispatchers.IO) {
            val pm = app.packageManager
            pm.getInstalledApplications(0)
                .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != app.packageName }
                .map { ai ->
                    val pi = runCatching { pm.getPackageInfo(ai.packageName, 0) }.getOrNull()
                    AppEntry(ai.packageName, ai.loadLabel(pm).toString(), pi?.versionName.orEmpty(), pi?.firstInstallTime ?: 0, File(ai.sourceDir).length())
                }
                .sortedBy { it.label.lowercase() }
        }
    }
}

// ---------- Storage clean ----------

data class CleanItem(val key: String, val title: String, val description: String, val bytes: Long)

class StorageCleanViewModel(
    private val app: Application,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
) : AndroidViewModel(app) {
    private val _items = MutableStateFlow<List<CleanItem>?>(null)
    val items: StateFlow<List<CleanItem>?> = _items
    val storage = MutableStateFlow(0L to 0L)

    fun scan() = viewModelScope.launch {
        _items.value = null
        _items.value = withContext(Dispatchers.IO) {
            val st = StatFs(Environment.getExternalStorageDirectory().path)
            storage.value = (st.totalBytes - st.availableBytes) to st.totalBytes
            val cache = dirSize(app.cacheDir) + (app.externalCacheDir?.let(::dirSize) ?: 0)
            val dir = File(settings.current().downloadDir)
            val activeParts = library.downloads.let { flow ->
                flow.first().filter { it.status != DownloadStatus.COMPLETED }.flatMap { listOf(it.filePath + ".part", it.filePath + ".audio.part") }.toSet()
            }
            val leftovers = dir.listFiles()?.filter { it.name.endsWith(".part") && it.absolutePath !in activeParts }.orEmpty()
            val trash = library.trash.first().sumOf { File(it.filePath).length() }
            listOf(
                CleanItem("cache", "App cache", "Thumbnails and temporary data", cache),
                CleanItem("parts", "Unfinished download leftovers", "Pieces of cancelled downloads", leftovers.sumOf { it.length() }),
                CleanItem("trash", "Recycle bin", "Deleted downloads kept for 30 days", trash),
            )
        }
    }

    fun clean(keys: Set<String>, done: () -> Unit) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            if ("cache" in keys) { app.cacheDir.deleteRecursively(); app.externalCacheDir?.deleteRecursively() }
            if ("parts" in keys) {
                val active = library.downloads.first().filter { it.status != DownloadStatus.COMPLETED }
                    .flatMap { listOf(it.filePath + ".part", it.filePath + ".audio.part") }.toSet()
                File(settings.current().downloadDir).listFiles()?.filter { it.name.endsWith(".part") && it.absolutePath !in active }?.forEach { it.delete() }
            }
            if ("trash" in keys) library.deleteForever(library.trash.first().map { it.id })
        }
        scan()
        done()
    }

    private fun dirSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it) } ?: 0
}

