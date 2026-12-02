package dev.gaferneira.notificapp.features.inbox.viewmodel

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class InboxFilterMappingTest {

    private val zone = ZoneId.of("America/Bogota")
    private val day = LocalDate.of(2026, 11, 30)
    private val pickerMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val localStart = day.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun `given a picked day, when mapped to since, then it is the start of that day in the local zone`() {
        sinceFromPickerMillis(pickerMillis, zone) shouldBe localStart
    }

    @Test
    fun `given a since, when mapped to picker millis, then it is the UTC midnight of its local day`() {
        sinceToPickerMillis(localStart + 3_600_000L, zone) shouldBe pickerMillis
    }

    @Test
    fun `given a picked day, when round-tripped, then it is unchanged`() {
        sinceToPickerMillis(sinceFromPickerMillis(pickerMillis, zone), zone) shouldBe pickerMillis
    }
}
