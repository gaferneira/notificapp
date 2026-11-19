package dev.gaferneira.notificapp.core.ui.text

import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.testutil.createTestField
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FieldMethodTextTest {

    private fun res(id: Int, vararg args: Any) = UiText.StringResource(id, arrayOf(*args))

    @Test
    fun `smart amount with an occurrence adds the ordinal`() {
        val field = createTestField(method = ExtractionMethod.SmartAmountDetection(occurrence = 2))

        field.summaryParts() shouldBe listOf(res(R.string.field_summary_smart_amount), res(R.string.occurrence_second))
    }

    @Test
    fun `smart method with auto occurrence has no ordinal part`() {
        createTestField(method = ExtractionMethod.SmartDateDetection()).summaryParts() shouldBe
            listOf(res(R.string.field_summary_smart_date))
    }

    @Test
    fun `anchors summary carries both anchors`() {
        val field = createTestField(method = ExtractionMethod.TextBetweenAnchors("at ", "."))

        field.summaryParts() shouldBe listOf(res(R.string.field_summary_between, "at ", "."))
    }

    @Test
    fun `contains lists the non-blank terms`() {
        val field = createTestField(method = ExtractionMethod.ContainsText(listOf("declined", " ", "rejected")))

        field.summaryParts() shouldBe listOf(res(R.string.field_summary_contains, "declined, rejected"))
    }

    @Test
    fun `line and split show human numbering`() {
        createTestField(method = ExtractionMethod.LineExtraction(2)).summaryParts() shouldBe listOf(res(R.string.field_summary_line, 2))
        createTestField(method = ExtractionMethod.SplitByDelimiter(",", 0)).summaryParts() shouldBe
            listOf(res(R.string.field_summary_split, 1, ","))
    }

    @Test
    fun `a non-content source appends where it reads from`() {
        val title = createTestField(method = ExtractionMethod.RegexPattern("x"), source = ExtractionSource.TITLE)
        val both = createTestField(method = ExtractionMethod.SmartCodeDetection, source = ExtractionSource.TITLE_AND_CONTENT)

        title.summaryParts() shouldBe listOf(res(R.string.field_summary_regex), res(R.string.field_summary_from_title))
        both.summaryParts() shouldBe listOf(res(R.string.field_summary_smart_code), res(R.string.field_summary_from_title_and_content))
    }

    @Test
    fun `unusual occurrence falls back to a numbered label`() {
        val field = createTestField(method = ExtractionMethod.SmartTimeDetection(occurrence = 5))

        field.summaryParts() shouldBe listOf(res(R.string.field_summary_smart_time), res(R.string.field_summary_occurrence_nth, 5))
    }
}
