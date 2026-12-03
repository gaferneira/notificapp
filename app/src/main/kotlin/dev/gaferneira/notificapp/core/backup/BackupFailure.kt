package dev.gaferneira.notificapp.core.backup

import dev.gaferneira.notificapp.core.common.Failure
import dev.gaferneira.notificapp.domain.model.BackupHint

/**
 * Reasons creating, inspecting or restoring a backup can fail. Typed (ADR 006) so the presentation
 * layer maps each case to a localized message; the English [message] is only a technical detail for logs.
 */
sealed class BackupFailure(
    override val message: String,
    cause: Throwable? = null,
) : Failure.FeatureFailure(cause) {

    /** The file does not start with the Notificapp backup magic, or its header is truncated or implausible. */
    class NotABackup(cause: Throwable? = null) : BackupFailure("This file is not a Notificapp backup.", cause)

    /** The backup container was written by a newer format than this app understands. */
    class UnsupportedFormatVersion(val version: Int) : BackupFailure("This backup uses format version $version, which this app can't read.")

    /** The backup was taken with a newer database schema than this app has. */
    class UnsupportedSchemaVersion(val version: Int) : BackupFailure("This backup comes from a newer version of Notificapp (database schema $version).")

    /**
     * AES-GCM authentication failed. A wrong password and a modified or truncated file are
     * indistinguishable by design, so they share one failure.
     */
    class WrongPasswordOrCorrupt(cause: Throwable? = null) : BackupFailure("Wrong password, or the backup file is damaged.", cause)

    /** The decrypted content is not a well-formed backup archive (missing or malformed section). */
    class Corrupt(cause: Throwable? = null) : BackupFailure("The backup content is damaged.", cause)

    /** The password hint was rejected (too long, or it contains the password). */
    class InvalidHint(val problem: BackupHint.Problem) : BackupFailure("The password hint is not acceptable: $problem.")
}
