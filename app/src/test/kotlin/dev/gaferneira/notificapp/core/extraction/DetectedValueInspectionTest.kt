package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DetectedValueInspectionTest {

    private val engine = RuleEngine()

    private fun amount(
        comparator: ValueComparator = ValueComparator.GREATER_THAN,
        value: String = "500",
        unit: String? = null,
        source: MatchingCondition = MatchingCondition.TITLE_OR_CONTENT,
    ) = RuleCondition.DetectedValueCondition("dv", ValueDetector.AMOUNT, source, null, comparator, value, unit)

    @Test
    fun `reports the candidate spans of title and content and the value read`() {
        val notification = createTestNotification(title = "Paid 20 EUR", content = "You spent €612.40 at MediaMarkt, balance €1,234.56")

        val inspection = engine.inspectDetectedValue(notification, amount())

        inspection.titleSpans shouldBe listOf(5..10)
        inspection.contentSpans.size shouldBe 2
        inspection.contentSpans.first() shouldBe 10..16
    }

    @Test
    fun `reads the digits as written plus the resolved unit`() {
        val notification = createTestNotification(title = null, content = "You spent €612.40 at MediaMarkt")

        engine.inspectDetectedValue(notification, amount()).reading shouldBe DetectedReading(612.4, "612.40 EUR")
    }

    @Test
    fun `prefers the side that satisfies the comparison`() {
        val notification = createTestNotification(title = "Paid 20 EUR", content = "Total 612.40 EUR")

        engine.inspectDetectedValue(notification, amount(value = "500")).reading?.text shouldBe "612.40 EUR"
        engine.inspectDetectedValue(notification, amount(value = "900")).reading?.text shouldBe "20 EUR"
    }

    @Test
    fun `a source restricts both spans and reading`() {
        val notification = createTestNotification(title = "Paid 20 EUR", content = "Total 612.40 EUR")

        val inspection = engine.inspectDetectedValue(notification, amount(source = MatchingCondition.TITLE))

        inspection.contentSpans shouldBe emptyList()
        inspection.reading?.text shouldBe "20 EUR"
    }

    @Test
    fun `a unit filter that does not fit reads as nothing detected`() {
        val notification = createTestNotification(title = null, content = "You spent €612.40")

        engine.inspectDetectedValue(notification, amount(unit = "USD")).reading shouldBe null
    }

    @Test
    fun `nothing detected gives no reading and no spans`() {
        val notification = createTestNotification(title = "Hello", content = "No money here")

        val inspection = engine.inspectDetectedValue(notification, amount())

        inspection.reading shouldBe null
        inspection.titleSpans shouldBe emptyList()
        inspection.contentSpans shouldBe emptyList()
    }
}
