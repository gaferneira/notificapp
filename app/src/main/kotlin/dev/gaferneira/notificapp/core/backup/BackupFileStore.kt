package dev.gaferneira.notificapp.core.backup

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** File extension and MIME type of a Notificapp backup (see `docs/specs/backup/spec.md`). */
object BackupFile {
    const val EXTENSION = "notificapp-backup"
    const val MIME_TYPE = "application/vnd.notificapp.backup"

    fun suggestedFileName(timestampLabel: String): String = "notificapp-$timestampLabel.$EXTENSION"

    /** Whether an incoming intent describes a backup (by MIME type or by file name), as opposed to a rules file. */
    fun isBackup(mimeType: String?, uri: String?): Boolean {
        if (mimeType == MIME_TYPE) return true
        val name = uri?.substringBefore('?')?.lowercase().orEmpty()
        return name.endsWith(".$EXTENSION")
    }
}

/** Access to user-chosen documents (`CreateDocument` / `OpenDocument` results, incoming VIEW/SEND uris). */
interface BackupFileStore {
    /** Opens the destination [uri] for writing (truncating). */
    fun openOutput(uri: String): Result<OutputStream>

    /** Opens the document [uri] for reading. */
    fun openInput(uri: String): Result<InputStream>

    /** Best-effort removal of a half-written destination after a failed backup. */
    fun delete(uri: String)
}

/**
 * Hand-off of a backup opened from outside the app (Files app, share sheet) to the Backup screen,
 * which keeps it as the file to restore. Buffered, so a uri posted before the screen exists is
 * delivered once it starts collecting. Same mechanism as the rules-file inbox.
 */
@Singleton
class ExternalBackupFileInbox @Inject constructor() {
    private val channel = Channel<String>(Channel.BUFFERED)

    val uris: Flow<String> = channel.receiveAsFlow()

    fun offer(uri: String) {
        channel.trySend(uri)
    }
}
