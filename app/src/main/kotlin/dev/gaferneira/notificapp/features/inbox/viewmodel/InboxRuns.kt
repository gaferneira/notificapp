package dev.gaferneira.notificapp.features.inbox.viewmodel

import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem

/** How a list row is drawn once consecutive same-app notifications are folded into runs. */
internal enum class RowKind {
    /** Not a notification row (e.g. a day header): the caller draws it itself. */
    NONE,

    /** A run of one: a normal row. */
    PLAIN,

    /** First row of a collapsed run of two or more: the summary row. */
    SUMMARY,

    /** First row of an expanded run: the collapse summary followed by the row itself. */
    EXPANDED_FIRST,

    /** A further row of an expanded run. */
    MEMBER,

    /** A further row of a collapsed run: draws nothing. */
    HIDDEN,
}

/**
 * Presentation of one list row.
 *
 * @property anchorId Id of the run's first (latest) notification: the key of its expanded state
 * @property runCount Notifications in the run
 * @property earliest Oldest notification of the run (for the summary's time span)
 * @property hasRowAbove / [hasRowBelow] Card neighbours within the run, for the grouped card corners
 * @property gapAbove Whether a different app's row sits directly above, so the run's card needs spacing
 * @property runStart / [runEnd] List indexes of the run's first and last row (inclusive), for selecting a whole run
 */
internal data class RowPresentation(
    val kind: RowKind,
    val anchorId: String = "",
    val runCount: Int = 1,
    val earliest: NotificationItem? = null,
    val hasRowAbove: Boolean = false,
    val hasRowBelow: Boolean = false,
    val gapAbove: Boolean = false,
    val runStart: Int = 0,
    val runEnd: Int = 0,
)

/**
 * Pure presentation of the row at [index]: only consecutive notifications of one app form a run
 * (A, A, B, A is a run of two, B, A); a run of one is a plain row, a longer run is one summary row
 * while collapsed (its other rows are [RowKind.HIDDEN]) and the whole run when its anchor is in
 * [expandedRuns]. Neighbours are read with [peek] (never loading); an unloaded neighbour ends a run.
 */
internal fun presentRow(
    index: Int,
    itemCount: Int,
    peek: (Int) -> InboxListItem?,
    expandedRuns: Set<String>,
): RowPresentation {
    fun noteAt(i: Int) = (peek(i) as? InboxListItem.NotificationRow)?.notification
    val current = noteAt(index) ?: return RowPresentation(RowKind.NONE)
    var start = index
    while (start > 0 && noteAt(start - 1)?.appPackageName == current.appPackageName) start--
    var end = index
    while (end + 1 < itemCount && noteAt(end + 1)?.appPackageName == current.appPackageName) end++

    val first = checkNotNull(noteAt(start))
    val gapAbove = index == start && start > 0 && peek(start - 1) is InboxListItem.NotificationRow
    return if (start == end) {
        RowPresentation(RowKind.PLAIN, first.id, gapAbove = gapAbove, runStart = start, runEnd = end)
    } else {
        val run = RowPresentation(RowKind.NONE, first.id, end - start + 1, noteAt(end), gapAbove = gapAbove, runStart = start, runEnd = end)
        presentRunRow(run, isFirst = index == start, isLast = index == end, expanded = first.id in expandedRuns)
    }
}

private fun presentRunRow(run: RowPresentation, isFirst: Boolean, isLast: Boolean, expanded: Boolean): RowPresentation = when {
    !expanded && isFirst -> run.copy(kind = RowKind.SUMMARY)
    !expanded -> run.copy(kind = RowKind.HIDDEN, gapAbove = false)
    isFirst -> run.copy(kind = RowKind.EXPANDED_FIRST, hasRowAbove = true, hasRowBelow = true)
    else -> run.copy(kind = RowKind.MEMBER, hasRowAbove = true, hasRowBelow = !isLast, gapAbove = false)
}

/** The notifications of the run [presentation] belongs to, read with [peek] (never loading). */
internal fun runNotifications(presentation: RowPresentation, peek: (Int) -> InboxListItem?): List<NotificationItem> = (presentation.runStart..presentation.runEnd).mapNotNull { (peek(it) as? InboxListItem.NotificationRow)?.notification }
