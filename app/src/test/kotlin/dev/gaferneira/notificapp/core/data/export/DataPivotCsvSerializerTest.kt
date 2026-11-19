package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.RuleField
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.StringWriter
import java.time.LocalDate
import java.time.ZoneId

class DataPivotCsvSerializerTest {

    private val zone = ZoneId.of("+01:00")
    private val columns = PivotColumns(fieldNames = listOf("Merchant", "Amount", "Date"), unitFields = setOf("Amount"))

    @Suppress("LongParameterList") // test fixture builder
    private fun field(
        name: String,
        type: RuleField.FieldType = RuleField.FieldType.STRING,
        text: String? = null,
        number: Double? = null,
        date: LocalDate? = null,
        unit: String? = null,
    ) = DataRecordField("v-$name", name, type, text, number, date, unit)

    private fun record(id: String, createdAt: Long, vararg fields: DataRecordField) = DataRecord(
        executionId = id,
        notificationId = "n-$id",
        ruleName = "Bank",
        packageName = "com.bank",
        appName = "Bank App",
        createdAt = createdAt,
        fields = fields.toList(),
    )

    private fun render(vararg records: DataRecord, columns: PivotColumns = this.columns): List<String> {
        val writer = StringWriter()
        DataPivotCsvSerializer.writeHeader(writer, columns)
        DataPivotCsvSerializer.writeRecords(writer, records.toList(), columns, zone)
        return writer.toString().trim().split("\r\n")
    }

    @Test
    fun `header lists time, app, the fields with a unit column after unit fields, then ids`() {
        render() shouldBe listOf("Timestamp,App,Merchant,Amount,Amount unit,Date,Capture ID,Notification ID")
    }

    @Test
    fun `one row per record with numeric values as plain numbers and the unit in its own column`() {
        val rows = render(
            record(
                "e1",
                1_000L,
                field("Merchant", text = "ICA"),
                field("Amount", RuleField.FieldType.CURRENCY, text = "1 249,90 kr", number = 1249.9, unit = "SEK"),
                field("Date", RuleField.FieldType.DATE, date = LocalDate.of(2026, 10, 30)),
            ),
        )

        rows[1] shouldBe "1970-01-01T01:00:01+01:00,Bank App,ICA,1249.9,SEK,2026-10-30,e1,n-e1"
    }

    @Test
    fun `a missing field leaves empty cells, including its unit cell`() {
        val rows = render(record("e1", 1_000L, field("Merchant", text = "Coop")))

        rows[1] shouldBe "1970-01-01T01:00:01+01:00,Bank App,Coop,,,,e1,n-e1"
    }

    @Test
    fun `whole numbers drop the trailing zero and large ones never use an exponent`() {
        val rows = render(
            record("e1", 1_000L, field("Amount", RuleField.FieldType.NUMBER, number = 80.0)),
            record("e2", 1_000L, field("Amount", RuleField.FieldType.NUMBER, number = 12_000_000.0)),
        )

        rows[1].split(",")[3] shouldBe "80"
        rows[2].split(",")[3] shouldBe "12000000"
    }

    @Test
    fun `a field that is not in the columns is not exported`() {
        val rows = render(record("e1", 1_000L, field("Merchant", text = "ICA"), field("Surprise", text = "x")))

        rows[1].contains("x") shouldBe false
    }

    @Test
    fun `cells are RFC-4180 escaped and neutralized against formula injection`() {
        val rows = render(
            record("e1", 1_000L, field("Merchant", text = "=HYPERLINK(\"http://evil\",\"x\")")),
            record("e2", 1_000L, field("Merchant", text = "Smith, \"Bob\"")),
        )

        rows[1].contains("\"'=HYPERLINK(\"\"http://evil\"\",\"\"x\"\")\"") shouldBe true
        rows[2].contains("\"Smith, \"\"Bob\"\"\"") shouldBe true
    }

    @Test
    fun `a field name that needs escaping is escaped in the header`() {
        val header = render(columns = PivotColumns(listOf("Total, net", "=Sum"), emptySet())).single()

        header shouldBe "Timestamp,App,\"Total, net\",'=Sum,Capture ID,Notification ID"
    }

    @Test
    fun `no records still yields a valid header-only file`() {
        val writer = StringWriter()

        DataPivotCsvSerializer.writeHeader(writer, columns)
        DataPivotCsvSerializer.writeRecords(writer, emptyList(), columns, zone)

        writer.toString() shouldBe "Timestamp,App,Merchant,Amount,Amount unit,Date,Capture ID,Notification ID\r\n"
    }
}
