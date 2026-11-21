package dev.gaferneira.notificapp.domain

/**
 * Access to the single local crash report (if any). The report never leaves the device unless the
 * user chooses to share it.
 */
interface CrashReportStore {
    /** The stored report text, or null when none exists. */
    fun read(): String?

    /** Removes the stored report; a no-op when none exists. */
    fun delete()
}
