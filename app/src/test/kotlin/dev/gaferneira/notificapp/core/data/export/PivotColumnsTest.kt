package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.domain.model.RuleField
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PivotColumnsTest {

    private fun profile(name: String, type: RuleField.FieldType = RuleField.FieldType.STRING, unit: String? = null) = PivotFieldProfile(name, type, unit)

    @Test
    fun `the rule's current field order comes first, then snapshot-only fields in first-seen order`() {
        val columns = PivotColumns.resolve(
            ruleFieldOrder = listOf("Merchant", "Amount"),
            profile = listOf(profile("Legacy"), profile("Amount"), profile("Merchant"), profile("Other")),
        )

        columns.fieldNames shouldBe listOf("Merchant", "Amount", "Legacy", "Other")
    }

    @Test
    fun `rule fields without any data stay as columns`() {
        PivotColumns.resolve(listOf("A", "B"), emptyList()).fieldNames shouldBe listOf("A", "B")
    }

    @Test
    fun `a deleted rule falls back to first-seen order`() {
        PivotColumns.resolve(emptyList(), listOf(profile("X"), profile("Y"), profile("X"))).fieldNames shouldBe listOf("X", "Y")
    }

    @Test
    fun `only numeric fields with a non-blank unit get a unit column`() {
        val columns = PivotColumns.resolve(
            ruleFieldOrder = listOf("Amount", "Distance", "Count", "Note"),
            profile = listOf(
                profile("Amount", RuleField.FieldType.CURRENCY, "SEK"),
                profile("Distance", RuleField.FieldType.NUMBER, "km"),
                profile("Count", RuleField.FieldType.NUMBER, null),
                profile("Note", RuleField.FieldType.STRING, "x"),
            ),
        )

        columns.unitFields shouldBe setOf("Amount", "Distance")
    }

    @Test
    fun `a field with mixed units still has one unit column`() {
        val columns = PivotColumns.resolve(
            listOf("Amount"),
            listOf(profile("Amount", RuleField.FieldType.CURRENCY, "SEK"), profile("Amount", RuleField.FieldType.CURRENCY, "EUR")),
        )

        columns.unitFields shouldBe setOf("Amount")
    }
}
