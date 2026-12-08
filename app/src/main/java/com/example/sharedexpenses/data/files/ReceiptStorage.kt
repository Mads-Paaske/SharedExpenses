package com.example.sharedexpenses.data.files

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * F08: receipt photos. The picked image is copied into the app's own storage,
 * so it stays available offline (NF03) even if the original photo is deleted.
 */
class ReceiptStorage(private val context: Context) {
    private val folder: File get() = File(context.filesDir, "receipts").apply { mkdirs() }

    /** @return the path of the saved copy, or null if the image could not be read. */
    suspend fun save(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(folder, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            file.absolutePath
        }.getOrNull()
    }
}
