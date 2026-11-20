package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.core.data.local.mapper.RuleConditionMapper
import dev.gaferneira.notificapp.core.rulesharing.RuleJsonCodec.withFreshIdentityForImport
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.saveDataFields
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestGroupCondition
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Test

/** Storage, wire format and import rules of conditions on extracted values. */
class ExtractedValueConditionCodecTest {

    private val amount = createTestField(
        id = "f-amount",
        name = "Amount",
        fieldType = RuleField.FieldType.CURRENCY,
        method = RuleField.ExtractionMethod.SmartAmountDetection(),
    )
    private val delivery = createTestField(
        id = "f-date",
        name = "Delivery",
        fieldType = RuleField.FieldType.DATE,
        method = RuleField.ExtractionMethod.SmartDateDetection(),
    )

    private fun condition(
        fieldId: String = "f-amount",
        comparator: ValueComparator = ValueComparator.GREATER_THAN,
        value: String = "500",
        negate: Boolean = false,
        id: String = "c1",
    ) = RuleCondition.ExtractedValueCondition(id, fieldId, comparator, value, negate)

    private fun ruleWith(vararg conditions: RuleCondition): Rule = createTestRule(
        conditions = conditions.toList(),
        actions = listOf(createTestAction(id = "a1", type = ActionType.SAVE_DATA, fields = listOf(amount, delivery))),
    )

    private fun decode(rule: Rule) = RuleJsonCodec.decode(RuleJsonCodec.encode(rule))

    @Test
    fun `an extracted value condition round-trips through the wire format with snake_case values`() {
        val rule = ruleWith(condition(negate = true))

        val encoded = RuleJsonCodec.encode(rule)

        encoded shouldContain "\"type\": \"extracted_value\""
        encoded shouldContain "\"fieldId\": \"f-amount\""
        encoded shouldContain "\"comparator\": \"greater_than\""
        RuleJsonCodec.decode(encoded).getOrThrow().single().rule.conditions shouldBe rule.conditions
    }

    @Test
    fun `an extracted value condition round-trips through storage`() {
        val original = condition(comparator = ValueComparator.IS_TODAY, value = "")

        val loaded = RuleConditionMapper.toDomain(RuleConditionMapper.toEntity(original, "rule-1"))

        loaded shouldBe original
    }

    @Test
    fun `import rejects a condition on a field the rule does not extract`() {
        decode(ruleWith(condition(fieldId = "missing"))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidExtractedValueCondition>()
    }

    @Test
    fun `import rejects a comparator that does not fit the field type`() {
        decode(ruleWith(condition(fieldId = "f-date", comparator = ValueComparator.GREATER_THAN, value = "5"))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidExtractedValueCondition>()
    }

    @Test
    fun `import rejects an operand that does not parse`() {
        decode(ruleWith(condition(value = "lots"))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidExtractedValueCondition>()
        decode(ruleWith(condition(fieldId = "f-date", comparator = ValueComparator.AFTER, value = "tomorrow"))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidExtractedValueCondition>()
    }

    @Test
    fun `import rejects a condition inside a nested group that refers to a missing field`() {
        val group = createTestGroupCondition(combinator = ConditionCombinator.ANY, children = listOf(condition(fieldId = "gone")))

        decode(ruleWith(group)).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.InvalidExtractedValueCondition>()
    }

    @Test
    fun `import rejects an unknown comparator`() {
        val encoded = RuleJsonCodec.encode(ruleWith(condition())).replace("greater_than", "roughly")

        RuleJsonCodec.decode(encoded).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.UnknownValue>()
    }

    @Test
    fun `import accepts valid conditions of every field type`() {
        val rule = ruleWith(
            condition(),
            condition(id = "c2", fieldId = "f-date", comparator = ValueComparator.AFTER, value = "2026-07-06"),
            condition(id = "c3", fieldId = "f-date", comparator = ValueComparator.IS_TODAY, value = ""),
            condition(id = "c4", comparator = ValueComparator.IS_PRESENT, value = ""),
        )

        decode(rule).isSuccess shouldBe true
    }

    @Test
    fun `fresh identity on import remaps condition field ids to the regenerated field ids`() {
        val group = createTestGroupCondition(
            children = listOf(condition(id = "c2", fieldId = "f-date", comparator = ValueComparator.IS_TODAY, value = "")),
        )
        val imported = decode(ruleWith(condition(), group)).getOrThrow().single().rule.withFreshIdentityForImport()

        val fieldIds = imported.saveDataFields().associate { it.name to it.id }
        val top = imported.conditions[0].shouldBeInstanceOf<RuleCondition.ExtractedValueCondition>()
        val nested = (imported.conditions[1] as RuleCondition.Group).children.single()
            .shouldBeInstanceOf<RuleCondition.ExtractedValueCondition>()

        top.fieldId shouldBe fieldIds.getValue("Amount")
        nested.fieldId shouldBe fieldIds.getValue("Delivery")
        (top.fieldId == "f-amount") shouldBe false
    }

    @Test
    fun `an imported rule with extracted conditions keeps the persistent field ids in sync`() {
        val imported = decode(ruleWith(condition())).getOrThrow().single().rule.withFreshIdentityForImport()

        // Re-encoding must still pass import validation: the condition points at an existing field
        RuleJsonCodec.decode(RuleJsonCodec.encode(imported)).isSuccess shouldBe true
        persistentListOf(imported.conditions.single()).single().shouldBeInstanceOf<RuleCondition.ExtractedValueCondition>()
    }
}
