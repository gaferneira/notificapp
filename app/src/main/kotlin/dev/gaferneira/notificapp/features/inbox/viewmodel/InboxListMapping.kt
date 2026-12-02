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

private fun Long.toEpochDay(zone: ZoneId): Long = Instant.ofEpochMilli(this).atZone(zone).toLocalDate().toEpochDay()
