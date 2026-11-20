package dev.gaferneira.notificapp.core.ui.utils

import android.content.Context
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.core.rulesharing.RuleFile
import dev.gaferneira.notificapp.core.rulesharing.RuleFileStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import javax.inject.Inject

/** [RuleFileStore] backed by the content resolver (user-chosen documents) and a [FileProvider] cache dir (sharing). */
internal class AndroidRuleFileStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : RuleFileStore {

    override fun writeTo(uri: String, content: String): Result<Unit> = runCatching {
        val stream = context.contentResolver.openOutputStream(uri.toUri(), "wt")
            ?: error("No output stream for $uri")
        stream.use { it.write(content.toByteArray()) }
    }

    override fun writeToShareCache(fileName: String, content: String): Result<String> = runCatching {
        val exportsDir = File(context.cacheDir, "rule-exports").apply { mkdirs() }
        val file = File(exportsDir, fileName).apply { writeText(content) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).toString()
    }

    override fun read(uri: String): Result<String> = runCatching {
        val stream = context.contentResolver.openInputStream(uri.toUri()) ?: error("No input stream for $uri")
        val bytes = stream.use { it.readUpTo(RuleFile.MAX_SIZE_BYTES) } ?: error("File is larger than ${RuleFile.MAX_SIZE_BYTES} bytes")
        bytes.decodeToString()
    }
}

/** Reads up to [maxBytes], returning null (without buffering the rest) if the stream holds more. */
private fun InputStream.readUpTo(maxBytes: Int): ByteArray? {
    val buffer = ByteArrayOutputStream()
    val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val read = read(chunk)
        if (read == -1) break
        if (buffer.size() + read > maxBytes) return null
        buffer.write(chunk, 0, read)
    }
    return buffer.toByteArray()
}
