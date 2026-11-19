package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.RuleField
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test
import java.io.StringWriter
import java.time.LocalDate
import java.time.ZoneId

class DataPivotJsonSerializerTest {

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

    private fun record(id: String, vararg fields: DataRecordField) = DataRecord(
        executionId = id,
        notificationId = "n-$id",
        ruleName = "Bank",
        packageName = "com.bank",
        appName = "Bank App",
        createdAt = 1_000L,
        fields = fields.toList(),
    )

    /** Streams [batches] like the repository does and parses the result as one JSON array. */
    private fun render(vararg batches: List<DataRecord>): JsonArray {
        val writer = StringWriter()
        DataJsonSerializer.writeArrayStart(writer)
        batches.forEachIndexed { index, batch ->
            DataPivotJsonSerializer.writeRecords(writer, batch, columns, isFirstBatch = index == 0, zone = zone)
        }
        DataJsonSerializer.writeArrayEnd(writer)
        return Json.parseToJsonElement(writer.toString()) as JsonArray
    }

    @Test
    fun `one object per record with the documented top-level keys`() {
        val array = render(listOf(record("e1", field("Merchant", text = "ICA"))))

        val obj = array.single().jsonObject
        obj.keys.toList() shouldBe listOf("capturedAt", "app", "rule", "captureId", "notificationId", "fields", "units")
        obj["capturedAt"] shouldBe JsonPrimitive("1970-01-01T01:00:01+01:00")
        obj["app"] shouldBe JsonPrimitive("Bank App")
        obj["rule"] shouldBe JsonPrimitive("Bank")
        obj["captureId"] shouldBe JsonPrimitive("e1")
        obj["notificationId"] shouldBe JsonPrimitive("n-e1")
    }

    @Test
    fun `fields follow the column order, numbers are JSON numbers, dates ISO strings and missing values null`() {
        val array = render(
            listOf(
                record(
                    "e1",
                    field("Date", RuleField.FieldType.DATE, date = LocalDate.of(2026, 10, 30)),
                    field("Amount", RuleField.FieldType.CURRENCY, text = "249.90 kr", number = 249.9, unit = "SEK"),
                ),
            ),
        )

        val fields = array.single().jsonObject["fields"]!!.jsonObject
        fields.keys.toList() shouldBe listOf("Merchant", "Amount", "Date")
        fields["Merchant"] shouldBe JsonNull
        (fields["Amount"] as JsonPrimitive).doubleOrNull shouldBe 249.9
        fields["Date"] shouldBe JsonPrimitive("2026-10-30")
    }

    @Test
    fun `units only list numeric fields that carry one`() {
        val array = render(
            listOf(
                record("e1", field("Amount", RuleField.FieldType.CURRENCY, number = 1.0, unit = "SEK")),
                record("e2", field("Amount", RuleField.FieldType.CURRENCY, number = 2.0)),
                record("e3", field("Merchant", text = "ICA", unit = "ignored")),
            ),
        )

        array[0].jsonObject["units"] shouldBe JsonObject(mapOf("Amount" to JsonPrimitive("SEK")))
        array[1].jsonObject["units"] shouldBe JsonObject(emptyMap())
        array[2].jsonObject["units"] shouldBe JsonObject(emptyMap())
    }

    @Test
    fun `records of several batches form one well-formed array in order`() {
        val array = render(
            listOf(record("e1"), record("e2")),
            listOf(record("e3")),
        )

        array.map { it.jsonObject["captureId"] } shouldBe listOf(JsonPrimitive("e1"), JsonPrimitive("e2"), JsonPrimitive("e3"))
    }

    @Test
    fun `text with quotes and control characters is escaped`() {
        val array = render(listOf(record("e1", field("Merchant", text = "He said \"hi\"\n"))))

        array.single().jsonObject["fields"]!!.jsonObject["Merchant"] shouldBe JsonPrimitive("He said \"hi\"\n")
    }

    @Test
    fun `no records is an empty array`() {
        render() shouldBe JsonArray(emptyList())
    }
}
