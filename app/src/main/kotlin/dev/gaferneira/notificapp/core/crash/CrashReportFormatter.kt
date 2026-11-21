package dev.gaferneira.notificapp.core.crash

import java.io.PrintWriter
import java.io.StringWriter
import java.time.Clock
import java.time.Instant

/**
 * Builds the plain-text crash report: UTC timestamp, app version, SDK, device, thread and stack
 * trace. Nothing else (no logs, rules or database data) is ever included.
 */
class CrashReportFormatter(
    private val buildInfo: CrashBuildInfo,
    private val clock: Clock,
) {
    fun format(thread: Thread, throwable: Throwable): String {
        val trace = StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
        return buildString {
            appendLine("Notificapp crash report")
            appendLine("Time: ${Instant.now(clock)}")
            appendLine("App version: ${buildInfo.versionName} (${buildInfo.versionCode})")
            appendLine("Android SDK: ${buildInfo.sdkInt}")
            appendLine("Device: ${buildInfo.manufacturer} ${buildInfo.model}")
            appendLine("Thread: ${thread.name}")
            appendLine()
            append(trace)
        }
    }
}
