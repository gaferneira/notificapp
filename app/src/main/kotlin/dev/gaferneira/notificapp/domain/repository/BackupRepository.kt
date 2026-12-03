package dev.gaferneira.notificapp.domain.repository

import dev.gaferneira.notificapp.domain.model.BackupEnvelope
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.domain.model.BackupProgress
import dev.gaferneira.notificapp.domain.model.BackupProtection
import java.io.InputStream
import java.io.OutputStream

/**
 * Full-app backup (encrypted by default, unencrypted only on explicit opt-out) and restore. Failures are typed
 * ([dev.gaferneira.notificapp.core.backup.BackupFailure]) inside the returned `Result` (ADR 006).
 *
 * Streams are owned by the caller (opened from a user-chosen document); implementations close the
 * output stream they are given (the encryption layer needs to write the final chunk).
 */
interface BackupRepository {

    /** Row counts and a rough size of the history that "Include history" would add. */
    suspend fun estimateHistory(): Result<BackupHistoryEstimate>

    /**
     * Writes a backup of rules, webhooks (with secrets), preferences and monitored apps (plus the
     * history when [includeHistory]) to [output], protected as [protection]. Fails with
     * `BackupFailure.InvalidHint` before writing anything when the hint is too long or contains the password.
     */
    suspend fun createBackup(
        output: OutputStream,
        protection: BackupProtection,
        includeHistory: Boolean,
        onProgress: (BackupProgress) -> Unit = {},
    ): Result<BackupManifest>

    /** Reads only the plaintext header: whether the backup is encrypted and its password hint. No password needed. */
    suspend fun readEnvelope(input: InputStream): Result<BackupEnvelope>

    /**
     * Decrypts just enough of [input] to read its manifest. [password] is ignored (may be null) for an unencrypted backup. Fails with a wrong password, a file that
     * is not a backup, or a backup newer than this app can read.
     */
    suspend fun inspectBackup(input: InputStream, password: String?): Result<BackupManifest>

    /**
     * Replaces all current data with the backup in [input] inside a single transaction. The history
     * section is only applied when [restoreHistory] and the backup has one. Nothing changes if it fails.
     */
    suspend fun restoreBackup(
        input: InputStream,
        password: String?,
        restoreHistory: Boolean,
        onProgress: (BackupProgress) -> Unit = {},
    ): Result<BackupManifest>
}
