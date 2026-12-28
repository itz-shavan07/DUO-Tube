package com.edureminder.quicktube.feature.library

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.edureminder.quicktube.core.model.DownloadTask
import java.io.File

object FileActions {
    private fun uriOrNull(context: Context, path: String) =
        runCatching { FileProvider.getUriForFile(context, context.packageName + ".files", File(path)) }.getOrNull()

    fun share(context: Context, tasks: List<DownloadTask>) {
        val files = tasks.filter { !it.inVault && File(it.filePath).exists() }
        if (files.isEmpty()) { Toast.makeText(context, "File not found or locked in Vault", Toast.LENGTH_SHORT).show(); return }
        val uris = files.mapNotNull { uriOrNull(context, it.filePath) }
        if (uris.isEmpty()) { Toast.makeText(context, "This file cannot be shared from its current folder", Toast.LENGTH_SHORT).show(); return }
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND)
            .setType(files[0].mimeType)
            .putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType("*/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share"))
    }

    fun openWith(context: Context, task: DownloadTask) {
        if (task.inVault) { Toast.makeText(context, "Unlock this file from Vault first", Toast.LENGTH_SHORT).show(); return }
        val fileUri = uriOrNull(context, task.filePath)
        if (fileUri == null) { Toast.makeText(context, "This file cannot be opened from its current folder", Toast.LENGTH_SHORT).show(); return }
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(fileUri, task.mimeType)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
        }
    }
}
