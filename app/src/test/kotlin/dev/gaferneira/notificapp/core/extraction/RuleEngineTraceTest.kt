package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestDayOfWeekCondition
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestGroupCondition
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneOffset

class RuleEngineTraceTest {

    private val engine = RuleEngine()
    private val now = LocalDateTime.of(2026, 7, 6, 12, 0) // a Monday
    private val notification = createTestNotification(
        title = "ICA Kvantum",
        content = "Totalt: 153,50 kr",
        rawContent = "ICA Kvantum\nTotalt: 153,50 kr",
    )

    private val totalField = createTestField(id = "total", method = RuleField.ExtractionMethod.TextAfterKeyword(keyword = "Totalt: "))
    private val missingField = createTestField(id = "missing", method = RuleField.ExtractionMethod.TextAfterKeyword(keyword = "Nope: "))
    private val amountField = createTestField(
        id = "amount",
        fieldType = RuleField.FieldType.CURRENCY,
        method = RuleField.ExtractionMethod.SmartAmountDetection(),
    )

    private fun titleContains(value: String) = createTestCondition(condition = MatchingCondition.TITLE, operator = MatchingOperator.CONTAINS, value = value)

    private fun ruleOf(vararg fields: RuleField, conditions: List<RuleCondition> = emptyList(), logic: ConditionCombinator = ConditionCombinator.ALL) = createTestRule(
        conditions = conditions,
        conditionLogic = logic,
        actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = fields.toList())),
    )

    private fun trace(rule: Rule) = engine.trace(notification, rule, now, ZoneOffset.UTC)

    @Test
    fun `matching rule extracts after its conditions and reports each field`() {
        val rule = ruleOf(totalField, conditions = listOf(titleContains("ICA")))

        val trace = trace(rule)

        trace.ruleId shouldBe rule.id
        trace.matched shouldBe true
        trace.extractedBeforeConditions shouldBe false
        trace.conditions.outcome shouldBe TraceOutcome.PASSED
        trace.extraction!!.single().result.shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "153,50 kr"
        trace.extractedData shouldBe mapOf("total" to "153,50 kr")
    }

    @Test
    fun `non-matching rule does not extract`() {
        val trace = trace(ruleOf(totalField, conditions = listOf(titleContains("Coop"))))

        trace.matched shouldBe false
        trace.extraction shouldBe null
        trace.extractedBeforeConditions shouldBe false
        trace.conditions.outcome shouldBe TraceOutcome.FAILED
        trace.extractedData shouldBe emptyMap()
    }

    @Test
    fun `failed field is reported with its reason and left out of the data`() {
        val trace = trace(ruleOf(totalField, missingField, conditions = listOf(titleContains("ICA"))))

        trace.matched shouldBe true
        val failure = trace.extraction!![1].result.shouldBeInstanceOf<ExtractionResult.Failure>()
        failure.reason shouldBe ExtractionFailureReason.KeywordNotFound("Nope: ")
        trace.extractedData shouldBe mapOf("total" to "153,50 kr")
    }

    @Test
    fun `global rule with no save data has an empty extraction`() {
        val trace = trace(createTestRule())

        trace.matched shouldBe true
        trace.conditions.outcome shouldBe TraceOutcome.PASSED
        trace.extraction shouldBe emptyList()
        trace.extractedData shouldBe emptyMap()
    }

    @Test
    fun `rule with an extracted value condition extracts before the conditions even if it does not match`() {
        val condition = RuleCondition.ExtractedValueCondition("ev", "amount", ValueComparator.GREATER_THAN, "1000")
        val trace = trace(ruleOf(amountField, conditions = listOf(condition)))

        trace.extractedBeforeConditions shouldBe true
        trace.matched shouldBe false
        trace.extraction!!.single().field shouldBe amountField
        trace.extraction!!.single().result.shouldBeInstanceOf<ExtractionResult.Success>()
        val leaf = trace.conditions.children.single().shouldBeInstanceOf<ConditionTrace.Leaf>()
        leaf.observed.shouldBeInstanceOf<Observed.Extracted>().value?.number shouldBe 153.5
        trace.extractedData shouldBe emptyMap()
    }

    @Test
    fun `rule whose extracted value field failed reports the failure and the failing condition`() {
        val condition = RuleCondition.ExtractedValueCondition("ev", "missing", ValueComparator.IS_PRESENT)
        val trace = trace(ruleOf(missingField, conditions = listOf(condition)))

        trace.matched shouldBe false
        trace.extraction!!.single().result.shouldBeInstanceOf<ExtractionResult.Failure>()
        trace.conditions.children.single().outcome shouldBe TraceOutcome.FAILED
    }

    @Test
    fun `trace carries the condition short-circuit`() {
        val rule = ruleOf(totalField, conditions = listOf(titleContains("Coop"), titleContains("ICA")))

        trace(rule).conditions.children.map { it.outcome } shouldBe listOf(TraceOutcome.FAILED, TraceOutcome.NOT_EVALUATED)
    }

    @Test
    fun `trace and evaluate agree over a representative set of rules and notifications`() {
        val notifications = listOf(
            notification,
            createTestNotification(title = null, content = null),
            createTestNotification(title = "Pago recibido", content = "Total 612.40 EUR delivered"),
            createTestNotification(title = "Coop", content = "Totalt: 99 kr"),
        )
        val extractedCondition = { id: String, comparator: ValueComparator, v: String -> RuleCondition.ExtractedValueCondition("e", id, comparator, v) }
        val rules = listOf(
            createTestRule(id = "global"),
            ruleOf(totalField),
            ruleOf(totalField, missingField, conditions = listOf(titleContains("ICA"))),
            ruleOf(totalField, conditions = listOf(titleContains("Coop"))),
            ruleOf(totalField, conditions = listOf(titleContains("ICA"), titleContains("Coop")), logic = ConditionCombinator.ANY),
            ruleOf(totalField, conditions = listOf(createTestDayOfWeekCondition(days = setOf(DayOfWeek.FRIDAY)))),
            ruleOf(totalField, conditions = listOf(createTestGroupCondition(children = emptyList()))),
            ruleOf(totalField, conditions = listOf(createTestGroupCondition(combinator = ConditionCombinator.ANY, children = listOf(titleContains("zz"), titleContains("Coop"))))),
            ruleOf(amountField, conditions = listOf(extractedCondition("amount", ValueComparator.GREATER_THAN, "100"))),
            ruleOf(amountField, conditions = listOf(extractedCondition("amount", ValueComparator.IS_PRESENT, ""), titleContains("Coop"))),
            ruleOf(missingField, conditions = listOf(extractedCondition("missing", ValueComparator.IS_PRESENT, ""))),
            ruleOf(
                conditions = listOf(
                    RuleCondition.DetectedValueCondition("d", dev.gaferneira.notificapp.domain.model.ValueDetector.AMOUNT, comparator = ValueComparator.GREATER_THAN, value = "100"),
                ),
            ),
        )

        for (n in notifications) {
            for (rule in rules) {
                val evaluated = engine.evaluate(n, listOf(rule), now, ZoneOffset.UTC)
                val traced = engine.trace(n, rule, now, ZoneOffset.UTC)
                traced.matched shouldBe evaluated.isNotEmpty()
                traced.extractedData shouldBe (evaluated.singleOrNull()?.extractedData ?: emptyMap())
            }
        }
    }
}
