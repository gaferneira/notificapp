package dev.gaferneira.notificapp.domain.model

/**
 * What the rules did with one notification, summarised from its recorded rule executions.
 *
 * @property executionCount Rule executions recorded for the notification (live and dry run)
 * @property liveExecutionCount Executions whose actions really ran (not dry run)
 * @property hasFailedAction True when any action of any execution finished with [ActionOutcome.FAILED]
 */
data class NotificationOutcome(
    val executionCount: Int = 0,
    val liveExecutionCount: Int = 0,
    val hasFailedAction: Boolean = false,
) {
    /** Rules matched but only in dry-run (test) mode, so no action ever ran. */
    val isDryRunOnly: Boolean
        get() = executionCount > 0 && liveExecutionCount == 0

    companion object {
        /** No rule matched the notification. */
        val None = NotificationOutcome()
    }
}
