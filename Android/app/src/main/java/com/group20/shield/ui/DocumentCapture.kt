package com.group20.shield.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

/**
 * Camera and file-picker plumbing for document capture.
 *
 * Capture is delegated to the installed camera app and the system file picker,
 * so the app needs no camera or storage permission of its own. Temporary page images and viewed PDFs use the app cache. Saved PDFs are sent
 * to the authenticated SHIELD service; temporary copies are cleared on restart.
 */
private fun authority(context: Context): String = "${context.packageName}.files"

/** A fresh cache file for the camera app to write one page into. */
fun newCaptureFile(context: Context): File {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    return File(dir, "page_${System.currentTimeMillis()}.jpg")
}

fun fileUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, authority(context), file)

/** Copies a picked document into the cache, so it can be read later without the grant. */
fun copyPickedFile(context: Context, uri: Uri): File? = runCatching {
    val dir = File(File(context.cacheDir, "picked"), "${System.currentTimeMillis()}").apply { mkdirs() }
    val target = File(dir, displayName(context, uri))
    val input = context.contentResolver.openInputStream(uri) ?: return null
    input.use { source -> target.outputStream().use { sink ->
        val buffer = ByteArray(8192); var total = 0L
        while (true) {
            val count = source.read(buffer); if (count < 0) break
            total += count
            if (total > 20L * 1024 * 1024) { target.delete(); error("PDF exceeds 20 MB") }
            sink.write(buffer, 0, count)
        }
    } }
    if (target.length() == 0L) {
        target.delete()
        null
    } else {
        target
    }
}.getOrNull()

/** The file's own name as the picker shows it, made safe for a file path. */
private fun displayName(context: Context, uri: Uri): String {
    val name = runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()
    val safe = name?.replace(Regex("[^A-Za-z0-9._ -]"), "_")?.trim()?.take(60)
    return if (safe.isNullOrBlank()) "document.pdf" else safe
}

/** Hands a decrypted PDF to whichever viewer is installed. */
fun openPdf(context: Context, file: File, mime: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(fileUri(context, file), mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return runCatching { context.startActivity(intent) }.isSuccess
}

fun humanSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
