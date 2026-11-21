package dev.gaferneira.notificapp.core.crash

/**
 * Uncaught-exception handler that persists a crash report, then delegates to [previous] so the
 * process still dies normally. Must never throw: the process is already dying.
 */
class CrashReportHandler(
    private val formatter: CrashReportFormatter,
    private val store: FileCrashReportStore,
    private val previous: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            store.write(formatter.format(thread, throwable))
        } catch (t: Throwable) {
            // Nothing sensible left to do while crashing.
        }
        try {
            previous?.uncaughtException(thread, throwable)
        } catch (t: Throwable) {
            // The previous handler failing must not mask the original crash.
        }
    }
}
