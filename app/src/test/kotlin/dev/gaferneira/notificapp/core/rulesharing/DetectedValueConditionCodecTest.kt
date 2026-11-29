package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import dev.gaferneira.notificapp.testutil.createTestGroupCondition
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

/** Wire format and import rules of conditions on detected numbers and amounts. */
class DetectedValueConditionCodecTest {

    @Suppress("LongParameterList")
    private fun condition(
        detector: ValueDetector = ValueDetector.AMOUNT,
        source: MatchingCondition = MatchingCondition.TITLE_OR_CONTENT,
        occurrence: Int? = null,
        comparator: ValueComparator = ValueComparator.GREATER_THAN,
        value: String = "500",
        unit: String? = null,
        negate: Boolean = false,
    ) = RuleCondition.DetectedValueCondition("dv-1", detector, source, occurrence, comparator, value, unit, negate)

    private fun ruleWith(vararg conditions: RuleCondition): Rule = createTestRule(conditions = conditions.toList())

    private fun decode(rule: Rule) = RuleJsonCodec.decode(RuleJsonCodec.encode(rule))

    private fun decodeEdited(rule: Rule, from: String, to: String) = RuleJsonCodec.decode(RuleJsonCodec.encode(rule).replace(from, to))

    @Test
    fun `Given a detected value condition When encoded Then the wire uses snake_case names`() {
        val encoded = RuleJsonCodec.encode(ruleWith(condition(unit = "EUR", occurrence = -1, negate = true)))

        encoded shouldContain "\"type\": \"detected_value\""
        encoded shouldContain "\"detector\": \"amount\""
        encoded shouldContain "\"source\": \"title_or_content\""
        encoded shouldContain "\"comparator\": \"greater_than\""
        encoded shouldContain "\"unit\": \"EUR\""
    }

    @Test
    fun `Given a detected value condition When round-tripped through the wire format Then it is unchanged`() {
        val rule = ruleWith(condition(ValueDetector.NUMBER, MatchingCondition.TITLE, 2, ValueComparator.LESS_OR_EQUAL, "9.5", "GB", negate = true))

        decode(rule).getOrThrow().single().rule.conditions shouldBe rule.conditions
    }

    @Test
    fun `Given an is present condition with no value When imported Then it is accepted`() {
        decode(ruleWith(condition(comparator = ValueComparator.IS_PRESENT, value = ""))).isSuccess shouldBe true
    }

    @Test
    fun `Given a non numeric operand When imported Then it is rejected`() {
        decode(ruleWith(condition(value = "lots"))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given an unknown detector When imported Then it is rejected`() {
        decodeEdited(ruleWith(condition()), "\"amount\"", "\"colour\"").exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given an unknown comparator When imported Then it is rejected`() {
        decodeEdited(ruleWith(condition()), "greater_than", "roughly").exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given a comparator that is not allowed for detected values When imported Then it is rejected`() {
        decode(ruleWith(condition(comparator = ValueComparator.CONTAINS, value = "5"))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given an unknown source When imported Then it is rejected`() {
        decodeEdited(ruleWith(condition()), "title_or_content", "somewhere").exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given a source that is not allowed for detected values When imported Then it is rejected`() {
        decode(ruleWith(condition(source = MatchingCondition.APP_NAME))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given an occurrence of zero When imported Then it is rejected`() {
        decode(ruleWith(condition(occurrence = 0))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given an occurrence below minus one When imported Then it is rejected`() {
        decode(ruleWith(condition(occurrence = -2))).exceptionOrNull()
            .shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given the occurrences Auto, Nth and Last When imported Then they are accepted`() {
        listOf(null, 1, 3, -1).forEach { occurrence ->
            decode(ruleWith(condition(occurrence = occurrence))).isSuccess shouldBe true
        }
    }

    @Test
    fun `Given an invalid detected value condition in a nested group When imported Then it is rejected`() {
        val inner = createTestGroupCondition(id = "inner", children = listOf(condition(value = "lots")))
        val outer = createTestGroupCondition(id = "outer", combinator = ConditionCombinator.ANY, children = listOf(inner))

        decode(ruleWith(outer)).exceptionOrNull().shouldBeInstanceOf<RuleImportFailure.InvalidDetectedValueCondition>()
    }

    @Test
    fun `Given a rule file with the greater_than comparator and value lots When decoded Then nothing is imported`() {
        val encoded = RuleJsonCodec.encode(ruleWith(condition())).replace("\"value\": \"500\"", "\"value\": \"lots\"")

        RuleJsonCodec.decode(encoded).isFailure shouldBe true
    }
}
