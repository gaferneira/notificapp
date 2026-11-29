package dev.gaferneira.notificapp.domain.model

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DetectedValueConditionTest {

    private val condition = RuleCondition.DetectedValueCondition(
        id = "c1",
        detector = ValueDetector.AMOUNT,
        comparator = ValueComparator.GREATER_THAN,
        value = "500",
        unit = "EUR",
    )

    @Test
    fun `Given a detected value condition When re-id'd Then only the id changes`() {
        // When
        val result = condition.withId("c2")

        // Then
        result shouldBe condition.copy(id = "c2")
    }

    @Test
    fun `Given a detected value condition Then it defaults to title or content`() {
        condition.source shouldBe MatchingCondition.TITLE_OR_CONTENT
    }

    @Test
    fun `Given a detected value condition Then it does not count as a condition on extracted values`() {
        condition.usesExtractedValues() shouldBe false
    }

    @Test
    fun `Given a detected value condition inside a group Then the group does not use extracted values`() {
        val group = RuleCondition.Group(
            id = "g",
            combinator = ConditionCombinator.ALL,
            children = kotlinx.collections.immutable.persistentListOf(condition),
        )

        group.usesExtractedValues() shouldBe false
    }

    @Test
    fun `Given the detected value comparators Then they are the numeric ones plus is present`() {
        ValueComparator.forDetectedValue.shouldContainExactly(
            ValueComparator.GREATER_THAN,
            ValueComparator.GREATER_OR_EQUAL,
            ValueComparator.LESS_THAN,
            ValueComparator.LESS_OR_EQUAL,
            ValueComparator.EQUALS,
            ValueComparator.IS_PRESENT,
        )
    }
}
