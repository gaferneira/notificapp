package dev.gaferneira.notificapp.core.data.export

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** ISO-8601 local date-time with offset, e.g. `2026-10-30T14:05:00+01:00` (seconds precision). */
internal fun formatTimestamp(epochMillis: Long, zone: ZoneId): String = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochMilli(epochMillis).atZone(zone).withNano(0))
