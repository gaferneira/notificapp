package dev.gaferneira.notificapp.core.ui.text

import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.extraction.ExtractionFailureReason
import dev.gaferneira.notificapp.core.ui.UiText
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ExtractionFailureTextTest {

    @Test
    fun `line not found uses a plural keyed on the line count`() {
        ExtractionFailureReason.LineNotFound(line = 10, lineCount = 1).toUiText() shouldBe
            UiText.PluralResource(R.plurals.extraction_failure_line_not_found, 1, arrayOf(10, 1))
    }

    @Test
    fun `part out of range shows a one-based part number`() {
        ExtractionFailureReason.PartOutOfRange(index = 4, partCount = 3).toUiText() shouldBe
            UiText.PluralResource(R.plurals.extraction_failure_part_out_of_range, 3, arrayOf(5, 3))
    }

    @Test
    fun `simple reasons map to string resources carrying their parameters`() {
        ExtractionFailureReason.NoAmount.toUiText() shouldBe UiText.StringResource(R.string.extraction_failure_no_amount)
        ExtractionFailureReason.KeywordNotFound("Total").toUiText() shouldBe
            UiText.StringResource(R.string.extraction_failure_keyword_not_found, arrayOf("Total"))
    }

    @Test
    fun `debug message keeps the English description for logs`() {
        ExtractionFailureReason.LineNotFound(line = 10, lineCount = 1).message shouldBe "Line 10 not found (text has 1 lines)"
    }
}
