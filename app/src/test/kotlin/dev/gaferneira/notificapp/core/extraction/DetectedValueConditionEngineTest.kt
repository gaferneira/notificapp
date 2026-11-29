package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestGroupCondition
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** [RuleCondition.DetectedValueCondition] evaluated end to end through [RuleEngine] / [RuleMatcher]. */
class DetectedValueConditionEngineTest {

    private val engine = RuleEngine()
    private val now = LocalDateTime.of(2026, 7, 6, 12, 0)

    @Suppress("LongParameterList")
    private fun amount(
        comparator: ValueComparator = ValueComparator.GREATER_THAN,
        value: String = "500",
        unit: String? = null,
        occurrence: Int? = null,
        source: MatchingCondition = MatchingCondition.TITLE_OR_CONTENT,
        negate: Boolean = false,
    ) = RuleCondition.DetectedValueCondition("dv", ValueDetector.AMOUNT, source, occurrence, comparator, value, unit, negate)

    private fun number(
        comparator: ValueComparator = ValueComparator.GREATER_OR_EQUAL,
        value: String = "90",
        unit: String? = null,
        occurrence: Int? = null,
        negate: Boolean = false,
    ) = RuleCondition.DetectedValueCondition("dv", ValueDetector.NUMBER, MatchingCondition.TITLE_OR_CONTENT, occurrence, comparator, value, unit, negate)

    private fun matches(
        condition: RuleCondition,
        content: String?,
        title: String? = "Notification",
    ): Boolean = RuleMatcher.matches(createTestNotification(title = title, content = content), listOf(condition), now)

    @Test
    fun `Given Amount over 500 When content has 612 euros Then it matches`() {
        matches(amount(), "You spent €612.40 at MediaMarkt") shouldBe true
    }

    @Test
    fun `Given Amount over 500 When content has 12 euros Then it does not match`() {
        matches(amount(), "You spent €12.40 at Lidl") shouldBe false
    }

    @Test
    fun `Given a rule with only a detected value condition and no actions When evaluated Then it matches and stores no data`() {
        val rule = createTestRule(conditions = listOf(amount()))
        val notification = createTestNotification(content = "You spent €612.40 at MediaMarkt")

        val result = engine.evaluate(notification, listOf(rule), now)

        result.size shouldBe 1
        result.single().extractedData shouldBe emptyMap()
    }

    @Test
    fun `Given a rule with a detected value condition and a Save data action When evaluated Then fields are extracted only after matching`() {
        val field = createTestField(
            id = "amt",
            fieldType = RuleField.FieldType.CURRENCY,
            method = RuleField.ExtractionMethod.SmartAmountDetection(),
        )
        val rule = createTestRule(
            conditions = listOf(amount()),
            actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = listOf(field))),
        )

        val matched = engine.evaluate(createTestNotification(content = "€612.40 at MediaMarkt"), listOf(rule), now)
        val skipped = engine.evaluate(createTestNotification(content = "€12.40 at Lidl"), listOf(rule), now)

        matched.single().extractedData shouldBe mapOf("amt" to "€612.40")
        skipped shouldBe emptyList()
    }

    @Test
    fun `Given an is present amount When the text has an amount Then it matches`() {
        matches(amount(ValueComparator.IS_PRESENT, value = ""), "Payment of 45,00 SEK received") shouldBe true
    }

    @Test
    fun `Given an is present amount When the text has no amount Then it does not match`() {
        matches(amount(ValueComparator.IS_PRESENT, value = ""), "Your package has shipped") shouldBe false
    }

    @Test
    fun `Given a European formatted amount When compared with at least 1000 Then the value is 1234 point 56`() {
        matches(amount(ValueComparator.GREATER_OR_EQUAL, "1000"), "Compra de 1.234,56 € en El Corte Inglés") shouldBe true
    }

    @Test
    fun `Given a EUR filter When the amount is in euros Then it matches`() {
        matches(amount(unit = "EUR", value = "100"), "€250 charged") shouldBe true
    }

    @Test
    fun `Given a EUR filter When the amount is in SEK Then it does not match`() {
        matches(amount(unit = "EUR", value = "100"), "250 SEK charged") shouldBe false
    }

    @Test
    fun `Given a EUR filter When the amount uses the ambiguous dollar sign Then it does not match`() {
        matches(amount(unit = "EUR", value = "100"), "$250 charged") shouldBe false
    }

    @Test
    fun `Given a lowercase currency filter When the amount is in that currency Then it matches`() {
        matches(amount(unit = "eur", value = "100"), "250 EUR charged") shouldBe true
    }

    @Test
    fun `Given a currency filter When the amount has no currency Then it does not match`() {
        matches(amount(unit = "EUR", value = "100"), "Charged 250 at the shop") shouldBe false
    }

    @Test
    fun `Given a negated currency filter When the amount is in another currency Then it is still false`() {
        matches(amount(unit = "EUR", value = "100", negate = true), "250 SEK charged") shouldBe false
    }

    @Test
    fun `Given a negated currency filter When the amount has an ambiguous unit Then it is still false`() {
        matches(amount(unit = "EUR", value = "100", negate = true), "$250 charged") shouldBe false
    }

    @Test
    fun `Given a percent number condition When the text says 92 percent Then it matches`() {
        matches(number(unit = "%"), "Battery at 92%") shouldBe true
    }

    @Test
    fun `Given a percent number condition When the number carries GB Then it does not match`() {
        matches(number(unit = "%"), "Storage 92 GB used") shouldBe false
    }

    @Test
    fun `Given a lowercase unit filter When the number has that canonical unit Then it matches`() {
        matches(number(unit = "gb", value = "90"), "Storage 92 GB used") shouldBe true
    }

    @Test
    fun `Given a number condition without a unit When a unit is present Then any unit matches`() {
        matches(number(value = "90"), "Storage 92 GB used") shouldBe true
    }

    @Test
    fun `Given occurrence Last When the last amount is above the threshold Then it matches`() {
        matches(amount(value = "1000", occurrence = -1), "Transfer of 200 EUR. Balance: 5,000 EUR") shouldBe true
    }

    @Test
    fun `Given occurrence Auto When the big amount is a balance Then it does not match`() {
        matches(amount(value = "1000", occurrence = null), "Transfer of 200 EUR. Balance: 5,000 EUR") shouldBe false
    }

    @Test
    fun `Given occurrence 2 When there is only one amount Then it does not match`() {
        matches(amount(value = "1", occurrence = 2), "Spent 200 EUR") shouldBe false
    }

    @Test
    fun `Given an occurrence of zero When evaluated Then it does not match`() {
        matches(amount(value = "1", occurrence = 0), "Spent 200 EUR") shouldBe false
    }

    @Test
    fun `Given title or content When only the content has the amount Then it matches`() {
        matches(amount(), "€612.40 at MediaMarkt", title = "Card payment") shouldBe true
    }

    @Test
    fun `Given title or content When only the title has the amount Then it matches`() {
        matches(amount(), "Thanks for shopping", title = "€612.40 charged") shouldBe true
    }

    @Test
    fun `Given title or content When each side has half of the digits Then they are not concatenated`() {
        matches(amount(ValueComparator.EQUALS, "12.34"), "34", title = "12") shouldBe false
    }

    @Test
    fun `Given a negated title or content condition When the content satisfies it Then it does not match`() {
        matches(amount(negate = true), "€612.40 at MediaMarkt", title = "Card payment") shouldBe false
    }

    @Test
    fun `Given a negated title or content condition When no side satisfies it but one has an amount Then it matches`() {
        matches(amount(negate = true), "€12.40 at Lidl", title = "Card payment") shouldBe true
    }

    @Test
    fun `Given a negated amount condition When nothing is detected Then it is false`() {
        matches(amount(negate = true), "Your package has shipped") shouldBe false
    }

    @Test
    fun `Given a title only source When the amount is in the content Then it does not match`() {
        matches(amount(source = MatchingCondition.TITLE), "€612.40 at MediaMarkt", title = "Card payment") shouldBe false
    }

    @Test
    fun `Given a content only source When the amount is in the content Then it matches`() {
        matches(amount(source = MatchingCondition.TEXT_CONTENT), "€612.40 at MediaMarkt", title = "Card payment") shouldBe true
    }

    @Test
    fun `Given a disallowed source When evaluated Then it does not match even when negated`() {
        matches(amount(source = MatchingCondition.APP_NAME, negate = true), "€612.40") shouldBe false
    }

    @Test
    fun `Given an unparseable operand When evaluated Then it does not match even when negated`() {
        matches(amount(value = "lots"), "€612.40") shouldBe false
        matches(amount(value = "lots", negate = true), "€612.40") shouldBe false
    }

    @Test
    fun `Given a comparator outside the allowed set When evaluated Then it does not match even when negated`() {
        matches(amount(ValueComparator.CONTAINS, "6"), "€612.40") shouldBe false
        matches(amount(ValueComparator.CONTAINS, "6", negate = true), "€612.40") shouldBe false
    }

    @Test
    fun `Given missing title and content When evaluated Then it does not match`() {
        matches(amount(), content = null, title = null) shouldBe false
        matches(amount(negate = true), content = null, title = null) shouldBe false
    }

    @Test
    fun `Given a detected value condition inside a group When evaluated Then the group sees its result`() {
        val group = createTestGroupCondition(combinator = ConditionCombinator.ANY, children = listOf(amount()))

        matches(group, "€612.40 at MediaMarkt") shouldBe true
        matches(group, "€12.40 at Lidl") shouldBe false
    }

    @Test
    fun `Given the editor live check When a detected value condition is evaluated alone Then it needs no fields`() {
        val notification = createTestNotification(content = "You spent €612.40 at MediaMarkt")

        engine.matchesCondition(notification, amount(), fields = emptyList(), now = now) shouldBe true
    }

    @Test
    fun `Given the same text When detected by the condition and by an equivalent field Then the value read is identical`() {
        val field = createTestField(
            fieldType = RuleField.FieldType.CURRENCY,
            method = RuleField.ExtractionMethod.SmartAmountDetection(),
        )
        val text = "Compra de 1.234,56 € en El Corte Inglés"
        val extracted = (FieldExtractor.extract(text, field) as ExtractionResult.Success).value
        val fieldNumber = ExtractedValueParser.parse(field, extracted, now.toLocalDate(), java.time.ZoneOffset.UTC).number

        matches(amount(ValueComparator.EQUALS, fieldNumber.toString()), text) shouldBe true
    }
}
