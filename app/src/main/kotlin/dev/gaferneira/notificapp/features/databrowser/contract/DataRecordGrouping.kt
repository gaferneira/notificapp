package dev.gaferneira.notificapp.features.databrowser.contract

import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataSort
import java.time.Instant
import java.time.ZoneId

/**
 * Day grouping of the record list. Records are only date-ordered under the two date sorts, so only then
 * does a calendar day form a contiguous group; under any other sort the list is one undivided group.
 */
fun DataSort.groupsByDay(): Boolean = this == DataSort.DATE_DESC || this == DataSort.DATE_ASC

/** The local calendar day of the record, as an epoch day. */
fun DataRecord.epochDay(zone: ZoneId): Long = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate().toEpochDay()

/** Where a record sits in its group: whether it opens a new day and which neighbours share its card. */
data class RecordGroupEdges(val startsDay: Boolean, val hasRowAbove: Boolean, val hasRowBelow: Boolean)

/**
 * Edges of the record on [day] given the days of the records around it (null when there is none). With
 * [groupByDay] off every neighbour joins the card and no day header is drawn.
 */
fun recordGroupEdges(previousDay: Long?, day: Long, nextDay: Long?, groupByDay: Boolean): RecordGroupEdges = RecordGroupEdges(
    startsDay = groupByDay && previousDay != day,
    hasRowAbove = previousDay != null && (!groupByDay || previousDay == day),
    hasRowBelow = nextDay != null && (!groupByDay || nextDay == day),
)
