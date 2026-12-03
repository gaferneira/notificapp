package dev.gaferneira.notificapp.domain.model

/** How a new backup file is protected; chosen explicitly by the user, never inferred. */
sealed interface BackupProtection {

    /** Encrypted with [password]; the optional [hint] is stored in PLAINTEXT in the file header. */
    data class Password(val password: String, val hint: String? = null) : BackupProtection {
        // The password must never leak through logs or toString().
        override fun toString(): String = "Password(hint=$hint)"
    }

    /** No encryption: the file holds notification content and extracted data readable by anyone. */
    data object None : BackupProtection
}

/**
 * What a backup file's plaintext header says, readable without a password.
 *
 * @property isEncrypted Explicit flag from the header (never guessed from a decryption failure)
 * @property passwordHint Plaintext hint the user left when creating the backup, if any
 */
data class BackupEnvelope(
    val isEncrypted: Boolean,
    val passwordHint: String? = null,
)

/** Rules for the optional password hint, shared by the form and the file writer. */
object BackupHint {
    const val MAX_LENGTH = 100

    enum class Problem { TOO_LONG, CONTAINS_PASSWORD }

    /** Blank input means "no hint". */
    fun normalize(hint: String?): String? = hint?.trim()?.takeIf { it.isNotEmpty() }

    /** Null when [hint] is acceptable for a backup protected by [password]. */
    fun validate(hint: String?, password: String): Problem? {
        val value = normalize(hint) ?: return null
        return when {
            value.length > MAX_LENGTH -> Problem.TOO_LONG
            password.isNotEmpty() && value.contains(password, ignoreCase = true) -> Problem.CONTAINS_PASSWORD
            else -> null
        }
    }
}
