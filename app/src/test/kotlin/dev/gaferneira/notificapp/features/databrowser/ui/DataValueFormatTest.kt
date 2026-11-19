package dev.gaferneira.notificapp.features.databrowser.ui

import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class DataValueFormatTest {

    private fun row(
        type: RuleField.FieldType,
        text: String? = null,
        number: Double? = null,
        date: LocalDate? = null,
    ) = DataBrowserRow(
        valueId = "v",
        executionId = "e",
        notificationId = "n",
        ruleName = "Rule",
        packageName = "com.a",
        appName = "A",
        fieldName = "Field",
        fieldType = type,
        valueText = text,
        valueNumber = number,
        valueDate = date,
        notificationTitle = null,
        notificationContent = null,
        createdAt = 0L,
    )

    @Test
    fun `currency always shows two decimals with locale grouping`() {
        formatDataValue(row(RuleField.FieldType.CURRENCY, number = 2340.5), Locale.US) shouldBe "2,340.50"
        formatDataValue(row(RuleField.FieldType.CURRENCY, number = 10.0), Locale.GERMANY) shouldBe "10,00"
    }

    @Test
    fun `currency prefers original text and falls back when blank`() {
        formatDataValue(row(RuleField.FieldType.CURRENCY, text = "249.90 kr", number = 249.9), Locale.US) shouldBe "249.90 kr"
        formatDataValue(row(RuleField.FieldType.CURRENCY, text = "  ", number = 249.9), Locale.US) shouldBe "249.90"
    }

    @Test
    fun `numbers drop trailing zeros`() {
        formatDataValue(row(RuleField.FieldType.NUMBER, number = 1200.0), Locale.US) shouldBe "1,200"
    }

    @Test
    fun `text values are shown as stored and an empty row yields null`() {
        formatDataValue(row(RuleField.FieldType.STRING, text = "hello"), Locale.US) shouldBe "hello"
        formatDataValue(row(RuleField.FieldType.STRING), Locale.US) shouldBe null
    }

    @Test
    fun `an extracted date is an absolute localized date even when it is today`() {
        val today = LocalDate.now()

        val text = formatDataValue(row(RuleField.FieldType.DATE, date = today), Locale.US)

        text shouldBe DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.US).format(today)
    }

    @Test
    fun `an extracted date uses the given locale`() {
        formatDataValue(row(RuleField.FieldType.DATE, date = LocalDate.of(2026, 3, 5)), Locale.US) shouldBe "Mar 5, 2026"
    }

    @Test
    fun `a record field is formatted like a row of the same type and value`() {
        val field = DataRecordField("v", "Amount", RuleField.FieldType.CURRENCY, "249.90 kr", 249.9, null)

        formatDataValue(field, Locale.US) shouldBe "249.90 kr"
        formatDataValue(field.copy(valueText = null), Locale.US) shouldBe "249.90"
    }

    @Test
    fun `a currency total has two decimals, locale grouping and the ISO code`() {
        formatTotalAmount(1240.5, RuleField.FieldType.CURRENCY, "SEK", Locale.US) shouldBe "1,240.50 SEK"
        formatTotalAmount(240.5, RuleField.FieldType.CURRENCY, "SEK", Locale.forLanguageTag("es-ES")) shouldBe "240,50 SEK"
    }

    @Test
    fun `a number total keeps at most two decimals and an optional free-form unit`() {
        formatTotalAmount(42.195, RuleField.FieldType.NUMBER, "km", Locale.US) shouldBe "42.2 km"
        formatTotalAmount(3.0, RuleField.FieldType.NUMBER, null, Locale.US) shouldBe "3"
        formatTotalAmount(3.0, RuleField.FieldType.NUMBER, "  ", Locale.US) shouldBe "3"
    }

    @Test
    fun `summary count is a plain grouped integer without unit`() {
        val total = DataTotal("Amount", RuleField.FieldType.CURRENCY, "SEK", sum = 1.0, count = 12_345, min = 1.0, max = 1.0, latest = 1.0)

        formatSummaryMetric(total, DataSummaryMetric.COUNT, Locale.US) shouldBe "12,345"
    }

    @Test
    fun `summary metrics other than count are formatted as amounts with the unit`() {
        val total = DataTotal("Amount", RuleField.FieldType.CURRENCY, "SEK", sum = 1240.5, count = 18, min = 12.0, max = 410.0, latest = 89.9)

        formatSummaryMetric(total, DataSummaryMetric.SUM, Locale.US) shouldBe "1,240.50 SEK"
        formatSummaryMetric(total, DataSummaryMetric.MAX, Locale.US) shouldBe "410.00 SEK"
        formatSummaryMetric(total, DataSummaryMetric.LATEST, Locale.US) shouldBe "89.90 SEK"
    }
}
