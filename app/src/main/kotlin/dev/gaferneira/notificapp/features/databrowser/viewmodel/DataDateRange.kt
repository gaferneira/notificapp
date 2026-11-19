package dev.gaferneira.notificapp.features.databrowser.viewmodel

import dev.gaferneira.notificapp.features.databrowser.contract.DataDatePreset
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Maps the Material 3 `DateRangePicker` selection (UTC-midnight millis per picked day) to the
 * inclusive epoch-millis bounds of `DataBrowserFilter` in a local [ZoneId], and back. The zone is a
 * parameter so the mapping stays pure and testable. Also resolves the quick [DataDatePreset] ranges.
 */
object DataDateRange {

    /** Inclusive epoch-millis bounds: the DAO compares with `>=` / `<=`. */
    data class Bounds(val dateFrom: Long, val dateTo: Long)

    private const val LAST_7_DAYS = 7L
    private const val LAST_30_DAYS = 30L

    /**
     * Inclusive bounds of [preset] relative to [nowMillis] in [zone]: from the start of the first day
     * through the last millisecond of today. "Last N days" includes today (N days in total) and
     * "This month" starts on the 1st.
     */
    fun forPreset(preset: DataDatePreset, nowMillis: Long, zone: ZoneId): Bounds {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val firstDay = when (preset) {
            DataDatePreset.TODAY -> today
            DataDatePreset.LAST_7_DAYS -> today.minusDays(LAST_7_DAYS - 1)
            DataDatePreset.LAST_30_DAYS -> today.minusDays(LAST_30_DAYS - 1)
            DataDatePreset.THIS_MONTH -> today.withDayOfMonth(1)
        }
        return Bounds(dateFrom = firstDay.startMillis(zone), dateTo = today.plusDays(1).startMillis(zone) - 1)
    }

    /** The first preset whose bounds equal the given range right now, or null for a custom/absent range. */
    fun matchingPreset(dateFrom: Long?, dateTo: Long?, nowMillis: Long, zone: ZoneId): DataDatePreset? {
        if (dateFrom == null || dateTo == null) return null
        return DataDatePreset.entries.firstOrNull { forPreset(it, nowMillis, zone) == Bounds(dateFrom, dateTo) }
    }

    private fun LocalDate.startMillis(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * Start of the first selected day through the last millisecond of the last selected day.
     * A null [endPickerMillis] selects a single day.
     */
    fun toFilterBounds(startPickerMillis: Long, endPickerMillis: Long?, zone: ZoneId): Bounds {
        val startDate = Instant.ofEpochMilli(startPickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val endDate = Instant.ofEpochMilli(endPickerMillis ?: startPickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return Bounds(
            dateFrom = startDate.atStartOfDay(zone).toInstant().toEpochMilli(),
            dateTo = endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1,
        )
    }

    /** Inverse of [toFilterBounds]: UTC-midnight millis used to seed the picker, null when absent. */
    fun toPickerMillis(dateFrom: Long?, dateTo: Long?, zone: ZoneId): Pair<Long?, Long?> = dateFrom.toPickerMillis(zone) to dateTo.toPickerMillis(zone)

    private fun Long?.toPickerMillis(zone: ZoneId): Long? = this?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
}
