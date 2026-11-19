package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.testutil.createTestField
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class FieldExtractorTest {

    @Nested
    inner class TextBetweenAnchorsTests {

        @Test
        fun `extracts text between anchors with no surrounding whitespace`() {
            // Given: text with a value tightly bound by both anchors
            val text = "Total: 100 USD end"
            val field = createTestField(
                method = ExtractionMethod.TextBetweenAnchors(startAnchor = "Total: ", endAnchor = " end"),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the value between anchors is returned with correct positions
            result shouldBe ExtractionResult.Success(value = "100 USD", startIndex = 7, endIndex = 14)
        }

        @Test
        fun `trims leading whitespace and recalculates the start position`() {
            // Given: text where only leading whitespace separates the start anchor from the value
            val text = "X:   ValueZ"
            val field = createTestField(
                method = ExtractionMethod.TextBetweenAnchors(startAnchor = "X:", endAnchor = "Z"),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the value is trimmed and the position points at the trimmed value
            result shouldBe ExtractionResult.Success(value = "Value", startIndex = 5, endIndex = 10)
        }

        @Test
        fun `fails when the start anchor is not found`() {
            // Given: text that does not contain the start anchor
            val text = "no anchors here"
            val field = createTestField(
                method = ExtractionMethod.TextBetweenAnchors(startAnchor = "START", endAnchor = "END"),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.StartAnchorNotFound("START"))
        }

        @Test
        fun `fails when the end anchor is not found after the start anchor`() {
            // Given: text that contains the start anchor but not the end anchor after it
            val text = "START but no closing tag"
            val field = createTestField(
                method = ExtractionMethod.TextBetweenAnchors(startAnchor = "START", endAnchor = "END"),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.EndAnchorNotFound("END"))
        }

        @Test
        fun `reports the position of the trimmed value when whitespace surrounds it`() {
            // Given: text with both leading and trailing whitespace between the anchors
            val text = "A:  100  B"
            val field = createTestField(
                method = ExtractionMethod.TextBetweenAnchors(startAnchor = "A:", endAnchor = "B"),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the position points exactly at the trimmed value
            result shouldBe ExtractionResult.Success(value = "100", startIndex = 4, endIndex = 7)
        }

        @Test
        fun `fails when the start anchor is empty`() {
            // Given: an empty start anchor
            val text = "A: 100 B"
            val field = createTestField(method = ExtractionMethod.TextBetweenAnchors(startAnchor = "", endAnchor = "B"))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.StartAnchorEmpty)
        }

        @Test
        fun `fails when the end anchor is empty`() {
            // Given: an empty end anchor
            val text = "A: 100 B"
            val field = createTestField(method = ExtractionMethod.TextBetweenAnchors(startAnchor = "A:", endAnchor = ""))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.EndAnchorEmpty)
        }
    }

    @Nested
    inner class RegexPatternTests {

        @Test
        fun `extracts the requested capture group on match`() {
            // Given: a pattern with a capture group narrower than the full match
            val text = "xxabc123defyy"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "abc(\\d+)def", captureGroup = 1))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: only the captured group value is returned
            result shouldBe ExtractionResult.Success(value = "123", startIndex = 5, endIndex = 8)
        }

        @Test
        fun `fails when the capture group is negative`() {
            // Given: a negative capture group index
            val text = "xxabc123defyy"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "abc(\\d+)def", captureGroup = -1))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails instead of clamping to the full match
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.CaptureGroupMissing(-1))
        }

        @Test
        fun `fails when the capture group exceeds the group count`() {
            // Given: a capture group index beyond the number of groups in the pattern
            val text = "xxabc123defyy"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "abc(\\d+)def", captureGroup = 99))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails instead of clamping to the last group
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.CaptureGroupMissing(99))
        }

        @Test
        fun `returns the whole match when the pattern has no groups`() {
            // Given: a groupless pattern with the editor's default capture group
            val text = "Order 4521 shipped"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "\\d+"))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the full match is returned
            result shouldBe ExtractionResult.Success(value = "4521", startIndex = 6, endIndex = 10)
        }

        @Test
        fun `fails when the resolved group did not participate in the match`() {
            // Given: an alternation pattern where the requested group is non-participating for this match
            val text = "b"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "(a)|(b)", captureGroup = 1))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails because group 1 has no value for this match
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.CaptureGroupEmpty(1))
        }

        @Test
        fun `fails when the pattern does not match`() {
            // Given: a pattern that has no match in the text
            val text = "no digits here"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "\\d+", captureGroup = 0))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.PatternNoMatch)
        }

        @Test
        fun `fails with an invalid regex reason when the pattern itself is invalid`() {
            // Given: a syntactically invalid regex pattern
            val text = "anything"
            val field = createTestField(method = ExtractionMethod.RegexPattern(pattern = "[unclosed", captureGroup = 0))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the failure names the invalid regex instead of crashing
            (result as ExtractionResult.Failure).reason.shouldBeInstanceOf<ExtractionFailureReason.InvalidRegex>()
        }
    }

    @Nested
    inner class TextAfterKeywordTests {

        @Test
        fun `extracts text after the keyword with no max length`() {
            // Given: a keyword followed directly by the target value
            val text = "Total: 100 kr"
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "Total: ", maxLength = null))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: everything after the keyword is returned
            result shouldBe ExtractionResult.Success(value = "100 kr", startIndex = 7, endIndex = 13)
        }

        @Test
        fun `truncates the result to maxLength before trimming`() {
            // Given: a maxLength shorter than the remaining text after the keyword
            val text = "Total: 100 kr extra"
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "Total: ", maxLength = 3))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: only the first maxLength characters after the keyword are kept
            result shouldBe ExtractionResult.Success(value = "100", startIndex = 7, endIndex = 10)
        }

        @Test
        fun `trims leading whitespace and recalculates the start position`() {
            // Given: whitespace between the keyword and the value
            val text = "Key:   Value"
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "Key:", maxLength = null))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the value is trimmed and the position points at the trimmed value
            result shouldBe ExtractionResult.Success(value = "Value", startIndex = 7, endIndex = 12)
        }

        @Test
        fun `fails when the keyword is not found`() {
            // Given: text that does not contain the keyword
            val text = "nothing relevant here"
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = null))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.KeywordNotFound("Total:"))
        }

        @Test
        fun `fails when the keyword is empty`() {
            // Given: an empty keyword
            val text = "Total: 100"
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "", maxLength = null))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.KeywordEmpty)
        }

        @Test
        fun `fails when maxLength is zero`() {
            // Given: a non-positive maxLength
            val text = "Total: 100"
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = 0))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.MaxLengthInvalid)
        }

        @Test
        fun `fails when the text after the keyword is blank`() {
            // Given: a keyword followed only by whitespace
            val text = "Total:   "
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = null))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the empty value is rejected
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.EmptyValue)
        }
    }

    @Nested
    inner class TextBeforeKeywordTests {

        @Test
        fun `extracts and trims text before the keyword`() {
            // Given: text with whitespace padding around the value before the keyword
            val text = "  100  END"
            val field = createTestField(method = ExtractionMethod.TextBeforeKeyword(keyword = "END"))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the trimmed value and its correct position are returned
            result shouldBe ExtractionResult.Success(value = "100", startIndex = 2, endIndex = 5)
        }

        @Test
        fun `fails when the keyword is not found`() {
            // Given: text that does not contain the keyword
            val text = "nothing relevant here"
            val field = createTestField(method = ExtractionMethod.TextBeforeKeyword(keyword = "END"))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.KeywordNotFound("END"))
        }

        @Test
        fun `fails when the keyword is empty`() {
            // Given: an empty keyword
            val text = "100 END"
            val field = createTestField(method = ExtractionMethod.TextBeforeKeyword(keyword = ""))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.KeywordEmpty)
        }
    }

    @Nested
    inner class LineExtractionTests {

        @Test
        fun `extracts the requested line number`() {
            // Given: multi-line text and a 1-indexed line number
            val text = "Line1\nLine2\nLine3"
            val field = createTestField(method = ExtractionMethod.LineExtraction(lineNumber = 2))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the requested line is returned with correct positions
            result shouldBe ExtractionResult.Success(value = "Line2", startIndex = 6, endIndex = 11)
        }

        @Test
        fun `fails when the line number is below one`() {
            // Given: a line number below 1
            val text = "Line1\nLine2\nLine3"
            val field = createTestField(method = ExtractionMethod.LineExtraction(lineNumber = 0))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails instead of clamping
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.LineNumberInvalid)
        }

        @Test
        fun `trims whitespace within the target line and recalculates its start position`() {
            // Given: a target line padded with leading and trailing whitespace
            val text = "A\n  B  \nC"
            val field = createTestField(method = ExtractionMethod.LineExtraction(lineNumber = 2))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the line is trimmed and the position points at the trimmed value
            result shouldBe ExtractionResult.Success(value = "B", startIndex = 4, endIndex = 5)
        }

        @Test
        fun `fails when the line number exceeds the number of lines`() {
            // Given: a line number beyond the text's line count
            val text = "Line1\nLine2"
            val field = createTestField(method = ExtractionMethod.LineExtraction(lineNumber = 5))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.LineNotFound(5, 2))
        }

        @Test
        fun `computes the start offset for CRLF line endings`() {
            // Given: text using Windows line endings
            val text = "Line1\r\nLine2\r\nLine3"
            val field = createTestField(method = ExtractionMethod.LineExtraction(lineNumber = 3))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the position matches the original text
            result shouldBe ExtractionResult.Success(value = "Line3", startIndex = 14, endIndex = 19)
        }

        @Test
        fun `computes the start offset for lone CR line endings`() {
            // Given: text using old Mac line endings
            val text = "Line1\rLine2\rLine3"
            val field = createTestField(method = ExtractionMethod.LineExtraction(lineNumber = 2))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the position matches the original text
            result shouldBe ExtractionResult.Success(value = "Line2", startIndex = 6, endIndex = 11)
        }
    }

    @Nested
    inner class SplitByDelimiterTests {

        @Test
        fun `extracts the requested part by index`() {
            // Given: delimited text and a valid part index
            val text = "a,b,c"
            val field = createTestField(method = ExtractionMethod.SplitByDelimiter(delimiter = ",", takeIndex = 1))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the requested part is returned with correct positions
            result shouldBe ExtractionResult.Success(value = "b", startIndex = 2, endIndex = 3)
        }

        @Test
        fun `fails when the take index is beyond the number of parts`() {
            // Given: a take index beyond the number of parts
            val text = "a,b,c"
            val field = createTestField(method = ExtractionMethod.SplitByDelimiter(delimiter = ",", takeIndex = 10))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails instead of clamping
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.PartOutOfRange(10, 3))
        }

        @Test
        fun `fails when the take index is negative`() {
            // Given: a negative take index
            val text = "a,b,c"
            val field = createTestField(method = ExtractionMethod.SplitByDelimiter(delimiter = ",", takeIndex = -5))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails instead of clamping
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.PartOutOfRange(-5, 3))
        }

        @Test
        fun `trims whitespace within the target part and recalculates its start position`() {
            // Given: parts padded with whitespace
            val text = "a, b , c"
            val field = createTestField(method = ExtractionMethod.SplitByDelimiter(delimiter = ",", takeIndex = 1))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the part is trimmed and the position points at the trimmed value
            result shouldBe ExtractionResult.Success(value = "b", startIndex = 3, endIndex = 4)
        }

        @Test
        fun `fails when the delimiter is empty`() {
            // Given: an empty delimiter
            val text = "a,b,c"
            val field = createTestField(method = ExtractionMethod.SplitByDelimiter(delimiter = "", takeIndex = 0))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.DelimiterEmpty)
        }

        @Test
        fun `reports the correct position when earlier parts are empty`() {
            // Given: a leading empty part before the requested one
            val text = ",b,c"
            val field = createTestField(method = ExtractionMethod.SplitByDelimiter(delimiter = ",", takeIndex = 1))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the position points at the requested part
            result shouldBe ExtractionResult.Success(value = "b", startIndex = 1, endIndex = 2)
        }
    }

    @Nested
    inner class SmartAmountDetectionTests {

        @Test
        fun `detects a kr-prefixed amount with a decimal comma`() {
            // Given: a Nordic-style currency amount
            val text = "kr 153,50"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the amount is detected
            result shouldBe ExtractionResult.Success(value = "kr 153,50", startIndex = 0, endIndex = 9, unit = "kr")
        }

        @Test
        fun `detects a dollar-prefixed amount with a decimal point`() {
            // Given: a USD-style currency amount
            val text = "$42.99"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the amount is detected
            result shouldBe ExtractionResult.Success(value = "$42.99", startIndex = 0, endIndex = 6, unit = "\$")
        }

        @Test
        fun `detects a bare numeric amount with no currency marker`() {
            // Given: a plain number with no currency symbol or code
            val text = "123"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the number is still detected, since the currency marker is optional
            result shouldBe ExtractionResult.Success(value = "123", startIndex = 0, endIndex = 3)
        }

        @Test
        fun `fails when the text has no digits or amount-like characters`() {
            // Given: text with no digits, commas, or periods at all
            val text = "no numbers or symbols here"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoAmount)
        }

        @Test
        fun `excludes the sentence-ending period after an amount`() {
            // Given: a sentence with an amount followed by a period
            val text = "Hi. You paid \$5.00."
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the trailing period is not part of the amount
            result shouldBe ExtractionResult.Success(value = "\$5.00", startIndex = 13, endIndex = 18, unit = "\$")
        }

        @Test
        fun `prefers the currency amount over a masked card number`() {
            // Given: a masked card number before an amount with a suffix code
            val text = "Card ****1234 charged 45,90 EUR"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the currency-marked amount is chosen
            result shouldBe ExtractionResult.Success(value = "45,90 EUR", startIndex = 22, endIndex = 31, unit = "EUR")
        }

        @Test
        fun `fails when the text only has a trailing period`() {
            // Given: text containing only a period
            val text = "Text with no amount."
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: no amount is detected
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoAmount)
        }

        @Test
        fun `never returns a lone dot or comma`() {
            // Given: a lone dot
            val text = "."
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: no amount is detected
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoAmount)
        }

        @Test
        fun `detects an amount with thousands separators`() {
            // Given: an amount with a thousands comma and decimal point
            val text = "Total \$1,234.56 today"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the whole amount is returned
            result shouldBe ExtractionResult.Success(value = "\$1,234.56", startIndex = 6, endIndex = 15, unit = "\$")
        }

        @Test
        fun `detects a negative amount`() {
            // Given: a negative amount
            val text = "Refund -\$5.00 issued"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the minus sign is part of the amount
            result shouldBe ExtractionResult.Success(value = "-\$5.00", startIndex = 7, endIndex = 13, unit = "\$")
        }

        @Test
        fun `detects a suffix ISO code`() {
            // Given: an amount followed by an ISO code
            val text = "Paid 100 USD"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the code is included
            result shouldBe ExtractionResult.Success(value = "100 USD", startIndex = 5, endIndex = 12, unit = "USD")
        }

        @Test
        fun `detects a prefix ISO code`() {
            // Given: an amount preceded by an ISO code
            val text = "Paid CHF 100"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the code is included
            result shouldBe ExtractionResult.Success(value = "CHF 100", startIndex = 5, endIndex = 12, unit = "CHF")
        }

        @Test
        fun `detects the R$ marker`() {
            // Given: an amount in Brazilian reais
            val text = "Pago R\$ 50,00"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the marker is included
            result shouldBe ExtractionResult.Success(value = "R\$ 50,00", startIndex = 5, endIndex = 13, unit = "R\$")
        }

        @Test
        fun `does not treat kr inside a word as a currency marker`() {
            // Given: a number next to words containing kr
            val text = "Krona 5 kronor"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: only the bare number is returned
            result shouldBe ExtractionResult.Success(value = "5", startIndex = 6, endIndex = 7)
        }

        @Test
        fun `skips times and dates when falling back to a bare number`() {
            // Given: a time and a date before a bare number
            val text = "At 12:30 on 12/25/2024 you got 50"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the bare number outside them is returned
            result shouldBe ExtractionResult.Success(value = "50", startIndex = 31, endIndex = 33)
        }

        @Test
        fun `skips ISO dates when falling back to a bare number`() {
            // Given: an ISO date before a bare number
            val text = "Due 2024-01-15 ref 77"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the bare number outside the date is returned
            result shouldBe ExtractionResult.Success(value = "77", startIndex = 19, endIndex = 21)
        }

        @Test
        fun `prefers the first currency amount over an earlier bare number`() {
            // Given: a bare number before a currency amount
            val text = "Order 12 total \$30.00"
            val field = createTestField(method = ExtractionMethod.SmartAmountDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the currency amount is chosen
            result shouldBe ExtractionResult.Success(value = "\$30.00", startIndex = 15, endIndex = 21, unit = "\$")
        }
    }

    @Nested
    inner class SmartDateDetectionTests {

        @Test
        fun `detects a slash-separated date`() {
            // Given: a slash-separated date
            val text = "Due on 12/25/2024 please"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the date is detected
            result shouldBe ExtractionResult.Success(value = "12/25/2024", startIndex = 7, endIndex = 17)
        }

        @Test
        fun `detects a day-month-name-year date`() {
            // Given: a day-first, named-month date
            val text = "Delivered on 12 Jan 2024 morning"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the date is detected
            result shouldBe ExtractionResult.Success(value = "12 Jan 2024", startIndex = 13, endIndex = 24)
        }

        @Test
        fun `detects a month-name-first date`() {
            // Given: a named-month-first date
            val text = "Posted Jan 12, 2024 today"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the date is detected
            result shouldBe ExtractionResult.Success(value = "Jan 12, 2024", startIndex = 7, endIndex = 19)
        }

        @Test
        fun `fails when no date pattern matches`() {
            // Given: text with no recognizable date
            val text = "no date here"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
        }

        @Test
        fun `detects an ISO date without truncating it`() {
            // Given: an ISO date
            val text = "Due 2024-01-15"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the full ISO date is returned
            result shouldBe ExtractionResult.Success(value = "2024-01-15", startIndex = 4, endIndex = 14)
        }

        @Test
        fun `picks the earliest date in the text`() {
            // Given: two dates in different formats
            val text = "Jan 12, 2024 then 12/25/2024"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the earliest one is returned
            result shouldBe ExtractionResult.Success(value = "Jan 12, 2024", startIndex = 0, endIndex = 12)
        }

        @Test
        fun `rejects out-of-range numeric dates`() {
            // Given: a numeric date with impossible month and day
            val text = "Ref 99/99/99"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: no date is detected
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
        }

        @Test
        fun `accepts a day-first date when the month-first reading is invalid`() {
            // Given: a date whose first number exceeds 12
            val text = "On 25/12/2024"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: it is accepted as day-first
            result shouldBe ExtractionResult.Success(value = "25/12/2024", startIndex = 3, endIndex = 13)
        }

        @Test
        fun `detects a dotted European date`() {
            // Given: a DD.MM.YYYY date
            val text = "Fällig 25.12.2024"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the date is detected
            result shouldBe ExtractionResult.Success(value = "25.12.2024", startIndex = 7, endIndex = 17)
        }

        @Test
        fun `detects a dotted European date with a two-digit year`() {
            // Given: a DD.MM.YY date
            val text = "Due 05.03.24"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the date is detected
            result shouldBe ExtractionResult.Success(value = "05.03.24", startIndex = 4, endIndex = 12)
        }

        @Test
        fun `detects a month-first date with an ordinal suffix`() {
            // Given: a month-name date with an ordinal day
            val text = "Posted Jan 12th, 2024"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the suffix is included
            result shouldBe ExtractionResult.Success(value = "Jan 12th, 2024", startIndex = 7, endIndex = 21)
        }

        @Test
        fun `detects a day-first date with an ordinal suffix`() {
            // Given: a day-first date with an ordinal day
            val text = "Sent 12th January 2024"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the suffix is included
            result shouldBe ExtractionResult.Success(value = "12th January 2024", startIndex = 5, endIndex = 22)
        }

        @Test
        fun `rejects a month-name date with an impossible day`() {
            // Given: a month-name date with day 45
            val text = "Jan 45, 2024"
            val field = createTestField(method = ExtractionMethod.SmartDateDetection())

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: no date is detected
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
        }

        private fun date(text: String) = FieldExtractor.extract(text, createTestField(method = ExtractionMethod.SmartDateDetection()))

        @Test
        fun `detects relative day words in English and Spanish as written`() {
            listOf(
                "Arrives today" to "today",
                "See you tonight" to "tonight",
                "Your package arrives Tomorrow by 9 PM" to "Tomorrow",
                "Delivered yesterday at 14:02" to "yesterday",
                "Tu pedido llega hoy" to "hoy",
                "Tu pedido llega mañana" to "mañana",
                "Tu pedido llega manana" to "manana",
                "Llegó ayer" to "ayer",
                "Llega pasado mañana" to "pasado mañana",
                "Meeting on Friday" to "Friday",
                "Nos vemos el miércoles" to "miércoles",
                "Nos vemos el sabado" to "sabado",
            ).forEach { (text, expected) ->
                date(text).shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe expected
            }
        }

        @Test
        fun `a possessive weekday or day word is not a date`() {
            date("Friday's menu is ready") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
            date("Friday\u2019s menu is ready") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
            date("Today's offers") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
            date("Meeting on Friday").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "Friday"
        }

        @Test
        fun `reports the position of a relative word`() {
            date("Arrives tomorrow") shouldBe ExtractionResult.Success(value = "tomorrow", startIndex = 8, endIndex = 16)
        }

        @Test
        fun `an absolute date anywhere wins over a relative word`() {
            date("Arriving Tuesday, Nov 18").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "Nov 18"
            date("Tomorrow or on 2025-03-14").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "2025-03-14"
        }

        @Test
        fun `Spanish manana meaning morning is not a date`() {
            date("a las 9 de la mañana") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
            date("Esta mañana llovió") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
            date("Cita por la mañana") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
        }

        @Test
        fun `relative words need word boundaries`() {
            date("Todayville and tomorrowland") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
            date("Mondays are busy and holiday") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoDate)
        }
    }

    @Nested
    inner class SmartNumberDetectionTests {

        private val field = createTestField(fieldType = RuleField.FieldType.NUMBER, method = ExtractionMethod.SmartNumberDetection())

        private fun extract(text: String) = FieldExtractor.extract(text, field)

        private fun success(text: String): ExtractionResult.Success = extract(text).shouldBeInstanceOf<ExtractionResult.Success>()

        @Test
        fun `returns the number with its unit and the canonical unit`() {
            success("You've used 4.5 GB of 10 GB") shouldBe
                ExtractionResult.Success(value = "4.5 GB", startIndex = 12, endIndex = 18, unit = "GB")
        }

        @Test
        fun `detects each supported unit family`() {
            listOf(
                "Battery at 15%" to "15%",
                "Ride of 3.2 km today" to "3.2 km",
                "Outside: -4 \u00B0C, feels like -9 \u00B0C" to "-4 \u00B0C",
                "You walked 1,250 steps" to "1,250 steps",
                "Weight 72.5 kg" to "72.5 kg",
                "Used 12 kWh this month" to "12 kWh",
                "Heart rate 72 bpm" to "72 bpm",
                "Speed 48 Mbps" to "48 Mbps",
                "Took 25 min" to "25 min",
                "Poured 250 ml" to "250 ml",
                "Burned 540 kcal" to "540 kcal",
            ).forEach { (text, expected) -> success(text).value shouldBe expected }
        }

        @Test
        fun `normalizes the unit casing and synonyms`() {
            success("5 gb left").unit shouldBe "GB"
            success("Distance 8 KM").unit shouldBe "km"
            success("It is 21 \u00BAC").unit shouldBe "\u00B0C"
            success("Slept 7 hrs").unit shouldBe "h"
            success("Slept 7 hr").unit shouldBe "h"
            success("Done in 3 mins").unit shouldBe "min"
            success("Done in 3 sec").unit shouldBe "s"
            success("Weighs 10 lbs").unit shouldBe "lb"
            success("Tank 40 l").unit shouldBe "L"
        }

        @Test
        fun `accepts a unit glued to the number`() {
            success("Only 5GB left").value shouldBe "5GB"
            success("Battery 15%").unit shouldBe "%"
        }

        @Test
        fun `a single-letter unit does not match inside or at the start of a longer word`() {
            val result = success("3 new messages")

            result.value shouldBe "3"
            result.unit shouldBe null
            success("5 meters away and 2 gifts").value shouldBe "5"
            success("2 sets of 8 hours").value shouldBe "2"
        }

        @Test
        fun `prefers the first unit-bearing number over an earlier bare number`() {
            success("Order 7731 used 4.5 GB").value shouldBe "4.5 GB"
        }

        @Test
        fun `falls back to the first bare number`() {
            val result = success("Ticket 42 opened, 17 left")

            result.value shouldBe "42"
            result.unit shouldBe null
        }

        @Test
        fun `bare fallback skips dates times masked numbers and currency amounts`() {
            extract("On 12/03/2025 at 10:30") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
            extract("Card ****1234 on 2025-01-15") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
            extract("Paid $45.00 and 20 EUR and 99 kr") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
            success("Paid $45.00 for 3 items").value shouldBe "3"
        }

        @Test
        fun `never picks a currency amount even when a unit letter follows`() {
            extract("Paid $5 m") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
        }

        @Test
        fun `a time fragment is not a unit-bearing number`() {
            extract("At 10:30 h") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
        }

        @Test
        fun `a standalone B is not a byte unit`() {
            success("Gate 5 B").value shouldBe "5"
            success("Gate 5 B").unit shouldBe null
        }

        @Test
        fun `a number after a mask is not a bare number`() {
            extract("Card **** 1234 charged") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
            extract("Card \u2022\u2022\u2022\u2022 1234 charged") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
            extract("Card xxxx 1234 charged") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
        }

        @Test
        fun `fails when the text has no number`() {
            extract("Hello there") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
        }
    }

    @Nested
    inner class OccurrenceTests {

        private fun amount(text: String, occurrence: Int?) = FieldExtractor.extract(text, createTestField(method = ExtractionMethod.SmartAmountDetection(occurrence)))

        private fun date(text: String, occurrence: Int?) = FieldExtractor.extract(text, createTestField(method = ExtractionMethod.SmartDateDetection(occurrence)))

        private fun number(text: String, occurrence: Int?) = FieldExtractor.extract(text, createTestField(method = ExtractionMethod.SmartNumberDetection(occurrence)))

        private fun ExtractionResult.value() = shouldBeInstanceOf<ExtractionResult.Success>().value

        @Test
        fun `relative words are date candidates in text order`() {
            date("Arriving Tuesday, Nov 18", 1).value() shouldBe "Tuesday"
            date("Arriving Tuesday, Nov 18", 2).value() shouldBe "Nov 18"
            date("Arriving Tuesday, Nov 18", -1).value() shouldBe "Nov 18"
        }

        @Test
        fun `a null occurrence keeps the automatic heuristic`() {
            amount("Balance $2,000.00 after debit of $45.00", null).value() shouldBe "$45.00"
            amount("Balance $2,000.00 after debit of $45.00", null) shouldBe FieldExtractor.extract(
                "Balance $2,000.00 after debit of $45.00",
                createTestField(method = ExtractionMethod.SmartAmountDetection()),
            )
        }

        @Test
        fun `amount returns the nth currency amount in text order`() {
            val text = "Paid $45.00, cashback $2.25"

            amount(text, 1).value() shouldBe "$45.00"
            amount(text, 2).value() shouldBe "$2.25"
            amount(text, -1).value() shouldBe "$2.25"
        }

        @Test
        fun `amount unit follows the chosen occurrence`() {
            amount("Paid $45.00, refund 3.50 EUR", 2).shouldBeInstanceOf<ExtractionResult.Success>().unit shouldBe "EUR"
        }

        @Test
        fun `an explicit occurrence beats the balance skip`() {
            val text = "Balance $2,000.00 after debit of $45.00"

            amount(text, 1).value() shouldBe "$2,000.00"
            amount(text, 2).value() shouldBe "$45.00"
        }

        @Test
        fun `amount falls back to bare numbers when no currency amount exists`() {
            amount("Total 12.50 then 30.00", 2).value() shouldBe "30.00"
            amount("On 12/03/2025 pay 40.00 and 55.00", 1).value() shouldBe "40.00"
        }

        @Test
        fun `an out-of-range occurrence fails with the candidate count`() {
            amount("Paid $45.00, cashback $2.25", 3) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(3, 2))
            amount("nothing here", 1) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(1, 0))
            amount("Paid $45.00", 0) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(0, 1))
            amount("Paid $45.00", -2) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(-2, 1))
        }

        @Test
        fun `date returns the nth date and counts overlapping matches once`() {
            val text = "Check-in Mar 14, check-out Mar 18, 2025"

            date(text, 1).value() shouldBe "Mar 14"
            date(text, 2).value() shouldBe "Mar 18, 2025"
            date(text, -1).value() shouldBe "Mar 18, 2025"
            date(text, 3) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(3, 2))
        }

        @Test
        fun `date occurrence keeps the longest of overlapping matches`() {
            date("Due 12 January 2024 or 5/6/2025", 1).value() shouldBe "12 January 2024"
            date("Due 12 January 2024 or 5/6/2025", 2).value() shouldBe "5/6/2025"
        }

        @Test
        fun `number returns the nth unit-bearing number`() {
            val text = "You've used 4.5 GB of 10 GB"

            number(text, 2).value() shouldBe "10 GB"
            number(text, -1).value() shouldBe "10 GB"
            number(text, 3) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(3, 2))
        }

        @Test
        fun `number occurrence counts bare numbers only when no number has a unit`() {
            number("Ticket 42 opened, 17 left", 2).value() shouldBe "17"
            number("Ticket 42 used 4 GB", 1).value() shouldBe "4 GB"
        }
    }

    @Nested
    inner class SmartTimeDetectionTests {

        private fun time(text: String, occurrence: Int? = null) = FieldExtractor.extract(text, createTestField(method = ExtractionMethod.SmartTimeDetection(occurrence)))

        private fun value(text: String, occurrence: Int? = null) = time(text, occurrence).shouldBeInstanceOf<ExtractionResult.Success>().value

        @Test
        fun `detects each supported time format as written`() {
            listOf(
                "at 3:30 PM sharp" to "3:30 PM",
                "at 3:30pm sharp" to "3:30pm",
                "at 3:30 p.m. sharp" to "3:30 p.m.",
                "at 9pm sharp" to "9pm",
                "at 9 PM sharp" to "9 PM",
                "at 15:30 sharp" to "15:30",
                "a las 21h sharp" to "21h",
                "a las 21:30 h sharp" to "21:30 h",
                "a las 21h30 sharp" to "21h30",
                "at 9.30 am sharp" to "9.30 am",
                "at 3:30\u202FPM sharp" to "3:30\u202FPM",
                "at 0:05 sharp" to "0:05",
                "at 12:00 AM sharp" to "12:00 AM",
            ).forEach { (text, expected) -> value(text) shouldBe expected }
        }

        @Test
        fun `reports the position of the time`() {
            time("Your Uber arrives at 3:42 PM") shouldBe ExtractionResult.Success(value = "3:42 PM", startIndex = 21, endIndex = 28)
        }

        @Test
        fun `validates hour and minute ranges`() {
            time("at 13:60") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("at 24:00") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("at 25:30") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("at 13 pm") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("at 0 am") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("at 12:75 pm") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("at 25h30") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
        }

        @Test
        fun `accepts hh mm ss only when valid`() {
            value("Duration 01:30:00 total") shouldBe "01:30:00"
            time("Ratio 10:75:00") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
        }

        @Test
        fun `ignores decimals ratios dates phone numbers and fractions`() {
            time("Total 3.30 EUR") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Open 24/7") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("On 12/03/2025 and 2025-01-15") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Call +1 555 123 4567") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Score 3:2 today") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("I am 9 amazing") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
        }

        @Test
        fun `a single digit hour needs am or pm`() {
            time("Took 5h") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Pick 7 items") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
        }

        @Test
        fun `an hour-only suffix is a duration unless a time cue precedes it`() {
            time("Took 12h") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Battery lasts 10h") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            value("Rendez-vous \u00E0 21h") shouldBe "21h"
            value("Treffen um 18h") shouldBe "18h"
            value("Llegamos a las 21h") shouldBe "21h"
            value("Salida 21h30") shouldBe "21h30"
        }

        @Test
        fun `a score or result is not a time`() {
            time("Score 10:30") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Final result: 11:25") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            time("Marcador 12:30") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
            value("Score 3:2 today, kickoff 20:45") shouldBe "20:45"
        }

        @Test
        fun `picks the time and not a nearby gate or number`() {
            value("Boarding 21:15, gate B12") shouldBe "21:15"
            value("Dentist on Mar 14 at 3:30 PM") shouldBe "3:30 PM"
        }

        @Test
        fun `selects the occurrence`() {
            val text = "Store open 9am\u20139pm"
            value(text) shouldBe "9am"
            value(text, 2) shouldBe "9pm"
            value(text, -1) shouldBe "9pm"
            time(text, 3) shouldBe ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(3, 2))
        }

        @Test
        fun `fails when there is no time`() {
            time("Hello there") shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoTime)
        }
    }

    @Nested
    inner class SmartCodeDetectionTests {

        @Test
        fun `detects a plain verification code after a keyword`() {
            // Given: a notification text
            val text = "Your verification code is 482913"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "482913", startIndex = 26, endIndex = 32)
        }

        @Test
        fun `detects a letter-prefixed code and returns the prefix`() {
            // Given: a notification text
            val text = "G-123456 is your Google verification code"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "G-123456", startIndex = 0, endIndex = 8)
        }

        @Test
        fun `detects a hyphen-split code as shown`() {
            // Given: a notification text
            val text = "Use 123-456 to sign in. Code expires in 10 minutes"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "123-456", startIndex = 4, endIndex = 11)
        }

        @Test
        fun `detects a space-split code as shown`() {
            // Given: a notification text
            val text = "Your code: 123 456"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "123 456", startIndex = 11, endIndex = 18)
        }

        @Test
        fun `detects an uppercase alphanumeric code`() {
            // Given: a notification text
            val text = "Your login code is A1B2C3"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "A1B2C3", startIndex = 19, endIndex = 25)
        }

        @Test
        fun `detects a code after a Spanish keyword`() {
            // Given: a notification text
            val text = "Tu código es 7781"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "7781", startIndex = 13, endIndex = 17)
        }

        @Test
        fun `accepts a sole digits-only candidate without a keyword`() {
            // Given: a notification text
            val text = "Sign in with 5521 now"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "5521", startIndex = 13, endIndex = 17)
        }

        @Test
        fun `accepts a year-like code when anchored to a keyword`() {
            // Given: a notification text
            val text = "Your code is 2024"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "2024", startIndex = 13, endIndex = 17)
        }

        @Test
        fun `prefers the candidate closest to a keyword`() {
            // Given: a notification text
            val text = "Ref 9988. Your verification code is 482913"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Success(value = "482913", startIndex = 36, endIndex = 42)
        }

        @Test
        fun `rejects an amount`() {
            // Given: a notification text
            val text = "You paid \$1234.50 at Store"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects a masked card number`() {
            // Given: a notification text
            val text = "Card ****4821 charged"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects times and dates`() {
            // Given: a notification text
            val text = "Meeting at 10:30 on 12/05/2024"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects two digits-only candidates without a keyword`() {
            // Given: a notification text
            val text = "Order 4521 shipped, ref 9988"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects a phone-number-like run`() {
            // Given: a notification text
            val text = "Call 555-123-4567 now"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects a year without a keyword`() {
            // Given: a notification text
            val text = "Founded in 1999"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects a slice of a longer number`() {
            // Given: a notification text
            val text = "Your code is 123456789"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `rejects a currency-adjacent number even next to a keyword`() {
            // Given: a notification text
            val text = "Your code is 1234 USD"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the expected outcome is produced
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.NoCode)
        }

        @Test
        fun `reported positions slice back to the value`() {
            // Given: a text with a code in the middle
            val text = "Hi! Your OTP is G-123456, valid 5 min"
            val field = createTestField(method = ExtractionMethod.SmartCodeDetection)

            // When: extracting the field
            val result = FieldExtractor.extract(text, field) as ExtractionResult.Success

            // Then: the positions point at the value in the original text
            text.substring(result.startIndex, result.endIndex) shouldBe result.value
            result.value shouldBe "G-123456"
        }
    }

    @Nested
    inner class CaseInsensitiveMatchingTests {

        private fun run(text: String, method: ExtractionMethod) = FieldExtractor.extract(text, createTestField(method = method))

        @Test
        fun `keyword and anchors ignore case by default with correct positions`() {
            run("BALANCE: 99", ExtractionMethod.TextAfterKeyword("balance:")) shouldBe
                ExtractionResult.Success("99", startIndex = 9, endIndex = 11)
            run("PAID AT Lidl.", ExtractionMethod.TextBeforeKeyword("at")) shouldBe
                ExtractionResult.Success("PAID", startIndex = 0, endIndex = 4)
            run("From Lidl TO home", ExtractionMethod.TextBetweenAnchors("from", "to")) shouldBe
                ExtractionResult.Success("Lidl", startIndex = 5, endIndex = 9)
        }

        @Test
        fun `match case restores exact matching`() {
            run("BALANCE: 99", ExtractionMethod.TextAfterKeyword("balance:", ignoreCase = false))
                .shouldBeInstanceOf<ExtractionResult.Failure>()
            run("PAID AT Lidl.", ExtractionMethod.TextBeforeKeyword("at", ignoreCase = false))
                .shouldBeInstanceOf<ExtractionResult.Failure>()
            run("From Lidl TO home", ExtractionMethod.TextBetweenAnchors("from", "to", ignoreCase = false))
                .shouldBeInstanceOf<ExtractionResult.Failure>()
        }

        @Test
        fun `max length still applies when matching ignores case`() {
            run("TOTAL: 12345", ExtractionMethod.TextAfterKeyword("total:", maxLength = 3, ignoreCase = true)) shouldBe
                ExtractionResult.Success("12", startIndex = 7, endIndex = 9)
        }
    }

    @Nested
    inner class ContainsTextTests {

        private fun contains(text: String, vararg terms: String, ignoreCase: Boolean = true) = FieldExtractor.extract(
            text,
            createTestField(
                fieldType = RuleField.FieldType.BOOLEAN,
                method = ExtractionMethod.ContainsText(terms.toList(), ignoreCase),
            ),
        )

        @Test
        fun `returns true with the position of the first matching term`() {
            contains("Your payment was declined", "rejected", "declined") shouldBe
                ExtractionResult.Success(value = "true", startIndex = 17, endIndex = 25)
        }

        @Test
        fun `returns false without a position when no term occurs`() {
            val result = contains("Your payment succeeded", "declined", "rejected")

            result shouldBe ExtractionResult.Success(value = "false")
            (result as ExtractionResult.Success).hasPosition shouldBe false
        }

        @Test
        fun `ignores case by default and honours match case`() {
            contains("PAYMENT DECLINED", "declined").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "true"
            contains("PAYMENT DECLINED", "declined", ignoreCase = false).shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "false"
        }

        @Test
        fun `blank terms are ignored`() {
            contains("anything", "", "  ", "thing").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "true"
            contains("anything", "", "  ", "zzz").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "false"
        }

        @Test
        fun `fails when there are no non-blank terms`() {
            contains("anything") shouldBe ExtractionResult.Failure(ExtractionFailureReason.TermsEmpty)
            contains("anything", " ", "") shouldBe ExtractionResult.Failure(ExtractionFailureReason.TermsEmpty)
        }

        @Test
        fun `a string field with another method still rejects blank values`() {
            val field = createTestField(method = ExtractionMethod.TextAfterKeyword("Total:"))

            FieldExtractor.extract("Total:   ", field) shouldBe ExtractionResult.Failure(ExtractionFailureReason.EmptyValue)
        }
    }

    @Nested
    inner class ResultValidationTests {

        @Test
        fun `rejects a blank extracted value`() {
            // Given: anchors that enclose only whitespace
            val text = "a    b"
            val field = createTestField(method = ExtractionMethod.TextBetweenAnchors(startAnchor = "a", endAnchor = "b"))

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: the blank value is rejected
            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.EmptyValue)
        }

        @Test
        fun `rejects a number field whose value has no digit`() {
            // Given: a number field extracting plain text
            val text = "Total: abc"
            val field = createTestField(
                fieldType = RuleField.FieldType.NUMBER,
                method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = null),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            (result as ExtractionResult.Failure).reason.shouldBeInstanceOf<ExtractionFailureReason.NotANumber>()
        }

        @Test
        fun `rejects a currency field whose value has no digit`() {
            // Given: a currency field extracting a lone symbol
            val text = "Total: $"
            val field = createTestField(
                fieldType = RuleField.FieldType.CURRENCY,
                method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = null),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction fails
            result.shouldBeInstanceOf<ExtractionResult.Failure>()
        }

        @Test
        fun `accepts a number field whose value has a digit`() {
            // Given: a number field extracting a numeric value
            val text = "Total: 42"
            val field = createTestField(
                fieldType = RuleField.FieldType.NUMBER,
                method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = null),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction succeeds
            result shouldBe ExtractionResult.Success(value = "42", startIndex = 7, endIndex = 9)
        }

        @Test
        fun `does not require digits for string fields`() {
            // Given: a string field extracting plain text
            val text = "Total: abc"
            val field = createTestField(
                method = ExtractionMethod.TextAfterKeyword(keyword = "Total:", maxLength = null),
            )

            // When: extracting the field
            val result = FieldExtractor.extract(text, field)

            // Then: extraction succeeds
            result shouldBe ExtractionResult.Success(value = "abc", startIndex = 7, endIndex = 10)
        }
    }

    @Nested
    inner class CandidateCountTests {

        @Test
        fun `counts currency amounts in the text`() {
            FieldExtractor.candidateCount("Paid 100 kr to A and 250 kr to B", ExtractionMethod.SmartAmountDetection()) shouldBe 2
        }

        @Test
        fun `counts zero when the text has no amount`() {
            FieldExtractor.candidateCount("Hello there", ExtractionMethod.SmartAmountDetection()) shouldBe 0
        }

        @Test
        fun `counts dates numbers and times`() {
            FieldExtractor.candidateCount("From 2024-01-15 to 2024-01-20", ExtractionMethod.SmartDateDetection()) shouldBe 2
            FieldExtractor.candidateCount("Battery 4.5 GB and 72%", ExtractionMethod.SmartNumberDetection()) shouldBe 2
            FieldExtractor.candidateCount("Leaves 15:30 arrives 17:45", ExtractionMethod.SmartTimeDetection()) shouldBe 2
        }

        @Test
        fun `methods without an occurrence choice have no count`() {
            FieldExtractor.candidateCount("anything", ExtractionMethod.ContainsText(listOf("a"))) shouldBe null
        }
    }
}
