package dev.gaferneira.notificapp.features.ruleeditor.domain

import dev.gaferneira.notificapp.core.extraction.FieldExtractor
import dev.gaferneira.notificapp.core.extraction.FieldSuggester
import dev.gaferneira.notificapp.core.extraction.RuleMatcher
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.domain.model.ValueDetector
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class NotificationPrefillTest {

    private fun prefill(title: String?, content: String?): RuleCondition.ContentMatchCondition? = prefillConditionFrom(createTestNotification(title = title, content = content), newId = { "id" })
        ?.shouldBeInstanceOf<RuleCondition.ContentMatchCondition>()

    @Test
    fun `a title becomes a title contains condition`() {
        val condition = prefill(title = "  Your order shipped  ", content = "Body")

        condition?.condition shouldBe MatchingCondition.TITLE
        condition?.operator shouldBe MatchingOperator.CONTAINS
        condition?.values shouldBe listOf("Your order shipped")
        condition?.id shouldBe "id"
    }

    @Test
    fun `a blank title falls back to the first non-blank line of the text`() {
        val condition = prefill(title = "   ", content = "\n  \n  Arriving today \nSecond line")

        // A body line is looked up in title or content: broader than content alone, same hit on the sample.
        condition?.condition shouldBe MatchingCondition.TITLE_OR_CONTENT
        condition?.values shouldBe listOf("Arriving today")
    }

    @Test
    fun `a null title falls back to the text`() {
        prefill(title = null, content = "Hello")?.values shouldBe listOf("Hello")
    }

    @Test
    fun `blank title and text produce no condition`() {
        prefill(title = " ", content = " \n ") shouldBe null
        prefill(title = null, content = null) shouldBe null
    }

    @Test
    fun `long values are capped at 60 characters and trimmed`() {
        val long = "a".repeat(59) + " " + "b".repeat(20)

        val value = prefill(title = long, content = null)?.values?.single()

        value shouldBe ("a".repeat(59))
        (value?.length ?: 0) shouldBe 59
    }

    @Test
    fun `exactly 60 characters are kept whole`() {
        prefill(title = "x".repeat(60), content = null)?.values shouldBe listOf("x".repeat(60))
    }

    @Test
    fun `a multiline text only uses its first line`() {
        prefill(title = null, content = "first\nsecond\nthird")?.values shouldBe listOf("first")
    }

    private val now = java.time.LocalDateTime.of(2026, 1, 1, 12, 0)

    private fun smart(sample: Notification, history: List<Notification> = emptyList()) = notificationPrefillFrom(
        sample = sample,
        recent = history,
        fieldName = { it.name },
        now = now,
        newId = { "id" },
    )

    private fun titled(vararg titles: String) = titles.mapIndexed { i, t -> createTestNotification(id = "h$i", title = t, content = "x") }

    @Test
    fun `recent titles sharing a prefix give a starts-with condition on the stable part`() {
        val sample = createTestNotification(id = "s", title = "Payment received: 12", content = "body")

        val prefill = smart(sample, titled("Payment received: 40", "payment received: 7", "Other"))

        val condition = prefill.conditions.single().shouldBeInstanceOf<RuleCondition.ContentMatchCondition>()
        condition.operator shouldBe MatchingOperator.STARTS_WITH
        condition.condition shouldBe MatchingCondition.TITLE
        condition.values shouldBe listOf("Payment received")
    }

    @Test
    fun `a prefix with a single supporting title is not stable enough`() {
        val sample = createTestNotification(id = "s", title = "Payment received: 12", content = "body")

        val condition = smart(sample, titled("Payment received: 40")).conditions.single().shouldBeInstanceOf<RuleCondition.ContentMatchCondition>()

        condition.operator shouldBe MatchingOperator.CONTAINS
        condition.values shouldBe listOf("Payment received: 12")
    }

    @Test
    fun `no history falls back to the title contains condition`() {
        val condition = smart(createTestNotification(title = "Order shipped", content = "body")).conditions.single().shouldBeInstanceOf<RuleCondition.ContentMatchCondition>()

        condition.operator shouldBe MatchingOperator.CONTAINS
        condition.values shouldBe listOf("Order shipped")
    }

    @Test
    fun `the sample itself in the history does not count as support`() {
        val sample = createTestNotification(id = "s", title = "Payment received: 12", content = "body")

        val condition = smart(sample, listOf(sample, sample)).conditions.single().shouldBeInstanceOf<RuleCondition.ContentMatchCondition>()

        condition.operator shouldBe MatchingOperator.CONTAINS
    }

    @Test
    fun `an amount adds a detected-value condition and an amount field that extracts it`() {
        val sample = createTestNotification(title = "Card purchase", content = "You spent \$45.20 at Cafe Luna")

        val prefill = smart(sample)

        prefill.conditions.size shouldBe 2
        prefill.conditions[1].shouldBeInstanceOf<RuleCondition.DetectedValueCondition>().detector shouldBe ValueDetector.AMOUNT
        val field = prefill.fields.single()
        field.name shouldBe FieldSuggester.Kind.AMOUNT.name
        field.method shouldBe ExtractionMethod.SmartAmountDetection()
        (FieldExtractor.extract(sample.content!!, field) as dev.gaferneira.notificapp.core.extraction.ExtractionResult.Success).value shouldBe "\$45.20"
    }

    @Test
    fun `a verification code becomes a code field without extra conditions`() {
        val sample = createTestNotification(title = "Acme", content = "Your verification code is 482913. Do not share it.")

        val prefill = smart(sample)

        prefill.fields.map { it.method } shouldBe listOf(ExtractionMethod.SmartCodeDetection)
        prefill.conditions.none { it is RuleCondition.DetectedValueCondition } shouldBe true
    }

    @Test
    fun `nothing detected prefills no fields`() {
        smart(createTestNotification(title = "Hello", content = "How are you doing today")).fields shouldBe emptyList()
    }

    @Test
    fun `every prefilled condition set matches the sample it came from`() {
        val samples = listOf(
            createTestNotification(id = "s", title = "Payment received: 12", content = "You got \$12.50"),
            createTestNotification(id = "s", title = "(3) New messages", content = "Hi there"),
            createTestNotification(id = "s", title = null, content = "Only body 5 EUR"),
        )
        samples.forEach { sample ->
            val history = titled("Payment received: 40", "Payment received: 7", "(5) New messages", "(9) New messages")

            RuleMatcher.matches(sample, smart(sample, history).conditions, now) shouldBe true
        }
    }
}
