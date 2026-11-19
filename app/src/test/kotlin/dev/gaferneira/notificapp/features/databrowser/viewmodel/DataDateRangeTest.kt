package dev.gaferneira.notificapp.features.databrowser.viewmodel

import dev.gaferneira.notificapp.features.databrowser.contract.DataDatePreset
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DataDateRangeTest {

    private val bogota = ZoneId.of("America/Bogota")
    private val newYork = ZoneId.of("America/New_York")

    private fun pickerMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun localMillis(date: LocalDate, zone: ZoneId): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun `start is the start of the first day in the given zone`() {
        val bounds = DataDateRange.toFilterBounds(
            startPickerMillis = pickerMillis(LocalDate.of(2026, 3, 1)),
            endPickerMillis = pickerMillis(LocalDate.of(2026, 3, 3)),
            zone = bogota,
        )

        bounds.dateFrom shouldBe localMillis(LocalDate.of(2026, 3, 1), bogota)
    }

    @Test
    fun `end is the last millisecond of the last selected day`() {
        val bounds = DataDateRange.toFilterBounds(
            startPickerMillis = pickerMillis(LocalDate.of(2026, 3, 1)),
            endPickerMillis = pickerMillis(LocalDate.of(2026, 3, 3)),
            zone = bogota,
        )

        bounds.dateTo shouldBe localMillis(LocalDate.of(2026, 3, 4), bogota) - 1
    }

    @Test
    fun `a value at 23-59-59 on the last day is included and midnight of the next day is not`() {
        val bounds = DataDateRange.toFilterBounds(
            startPickerMillis = pickerMillis(LocalDate.of(2026, 3, 1)),
            endPickerMillis = pickerMillis(LocalDate.of(2026, 3, 3)),
            zone = bogota,
        )
        val lastSecond = LocalDate.of(2026, 3, 3).atTime(23, 59, 59).atZone(bogota).toInstant().toEpochMilli()
        val nextMidnight = localMillis(LocalDate.of(2026, 3, 4), bogota)

        (lastSecond in bounds.dateFrom..bounds.dateTo) shouldBe true
        (nextMidnight in bounds.dateFrom..bounds.dateTo) shouldBe false
    }

    @Test
    fun `a missing end date behaves as a single day range`() {
        val day = pickerMillis(LocalDate.of(2026, 3, 1))

        val single = DataDateRange.toFilterBounds(day, null, bogota)
        val explicit = DataDateRange.toFilterBounds(day, day, bogota)

        single shouldBe explicit
        single.dateTo shouldBe localMillis(LocalDate.of(2026, 3, 2), bogota) - 1
    }

    @Test
    fun `a DST spring-forward day spans 23 hours`() {
        val day = pickerMillis(LocalDate.of(2026, 3, 8))

        val bounds = DataDateRange.toFilterBounds(day, day, newYork)

        (bounds.dateTo - bounds.dateFrom + 1) shouldBe 23L * 60 * 60 * 1000
    }

    @Test
    fun `toPickerMillis round-trips the selected days`() {
        val start = pickerMillis(LocalDate.of(2026, 3, 1))
        val end = pickerMillis(LocalDate.of(2026, 3, 3))

        for (zone in listOf(bogota, newYork)) {
            val bounds = DataDateRange.toFilterBounds(start, end, zone)

            DataDateRange.toPickerMillis(bounds.dateFrom, bounds.dateTo, zone) shouldBe (start to end)
        }
    }

    @Test
    fun `toPickerMillis of an absent bound is null`() {
        val instant = Instant.parse("2026-03-01T12:00:00Z").toEpochMilli()

        DataDateRange.toPickerMillis(null, null, bogota) shouldBe (null to null)
        DataDateRange.toPickerMillis(instant, null, bogota).second shouldBe null
    }

    // ---- presets ----

    private val now = Instant.parse("2026-03-15T15:30:00Z") // 10:30 on 2026-03-15 in Bogota (UTC-5)
    private val nowMillis = now.toEpochMilli()

    @Test
    fun `TODAY spans the local day of now`() {
        val bounds = DataDateRange.forPreset(DataDatePreset.TODAY, nowMillis, bogota)

        bounds.dateFrom shouldBe localMillis(LocalDate.of(2026, 3, 15), bogota)
        bounds.dateTo shouldBe localMillis(LocalDate.of(2026, 3, 16), bogota) - 1
    }

    @Test
    fun `LAST_7_DAYS starts six days before today so seven days are included`() {
        val bounds = DataDateRange.forPreset(DataDatePreset.LAST_7_DAYS, nowMillis, bogota)

        bounds.dateFrom shouldBe localMillis(LocalDate.of(2026, 3, 9), bogota)
        bounds.dateTo shouldBe localMillis(LocalDate.of(2026, 3, 16), bogota) - 1
    }

    @Test
    fun `LAST_30_DAYS starts twenty-nine days before today`() {
        val bounds = DataDateRange.forPreset(DataDatePreset.LAST_30_DAYS, nowMillis, bogota)

        bounds.dateFrom shouldBe localMillis(LocalDate.of(2026, 2, 14), bogota)
    }

    @Test
    fun `THIS_MONTH starts on the first of the month and ends today`() {
        val bounds = DataDateRange.forPreset(DataDatePreset.THIS_MONTH, nowMillis, bogota)

        bounds.dateFrom shouldBe localMillis(LocalDate.of(2026, 3, 1), bogota)
        bounds.dateTo shouldBe localMillis(LocalDate.of(2026, 3, 16), bogota) - 1
    }

    @Test
    fun `the day boundary follows the zone, not UTC`() {
        // 2026-03-16T03:00Z is still 2026-03-15 22:00 in Bogota but already 2026-03-16 in UTC.
        val lateUtc = Instant.parse("2026-03-16T03:00:00Z").toEpochMilli()

        DataDateRange.forPreset(DataDatePreset.TODAY, lateUtc, bogota).dateFrom shouldBe localMillis(LocalDate.of(2026, 3, 15), bogota)
        DataDateRange.forPreset(DataDatePreset.TODAY, lateUtc, ZoneOffset.UTC).dateFrom shouldBe localMillis(LocalDate.of(2026, 3, 16), ZoneOffset.UTC)
    }

    @Test
    fun `matchingPreset recognizes a range produced by a preset`() {
        val bounds = DataDateRange.forPreset(DataDatePreset.LAST_30_DAYS, nowMillis, bogota)

        DataDateRange.matchingPreset(bounds.dateFrom, bounds.dateTo, nowMillis, bogota) shouldBe DataDatePreset.LAST_30_DAYS
    }

    @Test
    fun `matchingPreset is null for a custom or open-ended range`() {
        val bounds = DataDateRange.forPreset(DataDatePreset.TODAY, nowMillis, bogota)

        DataDateRange.matchingPreset(bounds.dateFrom + 1, bounds.dateTo, nowMillis, bogota) shouldBe null
        DataDateRange.matchingPreset(bounds.dateFrom, null, nowMillis, bogota) shouldBe null
        DataDateRange.matchingPreset(null, null, nowMillis, bogota) shouldBe null
    }
}
