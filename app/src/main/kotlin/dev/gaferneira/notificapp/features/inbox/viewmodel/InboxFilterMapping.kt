package dev.gaferneira.notificapp.features.inbox.viewmodel

import dev.gaferneira.notificapp.domain.model.preferences.InboxFilterSettings
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilter
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Maps the persisted settings to the feature-level [InboxFilter]. */
internal fun InboxFilterSettings.toInboxFilter(): InboxFilter = InboxFilter(
    selectedApps = selectedApps.toSet(),
    status = statusFilter,
)

/** Maps the feature-level [InboxFilter] to its persisted form. */
internal fun InboxFilter.toSettings(): InboxFilterSettings = InboxFilterSettings(
    selectedApps = selectedApps.sorted(),
    statusFilter = status,
)

/** The repository's tri-state processed flag: null = no status filter. */
internal fun NotificationStatusFilter.toIsProcessed(): Boolean? = when (this) {
    NotificationStatusFilter.PROCESSED -> true
    NotificationStatusFilter.UNPROCESSED -> false
    NotificationStatusFilter.ALL -> null
}

/**
 * The `since` bound for a day picked in a Material date picker (UTC-midnight millis): the start of
 * that day in [zone], so the whole day is included.
 */
internal fun sinceFromPickerMillis(pickerMillis: Long, zone: ZoneId): Long = Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
    .atStartOfDay(zone).toInstant().toEpochMilli()

/** Inverse of [sinceFromPickerMillis]: the UTC-midnight millis that seed the date picker. */
internal fun sinceToPickerMillis(since: Long, zone: ZoneId): Long = Instant.ofEpochMilli(since).atZone(zone).toLocalDate()
    .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
