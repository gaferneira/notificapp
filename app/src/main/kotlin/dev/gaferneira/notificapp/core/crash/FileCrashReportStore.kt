package dev.gaferneira.notificapp.core.crash

import dev.gaferneira.notificapp.domain.CrashReportStore
import java.io.File

/** [CrashReportStore] backed by one app-private file (overwritten on each crash). */
class FileCrashReportStore(private val file: File) : CrashReportStore {

    /** Synchronously overwrites the report. Never throws; returns whether it was written. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun write(report: String): Boolean = try {
        file.parentFile?.mkdirs()
        file.writeText(report)
        true
    } catch (t: Throwable) {
        false
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun read(): String? = try {
        if (file.isFile) file.readText().takeIf { it.isNotBlank() } else null
    } catch (e: Exception) {
        null
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun delete() {
        try {
            file.delete()
        } catch (e: Exception) {
            // Best effort: a report that cannot be deleted is simply shown again.
        }
    }
}
