package dev.gaferneira.notificapp.features.inbox.viewmodel

import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.features.inbox.contract.InboxOutcome
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem
import java.time.Instant
import java.time.ZoneId

/** Convert a domain [Notification] to the inbox row model. */
internal fun Notification.toNotificationItem(): NotificationItem = NotificationItem(
    id = id,
    appName = appName,
    appPackageName = packageName,
    title = title,
    content = content,
    timestamp = timestamp,
    outcome = toInboxOutcome(),
)

/** Failed beats handled beats dry run only; a notification no rule touched is not handled. */
internal fun Notification.toInboxOutcome(): InboxOutcome = when {
    outcome.hasFailedAction -> InboxOutcome.Failed
    isProcessed -> InboxOutcome.Handled(appliedRulesCount)
    outcome.isDryRunOnly -> InboxOutcome.DryRunOnly
    else -> InboxOutcome.NotHandled
}

/**
 * Separator generator for `insertSeparators`: a [InboxListItem.DayHeader] before the first row and
 * wherever the calendar day (in [zone]) changes between two rows; nothing after the last row.
 */
internal fun dayHeaderBetween(
    before: InboxListItem.NotificationRow?,
    after: InboxListItem.NotificationRow?,
    zone: ZoneId = ZoneId.systemDefault(),
): InboxListItem.DayHeader? {
    if (after == null) return null
    val afterDay = after.notification.timestamp.toEpochDay(zone)
    val beforeDay = before?.notification?.timestamp?.toEpochDay(zone)
    return if (beforeDay != afterDay) InboxListItem.DayHeader(afterDay) else null
}

/**
 * Separator generator for `insertSeparators`, applied after the day headers: an
 * [InboxListItem.AppRunHeader] before every row that is not directly preceded by a row of the same
 * app, i.e. only consecutive notifications of one app share a run (A, A, B, A makes three runs).
 * Paging hands over neighbours across page boundaries, so runs never split at a page edge.
 */
internal fun appRunHeaderBetween(before: InboxListItem?, after: InboxListItem?): InboxListItem.AppRunHeader? {
    if (after !is InboxListItem.NotificationRow) return null
    val previous = (before as? InboxListItem.NotificationRow)?.notification
    val next = after.notification
    return if (previous?.appPackageName == next.appPackageName) {
        null
    } else {
        InboxListItem.AppRunHeader(next.appPackageName, next.appName, anchorId = next.id)
    }
}

private fun Long.toEpochDay(zone: ZoneId): Long = Instant.ofEpochMilli(this).atZone(zone).toLocalDate().toEpochDay()
