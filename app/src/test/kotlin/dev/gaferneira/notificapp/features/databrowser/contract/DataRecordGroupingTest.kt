package dev.gaferneira.notificapp.features.databrowser.contract

import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataSort
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DataRecordGroupingTest {

    @Test
    fun `only the date sorts group by day`() {
        DataSort.entries.filter { it.groupsByDay() } shouldBe listOf(DataSort.DATE_DESC, DataSort.DATE_ASC)
    }

    @Test
    fun `a record's day is its local calendar day`() {
        val millis = LocalDate.of(2026, 3, 1).atTime(23, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        val record = DataRecord("e", "n", "Rule", "pkg", "App", millis, emptyList())

        record.epochDay(ZoneOffset.UTC) shouldBe LocalDate.of(2026, 3, 1).toEpochDay()
    }

    @Test
    fun `the first record opens a day and has no row above`() {
        recordGroupEdges(previousDay = null, day = 5, nextDay = 5, groupByDay = true) shouldBe
            RecordGroupEdges(startsDay = true, hasRowAbove = false, hasRowBelow = true)
    }

    @Test
    fun `a record between two of the same day joins both`() {
        recordGroupEdges(previousDay = 5, day = 5, nextDay = 5, groupByDay = true) shouldBe
            RecordGroupEdges(startsDay = false, hasRowAbove = true, hasRowBelow = true)
    }

    @Test
    fun `a record on a new day opens a card and leaves the one above`() {
        recordGroupEdges(previousDay = 6, day = 5, nextDay = null, groupByDay = true) shouldBe
            RecordGroupEdges(startsDay = true, hasRowAbove = false, hasRowBelow = false)
    }

    @Test
    fun `without day grouping every neighbour joins and no day opens after the first`() {
        recordGroupEdges(previousDay = 6, day = 5, nextDay = 4, groupByDay = false) shouldBe
            RecordGroupEdges(startsDay = false, hasRowAbove = true, hasRowBelow = true)
    }
}
