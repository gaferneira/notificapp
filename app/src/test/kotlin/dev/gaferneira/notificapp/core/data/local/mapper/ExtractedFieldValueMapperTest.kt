package dev.gaferneira.notificapp.core.data.local.mapper

import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.testutil.createTestField
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * Focuses on the locale-aware currency parsing in [ExtractedFieldValueMapper] (exercised through
 * the public `fromExtractedData`), the differentiator's expense-tracking path. The prior parser
 * blindly replaced every comma with a dot, so any thousands-separated amount ("$1,234.56",
 * "1.234,56 EUR") degraded to a null `value_number` and dropped out of numeric queries.
 */
class ExtractedFieldValueMapperTest {

    private val fieldId = "amount"
    private val currencyField = createTestField(
        id = fieldId,
        name = "Amount",
        fieldType = RuleField.FieldType.CURRENCY,
        method = RuleField.ExtractionMethod.SmartAmountDetection(),
    )

    private fun parseCurrency(raw: String): Double? = ExtractedFieldValueMapper
        .fromExtractedData(
            executionId = "exec-1",
            extractedData = mapOf(fieldId to raw),
            fields = listOf(currencyField),
        )
        .single()
        .valueNumber

    @Test
    fun `snapshots the field name and type onto the stored value`() {
        val entity = ExtractedFieldValueMapper
            .fromExtractedData(executionId = "exec-1", extractedData = mapOf(fieldId to "10"), fields = listOf(currencyField))
            .single()

        entity.ruleFieldId shouldBe fieldId
        entity.fieldName shouldBe "Amount"
        entity.fieldType shouldBe "CURRENCY"
    }

    @ParameterizedTest
    @CsvSource(
        "'1 234,56 €', 1234.56",
        "'1\u00A0234,56 €', 1234.56",
        "'1\u202F234,56 €', 1234.56",
        "'12 345 678', 12345678.0",
        "'CHF 1''250.50', 1250.5",
        "'CHF 1\u2019250.50', 1250.5",
        "'\u2212£3.20', -3.2",
        "'Rs. 1,500.00', 1500.0",
        "'2 items 45,00', 2.0",
        "'12 3456', 12.0",
    )
    fun `CURRENCY parses space and apostrophe thousands and unicode minus`(raw: String, expected: Double) {
        parseCurrency(raw) shouldBe expected
    }

    @ParameterizedTest
    @CsvSource(
        // US / UK: comma thousands, dot decimal
        "'\$1,234.56', 1234.56",
        "'1,234,567.89', 1234567.89",
        "'153.50 kr', 153.5",
        // European / Spanish (the launch locale): dot thousands, comma decimal
        "'1.234,56 EUR', 1234.56",
        "'1.234.567,89', 1234567.89",
        "'153,50 kr', 153.5",
        "'45,00', 45.0",
        // Single separator, no ambiguity from a 3-digit tail
        "'1,50 €', 1.5",
        "'12.34', 12.34",
        // Single separator leaving exactly 3 digits reads as thousands grouping
        "'1,234', 1234.0",
        "'1.500', 1500.0",
        // No separators, and value embedded in surrounding text
        "'42', 42.0",
        "'Received 45.00 from Maria', 45.0",
    )
    fun `parses locale-specific separators into value_number`(raw: String, expected: Double) {
        parseCurrency(raw) shouldBe expected
    }

    @Test
    fun `stores the raw text verbatim even when no number is parseable`() {
        // Given: a currency field whose extracted text carries no digits
        val entity = ExtractedFieldValueMapper.fromExtractedData(
            executionId = "exec-1",
            extractedData = mapOf(fieldId to "no amount here"),
            fields = listOf(currencyField),
        ).single()

        // Then: value_number is null but the original text is preserved for display
        entity.valueNumber shouldBe null
        entity.valueText shouldBe "no amount here"
    }

    @ParameterizedTest
    @CsvSource(
        "'-12.50', -12.5",
        "'Refund -45,00 EUR', -45.0",
        "'-\$1,234.56', -1234.56",
    )
    fun `currency honors a leading minus sign`(raw: String, expected: Double) {
        parseCurrency(raw) shouldBe expected
    }

    // --- NUMBER ---

    private val numberField = createTestField(
        id = fieldId,
        name = "Qty",
        fieldType = RuleField.FieldType.NUMBER,
        method = RuleField.ExtractionMethod.SmartAmountDetection(),
    )

    private fun parseNumber(raw: String): Double? = map(numberField, raw).valueNumber

    private fun map(field: RuleField, raw: String, zone: ZoneId = utc) = ExtractedFieldValueMapper
        .fromExtractedData("exec-1", mapOf(fieldId to raw), listOf(field), zone)
        .single()

    @ParameterizedTest
    @CsvSource(
        "'1,234.56', 1234.56",
        "'1.234,56', 1234.56",
        "'Total 42', 42.0",
        "'12,5', 12.5",
        "'-12.50', -12.5",
        "'temp -3', -3.0",
        "'1,250 steps', 1250.0",
        "'3,2 km', 3.2",
        "'-4 \u00B0C', -4.0",
        "'72%', 72.0",
    )
    fun `NUMBER parses locale-tolerant values embedded in text`(raw: String, expected: Double) {
        parseNumber(raw) shouldBe expected
    }

    @ParameterizedTest
    @CsvSource(
        "'12.345 km', 12.345",
        "'1.250 kg', 1.25",
        "'1.5 L', 1.5",
        "'8,432 steps', 8432.0",
        "'1.250 steps', 1250.0",
        "'1,250 steps', 1250.0",
        "'3,2 km', 3.2",
    )
    fun `NUMBER with a measurement unit reads a single dot as decimal, counts as thousands`(raw: String, expected: Double) {
        parseNumber(raw) shouldBe expected
    }

    @Test
    fun `CURRENCY keeps the thousands heuristic for a single dot`() {
        parseCurrency("EUR 1.234") shouldBe 1234.0
    }

    @Test
    fun `NUMBER without digits yields null number and keeps text`() {
        val entity = map(numberField, "n/a")

        entity.valueNumber shouldBe null
        entity.valueText shouldBe "n/a"
    }

    // --- DATE ---

    private val utc: ZoneId = ZoneOffset.UTC
    private val dateField = createTestField(
        id = fieldId,
        name = "When",
        fieldType = RuleField.FieldType.DATE,
        method = RuleField.ExtractionMethod.SmartDateDetection(),
    )

    private fun epochDay(year: Int, month: Int, day: Int): Long = LocalDate.of(year, month, day).toEpochDay()

    private fun parseDate(raw: String): Long? = map(dateField, raw).valueEpochDay

    @ParameterizedTest
    @CsvSource(
        "'2024-01-15'",
        "'15/01/2024'",
        "'15.01.2024'",
        "'15-01-2024'",
        "'01/15/2024'",
        "'Jan 15, 2024'",
        "'January 15 2024'",
        "'15 January 2024'",
        "'15 Jan 2024'",
        "'Jan 15th, 2024'",
        "'15/01/24'",
    )
    fun `DATE parses detected formats to an epoch day`(raw: String) {
        parseDate(raw) shouldBe epochDay(2024, 1, 15)
    }

    private fun dateWithReference(raw: String, reference: LocalDate): Long? = ExtractedFieldValueMapper
        .fromExtractedData(
            "exec-1",
            mapOf(fieldId to raw),
            listOf(dateField),
            utc,
            referenceMillis = reference.atStartOfDay(utc).toInstant().toEpochMilli(),
        )
        .single().valueEpochDay

    @Test
    fun `DATE parses Spanish month names`() {
        val ref = LocalDate.of(2025, 1, 1)
        dateWithReference("12 de marzo de 2025", ref) shouldBe epochDay(2025, 3, 12)
        dateWithReference("12 mar 2025", ref) shouldBe epochDay(2025, 3, 12)
        dateWithReference("marzo 12, 2025", ref) shouldBe epochDay(2025, 3, 12)
        dateWithReference("5 de septiembre de 2024", ref) shouldBe epochDay(2024, 9, 5)
        dateWithReference("5 sept 2024", ref) shouldBe epochDay(2024, 9, 5)
        dateWithReference("1 de enero de 2024", ref) shouldBe epochDay(2024, 1, 1)
    }

    @Test
    fun `DATE yearless picks the year closest to the reference date`() {
        dateWithReference("Jan 3", LocalDate.of(2026, 12, 28)) shouldBe epochDay(2027, 1, 3)
        dateWithReference("Nov 18", LocalDate.of(2026, 11, 19)) shouldBe epochDay(2026, 11, 18)
        dateWithReference("Dec 30", LocalDate.of(2027, 1, 2)) shouldBe epochDay(2026, 12, 30)
        dateWithReference("18 Nov", LocalDate.of(2026, 11, 19)) shouldBe epochDay(2026, 11, 18)
        dateWithReference("12 de marzo", LocalDate.of(2026, 2, 20)) shouldBe epochDay(2026, 3, 12)
    }

    @Test
    fun `DATE resolves relative day words from the reference date`() {
        val ref = LocalDate.of(2026, 11, 19) // Thursday
        dateWithReference("today", ref) shouldBe epochDay(2026, 11, 19)
        dateWithReference("Tonight", ref) shouldBe epochDay(2026, 11, 19)
        dateWithReference("hoy", ref) shouldBe epochDay(2026, 11, 19)
        dateWithReference("tomorrow", ref) shouldBe epochDay(2026, 11, 20)
        dateWithReference("mañana", ref) shouldBe epochDay(2026, 11, 20)
        dateWithReference("manana", ref) shouldBe epochDay(2026, 11, 20)
        dateWithReference("yesterday", ref) shouldBe epochDay(2026, 11, 18)
        dateWithReference("ayer", ref) shouldBe epochDay(2026, 11, 18)
        dateWithReference("pasado mañana", ref) shouldBe epochDay(2026, 11, 21)
    }

    @Test
    fun `DATE relative words cross month and year boundaries`() {
        dateWithReference("tomorrow", LocalDate.of(2026, 12, 31)) shouldBe epochDay(2027, 1, 1)
        dateWithReference("yesterday", LocalDate.of(2026, 3, 1)) shouldBe epochDay(2026, 2, 28)
    }

    @Test
    fun `DATE weekday resolves to the next occurrence on or after the reference day`() {
        val thursday = LocalDate.of(2026, 11, 19)
        dateWithReference("Thursday", thursday) shouldBe epochDay(2026, 11, 19)
        dateWithReference("Friday", thursday) shouldBe epochDay(2026, 11, 20)
        dateWithReference("Monday", thursday) shouldBe epochDay(2026, 11, 23)
        dateWithReference("viernes", thursday) shouldBe epochDay(2026, 11, 20)
        dateWithReference("miércoles", thursday) shouldBe epochDay(2026, 11, 25)
        dateWithReference("sabado", thursday) shouldBe epochDay(2026, 11, 21)
        dateWithReference("domingo", LocalDate.of(2026, 12, 29)) shouldBe epochDay(2027, 1, 3)
    }

    @Test
    fun `DATE relative word keeps the text as written`() {
        map(dateField, "Tomorrow").valueText shouldBe "Tomorrow"
    }

    @Test
    fun `DATE yearless Feb 29 resolves only to a leap year`() {
        dateWithReference("Feb 29", LocalDate.of(2027, 12, 1)) shouldBe epochDay(2028, 2, 29)
        dateWithReference("Feb 29", LocalDate.of(2026, 6, 1)) shouldBe null
    }

    @Test
    fun `DATE with a year and an impossible day does not crash`() {
        dateWithReference("Feb 30, 2024", LocalDate.of(2024, 1, 1)) shouldBe null
    }

    @Test
    fun `DATE reads epoch millis as a calendar day in the supplied zone`() {
        // 2024-01-15T00:00:00Z is still Jan 14 in Bogota (UTC-5).
        map(dateField, "1705276800000", utc).valueEpochDay shouldBe epochDay(2024, 1, 15)
        map(dateField, "1705276800000", ZoneId.of("America/Bogota")).valueEpochDay shouldBe epochDay(2024, 1, 14)
    }

    @Test
    fun `DATE stores the same epoch day regardless of the default time zone`() {
        val original = TimeZone.getDefault()
        try {
            val stored = listOf("Pacific/Kiritimati", "Pacific/Pago_Pago").map { id ->
                TimeZone.setDefault(TimeZone.getTimeZone(id))
                ExtractedFieldValueMapper
                    .fromExtractedData("exec-1", mapOf(fieldId to "2024-01-15"), listOf(dateField))
                    .single().valueEpochDay
            }

            stored shouldBe listOf(epochDay(2024, 1, 15), epochDay(2024, 1, 15))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `DATE with ambiguous day and month leaves valueEpochDay null but keeps text`() {
        val entity = map(dateField, "03/04/2024")

        entity.valueEpochDay shouldBe null
        entity.valueText shouldBe "03/04/2024"
    }

    @Test
    fun `DATE two-digit year maps to 2000s`() {
        parseDate("25/12/99") shouldBe epochDay(2099, 12, 25)
    }

    @ParameterizedTest
    @CsvSource("'2024-02-30'", "'Feb 30, 2024'", "'31/02/2024'", "'garbage'", "'Foo 12, 2024'", "''")
    fun `DATE invalid or unrecognized values yield null without throwing`(raw: String) {
        parseDate(raw) shouldBe null
    }

    private fun unitOf(type: RuleField.FieldType, default: String?, raw: String): String? = ExtractedFieldValueMapper
        .fromExtractedData(
            executionId = "exec-1",
            extractedData = mapOf(fieldId to raw),
            fields = listOf(createTestField(id = fieldId, fieldType = type, method = RuleField.ExtractionMethod.SmartAmountDetection(), defaultUnit = default)),
        )
        .single()
        .valueUnit

    @Test
    fun `stored unit - unambiguous marker wins over the default`() {
        unitOf(RuleField.FieldType.CURRENCY, "SEK", "€12.00") shouldBe "EUR"
    }

    @Test
    fun `stored unit - ambiguous marker with a default uses the default`() {
        unitOf(RuleField.FieldType.CURRENCY, "usd", "$20.00") shouldBe "USD"
        unitOf(RuleField.FieldType.CURRENCY, "SEK", "153.50 kr") shouldBe "SEK"
    }

    @Test
    fun `stored unit - no marker uses the default, ambiguous marker without default is null`() {
        unitOf(RuleField.FieldType.CURRENCY, "NOK", "153.50") shouldBe "NOK"
        unitOf(RuleField.FieldType.CURRENCY, null, "$20.00") shouldBe null
    }

    @Test
    fun `stored unit - NUMBER uses the default and TEXT stores none`() {
        unitOf(RuleField.FieldType.NUMBER, "km", "12") shouldBe "km"
        unitOf(RuleField.FieldType.STRING, "km", "12") shouldBe null
    }

    @Test
    fun `stored unit - NUMBER prefers the unit found in the value over the default`() {
        unitOf(RuleField.FieldType.NUMBER, "km", "4.5 GB") shouldBe "GB"
        unitOf(RuleField.FieldType.NUMBER, null, "-4 \u00BAC") shouldBe "\u00B0C"
    }
}
