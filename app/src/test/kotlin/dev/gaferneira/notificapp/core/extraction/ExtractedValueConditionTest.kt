package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestGroupCondition
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** Conditions on values a rule extracts, evaluated end to end through [RuleEngine] with realistic notifications. */
class ExtractedValueConditionTest {

    private val engine = RuleEngine()
    private val now = LocalDateTime.of(2026, 7, 6, 12, 0)

    private val amountField = createTestField(
        id = "amount",
        name = "Amount",
        fieldType = RuleField.FieldType.CURRENCY,
        method = RuleField.ExtractionMethod.SmartAmountDetection(),
    )
    private val dateField = createTestField(
        id = "when",
        name = "Delivery",
        fieldType = RuleField.FieldType.DATE,
        method = RuleField.ExtractionMethod.SmartDateDetection(),
    )
    private val declinedField = createTestField(
        id = "declined",
        name = "Declined",
        fieldType = RuleField.FieldType.BOOLEAN,
        method = RuleField.ExtractionMethod.ContainsText(terms = listOf("declined")),
    )

    private fun extracted(
        fieldId: String,
        comparator: ValueComparator,
        value: String = "",
        negate: Boolean = false,
    ) = RuleCondition.ExtractedValueCondition("ev-$fieldId", fieldId, comparator, value, negate)

    private fun matches(
        content: String,
        fields: List<RuleField>,
        conditions: List<RuleCondition>,
        logic: ConditionCombinator = ConditionCombinator.ALL,
        title: String = "Notification",
    ): Boolean {
        val rule = createTestRule(
            conditions = conditions,
            conditionLogic = logic,
            actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = fields)),
        )
        return engine.evaluate(createTestNotification(title = title, content = content), listOf(rule), now).isNotEmpty()
    }

    @Test
    fun `a card amount above the threshold matches`() {
        val condition = extracted("amount", ValueComparator.GREATER_THAN, "500")

        matches("You spent €612.40 at MediaMarkt", listOf(amountField), listOf(condition)) shouldBe true
        matches("You spent €12.40 at Lidl", listOf(amountField), listOf(condition)) shouldBe false
    }

    @Test
    fun `a Spanish formatted amount is compared by its number`() {
        val condition = extracted("amount", ValueComparator.GREATER_OR_EQUAL, "1000")

        matches("Compra de 1.234,56 € en El Corte Inglés", listOf(amountField), listOf(condition)) shouldBe true
        matches("Compra de 234,56 € en Zara", listOf(amountField), listOf(condition)) shouldBe false
    }

    @Test
    fun `less than, less or equal and equals compare numbers`() {
        val text = "You spent €50.00 at Lidl"

        matches(text, listOf(amountField), listOf(extracted("amount", ValueComparator.LESS_THAN, "50.01"))) shouldBe true
        matches(text, listOf(amountField), listOf(extracted("amount", ValueComparator.LESS_OR_EQUAL, "50"))) shouldBe true
        matches(text, listOf(amountField), listOf(extracted("amount", ValueComparator.EQUALS, "50"))) shouldBe true
        matches(text, listOf(amountField), listOf(extracted("amount", ValueComparator.LESS_THAN, "50"))) shouldBe false
    }

    @Test
    fun `negate flips a present value but never a missing one`() {
        val notGreater = extracted("amount", ValueComparator.GREATER_THAN, "500", negate = true)

        matches("You spent €12.40 at Lidl", listOf(amountField), listOf(notGreater)) shouldBe true
        matches("You spent €612.40 at MediaMarkt", listOf(amountField), listOf(notGreater)) shouldBe false
        // No amount at all: the field failed extraction, so the condition is false even when negated
        matches("Your statement is ready", listOf(amountField), listOf(notGreater)) shouldBe false
    }

    @Test
    fun `is present reflects whether the extraction succeeded`() {
        val present = extracted("amount", ValueComparator.IS_PRESENT)

        matches("You spent €12.40 at Lidl", listOf(amountField), listOf(present)) shouldBe true
        matches("Your statement is ready", listOf(amountField), listOf(present)) shouldBe false
    }

    @Test
    fun `a delivery date can be tested against today and against a fixed day`() {
        val isToday = extracted("when", ValueComparator.IS_TODAY)
        val afterToday = extracted("when", ValueComparator.AFTER, "2026-07-06")

        matches("Arriving tomorrow", listOf(dateField), listOf(isToday)) shouldBe false
        matches("Arriving today", listOf(dateField), listOf(isToday)) shouldBe true
        matches("Arriving tomorrow", listOf(dateField), listOf(afterToday)) shouldBe true
        matches("Arriving today", listOf(dateField), listOf(afterToday)) shouldBe false
        matches("Arriving on 2026-07-10", listOf(dateField), listOf(extracted("when", ValueComparator.BEFORE, "2026-07-11"))) shouldBe true
        matches("Arriving on 2026-07-10", listOf(dateField), listOf(extracted("when", ValueComparator.ON, "2026-07-10"))) shouldBe true
    }

    @Test
    fun `a boolean contains text field is tested with is true and is false`() {
        val isTrue = extracted("declined", ValueComparator.IS_TRUE)
        val isFalse = extracted("declined", ValueComparator.IS_FALSE)

        matches("Your card payment was declined", listOf(declinedField), listOf(isTrue)) shouldBe true
        matches("Your card payment was approved", listOf(declinedField), listOf(isTrue)) shouldBe false
        matches("Your card payment was approved", listOf(declinedField), listOf(isFalse)) shouldBe true
    }

    @Test
    fun `a string field is compared by contains or equals ignoring case`() {
        val merchant = createTestField(
            id = "merchant",
            fieldType = RuleField.FieldType.STRING,
            method = RuleField.ExtractionMethod.TextAfterKeyword(keyword = "at "),
        )

        matches("Spent 12.40 at MediaMarkt", listOf(merchant), listOf(extracted("merchant", ValueComparator.CONTAINS, "media"))) shouldBe true
        matches("Spent 12.40 at MediaMarkt", listOf(merchant), listOf(extracted("merchant", ValueComparator.EQUALS, "mediamarkt"))) shouldBe true
        matches("Spent 12.40 at Lidl", listOf(merchant), listOf(extracted("merchant", ValueComparator.CONTAINS, "media"))) shouldBe false
    }

    @Test
    fun `a comparator that does not fit the field type never matches`() {
        matches("You spent €612.40", listOf(amountField), listOf(extracted("amount", ValueComparator.IS_TODAY))) shouldBe false
    }

    @Test
    fun `a condition on an unknown field never matches`() {
        matches("You spent €612.40", listOf(amountField), listOf(extracted("gone", ValueComparator.IS_PRESENT))) shouldBe false
    }

    @Test
    fun `works together with a content condition under ALL`() {
        val conditions = listOf(
            createTestCondition(condition = MatchingCondition.TEXT_CONTENT, operator = MatchingOperator.CONTAINS, value = "spent"),
            extracted("amount", ValueComparator.GREATER_THAN, "500"),
        )

        matches("You spent €612.40 at MediaMarkt", listOf(amountField), conditions) shouldBe true
        matches("You received €612.40 from Ana", listOf(amountField), conditions) shouldBe false
    }

    @Test
    fun `works inside an ANY group next to a content condition`() {
        val group = createTestGroupCondition(
            combinator = ConditionCombinator.ANY,
            children = listOf(
                createTestCondition(condition = MatchingCondition.TEXT_CONTENT, operator = MatchingOperator.CONTAINS, value = "declined"),
                extracted("amount", ValueComparator.GREATER_THAN, "500"),
            ),
        )

        matches("You spent €612.40 at MediaMarkt", listOf(amountField), listOf(group)) shouldBe true
        matches("Payment of €12.40 was declined", listOf(amountField), listOf(group)) shouldBe true
        matches("You spent €12.40 at Lidl", listOf(amountField), listOf(group)) shouldBe false
    }

    @Test
    fun `extraction results are still returned for a matching rule`() {
        val rule = createTestRule(
            conditions = listOf(extracted("amount", ValueComparator.GREATER_THAN, "500")),
            actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = listOf(amountField))),
        )

        val match = engine.evaluate(createTestNotification(content = "You spent €612.40 at MediaMarkt"), listOf(rule), now).single()

        match.extractedData shouldBe mapOf("amount" to "€612.40")
    }
}
