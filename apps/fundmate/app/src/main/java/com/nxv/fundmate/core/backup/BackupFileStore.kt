package com.nxv.fundmate.core.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes backup files the user picked with the system file picker. */
class BackupFileStore @Inject constructor(@ApplicationContext context: Context) {
    private val resolver = context.contentResolver

    suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot open $uri")
        stream.bufferedWriter().use { it.write(text) }
    }

    suspend fun read(uri: Uri): String = withContext(Dispatchers.IO) {
        val stream = resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        val bytes = stream.use { it.readNBytesCompat(MAX_BYTES + 1) }
        if (bytes.size > MAX_BYTES) throw InvalidBackupException("File too large")
        bytes.toString(Charsets.UTF_8)
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (out.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private companion object {
        /** A backup with years of data is well under 1 MB; refuse anything absurd. */
        const val MAX_BYTES = 20 * 1024 * 1024
        const val BUFFER_SIZE = 8 * 1024
    }
}
