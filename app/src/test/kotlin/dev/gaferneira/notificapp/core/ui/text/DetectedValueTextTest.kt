package dev.gaferneira.notificapp.core.ui.text

import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DetectedValueTextTest {

    private fun res(id: Int, vararg args: Any) = UiText.StringResource(id, arrayOf(*args))

    @Suppress("LongParameterList")
    private fun condition(
        detector: ValueDetector = ValueDetector.AMOUNT,
        comparator: ValueComparator = ValueComparator.GREATER_THAN,
        value: String = "500",
        unit: String? = null,
        occurrence: Int? = null,
        source: MatchingCondition = MatchingCondition.TITLE_OR_CONTENT,
        negate: Boolean = false,
    ) = RuleCondition.DetectedValueCondition(
        id = "c",
        detector = detector,
        source = source,
        occurrence = occurrence,
        comparator = comparator,
        value = value,
        unit = unit,
        negate = negate,
    )

    @Test
    fun `amount with a unit reads name symbol and operand with unit`() {
        condition(unit = "EUR").summaryParts() shouldBe
            listOf(res(R.string.condition_detected_amount), res(R.string.condition_symbol_gt), UiText.DynamicString("500 EUR"))
    }

    @Test
    fun `number at least reads the percent unit`() {
        condition(detector = ValueDetector.NUMBER, comparator = ValueComparator.GREATER_OR_EQUAL, value = "90", unit = "%").summaryParts() shouldBe
            listOf(res(R.string.condition_detected_number), res(R.string.condition_symbol_gte), UiText.DynamicString("90 %"))
    }

    @Test
    fun `has any reads has an amount without operand`() {
        condition(comparator = ValueComparator.IS_PRESENT, value = "").summaryParts() shouldBe
            listOf(res(R.string.condition_detected_has_amount))
    }

    @Test
    fun `negated has any on a number reads has no number`() {
        condition(detector = ValueDetector.NUMBER, comparator = ValueComparator.IS_PRESENT, value = "", negate = true).summaryParts() shouldBe
            listOf(res(R.string.condition_detected_has_no_number))
    }

    @Test
    fun `last occurrence prefixes the name`() {
        condition(comparator = ValueComparator.LESS_THAN, value = "20", occurrence = -1).summaryParts() shouldBe
            listOf(res(R.string.condition_detected_amount_last), res(R.string.condition_symbol_lt), UiText.DynamicString("20"))
    }

    @Test
    fun `first second and third occurrences use their ordinal names`() {
        condition(occurrence = 1).summaryParts().first() shouldBe res(R.string.condition_detected_amount_first)
        condition(occurrence = 2).summaryParts().first() shouldBe res(R.string.condition_detected_amount_second)
        condition(detector = ValueDetector.NUMBER, occurrence = 3).summaryParts().first() shouldBe res(R.string.condition_detected_number_third)
    }

    @Test
    fun `other occurrences show their number`() {
        condition(occurrence = 4).summaryParts().first() shouldBe res(R.string.condition_detected_amount_nth, 4)
    }

    @Test
    fun `negated comparison inserts not after the name`() {
        condition(negate = true).summaryParts() shouldBe
            listOf(res(R.string.condition_detected_amount), res(R.string.condition_detected_not), res(R.string.condition_symbol_gt), UiText.DynamicString("500"))
    }

    @Test
    fun `equals uses the equals symbol`() {
        condition(comparator = ValueComparator.EQUALS, value = "12.5").summaryParts()[1] shouldBe res(R.string.condition_symbol_eq)
    }

    @Test
    fun `a title only or content only source appends where it looks`() {
        condition(source = MatchingCondition.TITLE).summaryParts().last() shouldBe res(R.string.condition_detected_in_title)
        condition(source = MatchingCondition.TEXT_CONTENT).summaryParts().last() shouldBe res(R.string.condition_detected_in_content)
    }
}
