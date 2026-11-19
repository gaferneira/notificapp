package dev.gaferneira.notificapp.domain.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DataRecordTest {

    private fun field(name: String, type: RuleField.FieldType) = DataRecordField(
        valueId = "v-$name",
        name = name,
        type = type,
        valueText = null,
        valueNumber = null,
        valueDate = null,
    )

    private fun record(vararg fields: DataRecordField) = DataRecord(
        executionId = "e1",
        notificationId = "n1",
        ruleName = "Rule",
        packageName = "com.a",
        appName = "A",
        createdAt = 0L,
        fields = fields.toList(),
    )

    @Test
    fun `the first currency or number field is prominent even when it is not first`() {
        val amount = field("Amount", RuleField.FieldType.CURRENCY)

        record(field("Merchant", RuleField.FieldType.STRING), amount, field("Qty", RuleField.FieldType.NUMBER)).prominentField() shouldBe amount
    }

    @Test
    fun `a number field is prominent when there is no currency`() {
        val km = field("Distance", RuleField.FieldType.NUMBER)

        record(field("Driver", RuleField.FieldType.STRING), km).prominentField() shouldBe km
    }

    @Test
    fun `without a numeric field the first field is prominent`() {
        val merchant = field("Merchant", RuleField.FieldType.STRING)

        record(merchant, field("Date", RuleField.FieldType.DATE)).prominentField() shouldBe merchant
    }

    @Test
    fun `a record without fields has no prominent field`() {
        record().prominentField() shouldBe null
    }
}
