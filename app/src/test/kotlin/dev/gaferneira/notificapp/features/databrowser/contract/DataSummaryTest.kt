package dev.gaferneira.notificapp.features.databrowser.contract

import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.testutil.createTestField
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DataSummaryTest {

    private val amount = DataTotal("Amount", RuleField.FieldType.CURRENCY, "SEK", sum = 100.0, count = 4, min = 10.0, max = 50.0, latest = 30.0)
    private val distance = DataTotal("Distance", RuleField.FieldType.NUMBER, "km", sum = 42.0, count = 3, min = 10.0, max = 21.0, latest = 11.0)
    private val ica = DataTopValue("Merchant", "ICA", 9)
    private val coop = DataTopValue("Merchant", "Coop", 5)
    private val noMethod = RuleField.ExtractionMethod.SmartAmountDetection()

    @Test
    fun `given a total, when reading each metric, then it returns the matching aggregate`() {
        amount.metricValue(DataSummaryMetric.SUM) shouldBe 100.0
        amount.metricValue(DataSummaryMetric.COUNT) shouldBe 4.0
        amount.metricValue(DataSummaryMetric.AVERAGE) shouldBe 25.0
        amount.metricValue(DataSummaryMetric.MIN) shouldBe 10.0
        amount.metricValue(DataSummaryMetric.MAX) shouldBe 50.0
        amount.metricValue(DataSummaryMetric.LATEST) shouldBe 30.0
    }

    @Test
    fun `given rule fields, when never customized, then every number, currency and text field is selected`() {
        val fields = listOf(
            createTestField(name = "Merchant", fieldType = RuleField.FieldType.STRING, method = noMethod),
            createTestField(name = "Amount", fieldType = RuleField.FieldType.CURRENCY, method = noMethod),
            createTestField(name = "Date", fieldType = RuleField.FieldType.DATE, method = noMethod),
        )

        summaryFieldOptions(fields, selected = null) shouldBe listOf(
            SummaryFieldOption("Merchant", RuleField.FieldType.STRING, selected = true),
            SummaryFieldOption("Amount", RuleField.FieldType.CURRENCY, selected = true),
        )
    }

    @Test
    fun `given a saved selection, when building options, then only the saved names are selected`() {
        val fields = listOf(
            createTestField(name = "Merchant", fieldType = RuleField.FieldType.STRING, method = noMethod),
            createTestField(name = "Amount", fieldType = RuleField.FieldType.CURRENCY, method = noMethod),
        )

        summaryFieldOptions(fields, selected = setOf("Amount")).map { it.selected } shouldBe listOf(false, true)
    }

    @Test
    fun `given no field options, when scoping, then numeric groups stay and text fields are dropped`() {
        val scope = summaryScope(listOf(amount, distance), listOf(ica), options = null)

        scope.totals shouldBe listOf(amount, distance)
        scope.topValues shouldBe emptyList()
    }

    @Test
    fun `given field options, when scoping, then only selected fields of that rule remain`() {
        val options = listOf(
            SummaryFieldOption("Merchant", RuleField.FieldType.STRING, selected = true),
            SummaryFieldOption("Amount", RuleField.FieldType.CURRENCY, selected = false),
            SummaryFieldOption("Distance", RuleField.FieldType.NUMBER, selected = true),
        )

        val scope = summaryScope(listOf(amount, distance), listOf(ica), options)

        scope.totals shouldBe listOf(distance)
        scope.topValues shouldBe listOf(ica)
    }

    @Test
    fun `given a field the rule no longer has, when scoping, then it is not summarized`() {
        val options = listOf(SummaryFieldOption("Distance", RuleField.FieldType.NUMBER, selected = true))

        summaryScope(listOf(amount, distance), emptyList(), options).totals shouldBe listOf(distance)
    }

    @Test
    fun `given totals and the default metrics, when building the hero, then it leads with the first group's sum`() {
        val hero = summaryHero(listOf(amount, distance), emptyList(), setOf(DataSummaryMetric.SUM, DataSummaryMetric.COUNT))

        hero shouldBe SummaryHero.Numeric(amount, DataSummaryMetric.SUM, moreCount = 1)
    }

    @Test
    fun `given the sum is off, when building the hero, then the next metric by priority leads`() {
        summaryHero(listOf(amount), emptyList(), setOf(DataSummaryMetric.COUNT, DataSummaryMetric.LATEST))
            ?.let { (it as SummaryHero.Numeric).metric } shouldBe DataSummaryMetric.LATEST
    }

    @Test
    fun `given top values enabled, when building the hero, then their fields count towards the more hint`() {
        val hero = summaryHero(listOf(amount), listOf(ica, coop), setOf(DataSummaryMetric.SUM, DataSummaryMetric.TOP_VALUES))

        (hero as SummaryHero.Numeric).moreCount shouldBe 1
    }

    @Test
    fun `given only Top values enabled, when building the hero, then the most frequent text value leads`() {
        val hero = summaryHero(listOf(amount), listOf(ica, coop), setOf(DataSummaryMetric.TOP_VALUES))

        hero shouldBe SummaryHero.Text(ica, moreCount = 0)
    }

    @Test
    fun `given nothing to show, when building the hero, then there is none`() {
        summaryHero(emptyList(), emptyList(), setOf(DataSummaryMetric.SUM)) shouldBe null
        summaryHero(listOf(amount), emptyList(), setOf(DataSummaryMetric.TOP_VALUES)) shouldBe null
    }
}
