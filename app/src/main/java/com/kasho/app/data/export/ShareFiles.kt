package com.kasho.app.data.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Hands a file the user just made (backup, PDF) to any app they choose — Google Drive, WhatsApp,
 * e-mail, Files… through the Android share sheet. Files live in a private cache folder that is
 * emptied before each new export, and are shared with read-only, per-intent permission.
 */
object ShareFiles {
    fun exportDir(context: Context): File = File(context.cacheDir, "exports").apply { mkdirs() }

    /** Fresh file in the export folder (older exports are removed first). */
    fun newFile(context: Context, name: String): File {
        val dir = exportDir(context)
        dir.listFiles()?.forEach { it.delete() }
        return File(dir, name)
    }

    fun share(context: Context, file: File, mime: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Started from a non-Activity context (e.g. a background helper) a new task is required.
        if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
