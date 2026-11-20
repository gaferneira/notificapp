package dev.gaferneira.notificapp.core.ui.utils

import android.content.Context
import android.provider.DocumentsContract
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.core.backup.BackupFileStore
import timber.log.Timber
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

/** [BackupFileStore] backed by the content resolver. */
internal class AndroidBackupFileStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : BackupFileStore {

    override fun openOutput(uri: String): Result<OutputStream> = runCatching {
        context.contentResolver.openOutputStream(uri.toUri(), "wt") ?: error("No output stream for $uri")
    }

    override fun openInput(uri: String): Result<InputStream> = runCatching {
        context.contentResolver.openInputStream(uri.toUri()) ?: error("No input stream for $uri")
    }

    @Suppress("TooGenericExceptionCaught") // best-effort cleanup: providers throw anything
    override fun delete(uri: String) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, uri.toUri())
        } catch (e: Exception) {
            Timber.w(e, "Could not delete partial backup")
        }
    }
}
