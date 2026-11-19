package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.domain.model.RuleField.FieldType
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class ExtractionProposerTest {

    private val revolut = "You spent €612.40 at MediaMarkt. Balance: €1,234.56"
    private val amazon = "Arriving tomorrow by 9 PM: Kindle Paperwhite"
    private val otp = "Your verification code is 482913. Do not share it."
    private val spanish = "Compra de 1.234,56 € en MERCADONA"
    private val multiline = "Order shipped\nTracking: 1Z999AA10123456784\nDelivery by Friday"

    private fun proposals(text: String, selected: String, occurrence: Int = 0): List<ExtractionProposer.Proposal> {
        var start = -1
        repeat(occurrence + 1) { start = text.indexOf(selected, start + 1) }
        check(start >= 0) { "'$selected' not in text" }
        return ExtractionProposer.propose(text, start until start + selected.length)
    }

    private fun tokenTexts(text: String) = ExtractionProposer.tokens(text).map { it.text }

    @Nested
    inner class Tokens {

        @Test
        fun `amounts dates times and words become one token each`() {
            val tokens = tokenTexts(amazon)

            tokens shouldContain "tomorrow"
            tokens shouldContain "9 PM"
            tokens shouldContain "Kindle"
            tokens shouldContain "Paperwhite"
        }

        @Test
        fun `a currency amount is one token including its marker`() {
            val tokens = tokenTexts(revolut)

            tokens shouldContain "€612.40"
            tokens shouldContain "€1,234.56"
            tokens shouldContain "MediaMarkt"
        }

        @Test
        fun `tokens never overlap and are in text order`() {
            listOf(revolut, amazon, otp, spanish, multiline).forEach { text ->
                val tokens = ExtractionProposer.tokens(text)
                tokens.zipWithNext().forEach { (a, b) -> (a.range.last < b.range.first) shouldBe true }
                tokens.forEach { text.substring(it.range.first, it.range.last + 1) shouldBe it.text }
            }
        }

        @Test
        fun `a detector span wins over the words inside it`() {
            val tokens = tokenTexts(amazon)

            tokens.contains("9") shouldBe false
            tokens.contains("PM") shouldBe false
        }

        @Test
        fun `tokens carry their kind`() {
            val byText = ExtractionProposer.tokens(revolut).associateBy { it.text }

            byText.getValue("€612.40").kind shouldBe ExtractionProposer.TokenKind.AMOUNT
            byText.getValue("MediaMarkt").kind shouldBe ExtractionProposer.TokenKind.WORD
        }

        @Test
        fun `blank text has no tokens`() {
            ExtractionProposer.tokens("   ") shouldBe emptyList()
        }
    }

    @Nested
    inner class Smart {

        @Test
        fun `the transaction amount is proposed as smart amount on Auto`() {
            val first = proposals(revolut, "€612.40").first()

            first.method shouldBe ExtractionMethod.SmartAmountDetection(null)
            first.fieldType shouldBe FieldType.CURRENCY
            first.reason shouldBe ExtractionProposer.Reason.SMART_AMOUNT
        }

        @Test
        fun `the balance needs an explicit occurrence`() {
            proposals(revolut, "€1,234.56").first().method shouldBe ExtractionMethod.SmartAmountDetection(2)
        }

        @Test
        fun `a relative date word is a smart date`() {
            val first = proposals(amazon, "tomorrow").first()

            first.method shouldBe ExtractionMethod.SmartDateDetection(null)
            first.fieldType shouldBe FieldType.DATE
        }

        @Test
        fun `a time is a smart time kept as text`() {
            val first = proposals(amazon, "9 PM").first()

            first.method shouldBe ExtractionMethod.SmartTimeDetection(null)
            first.fieldType shouldBe FieldType.STRING
        }

        @Test
        fun `a verification code is a smart code`() {
            val first = proposals(otp, "482913").first()

            first.method shouldBe ExtractionMethod.SmartCodeDetection
            first.fieldType shouldBe FieldType.STRING
        }

        @Test
        fun `a number with a unit is a smart number`() {
            val text = "Battery at 72% and 4.5 GB free"
            val first = proposals(text, "4.5 GB").first()

            first.method shouldBe ExtractionMethod.SmartNumberDetection(2)
            first.fieldType shouldBe FieldType.NUMBER
        }
    }

    @Nested
    inner class Manual {

        @Test
        fun `a merchant between a preposition and a period is proposed with anchors`() {
            val first = proposals(revolut, "MediaMarkt").first()

            first.method shouldBe ExtractionMethod.TextBetweenAnchors("at ", ".", ignoreCase = true)
            first.fieldType shouldBe FieldType.STRING
            first.reason shouldBe ExtractionProposer.Reason.BETWEEN_ANCHORS
        }

        @Test
        fun `a stable colon context is kept when the words before it are volatile`() {
            val first = proposals(amazon, "Kindle").first()

            first.method.shouldBeInstanceOf<ExtractionMethod.RegexPattern>().pattern.startsWith(": (") shouldBe true
        }

        @Test
        fun `a value at the end of the text is proposed as text after a keyword`() {
            val first = proposals(spanish, "MERCADONA").first()

            first.method shouldBe ExtractionMethod.TextAfterKeyword("en ", maxLength = null, ignoreCase = true)
        }

        @Test
        fun `text after a keyword is not offered when more text follows the value`() {
            proposals(revolut, "MediaMarkt").map { it.method }
                .filterIsInstance<ExtractionMethod.TextAfterKeyword>() shouldBe emptyList()
        }

        @Test
        fun `a regex alternative uses the escaped left context and a capture group`() {
            val regex = proposals(revolut, "MediaMarkt")
                .map { it.method }
                .filterIsInstance<ExtractionMethod.RegexPattern>()
                .first()

            regex.captureGroup shouldBe 1
            regex.pattern.startsWith("at ") shouldBe true
        }

        @Test
        fun `regex metacharacters in the context are escaped`() {
            val text = "Total (EUR): 15 items shipped"
            val methods = proposals(text, "shipped").map { it.method }

            methods.filterIsInstance<ExtractionMethod.RegexPattern>().forEach { it.pattern.contains("\\(") shouldBe false }
            methods.shouldNotBeEmpty()
        }

        @Test
        fun `a whole line is proposed as line extraction`() {
            proposals(multiline, "Order shipped").map { it.method } shouldContain ExtractionMethod.LineExtraction(1)
            proposals(multiline, "Tracking: 1Z999AA10123456784").map { it.method } shouldContain ExtractionMethod.LineExtraction(2)
        }

        @Test
        fun `a partial line is not proposed as line extraction`() {
            proposals(multiline, "shipped").map { it.method }.filterIsInstance<ExtractionMethod.LineExtraction>() shouldBe emptyList()
        }

        @Test
        fun `a value at the start of the text is proposed as text before a keyword`() {
            val methods = proposals(revolut, "You").map { it.method }

            methods.filterIsInstance<ExtractionMethod.TextBeforeKeyword>().shouldNotBeEmpty()
        }

        @Test
        fun `anchors beat the after keyword and regex, smart beats anchors`() {
            val reasons = proposals(revolut, "MediaMarkt").map { it.reason }

            reasons.indexOf(ExtractionProposer.Reason.BETWEEN_ANCHORS) shouldBe 0
            reasons.indexOf(ExtractionProposer.Reason.REGEX) shouldBe 1
        }
    }

    @Nested
    inner class Stability {

        private fun contextsOf(method: ExtractionMethod): List<String> = when (method) {
            is ExtractionMethod.TextBetweenAnchors -> listOf(method.startAnchor, method.endAnchor)
            is ExtractionMethod.TextAfterKeyword -> listOf(method.keyword)
            is ExtractionMethod.TextBeforeKeyword -> listOf(method.keyword)
            is ExtractionMethod.RegexPattern -> listOf(method.pattern.substringBefore("("))
            else -> emptyList()
        }

        private fun build(method: ExtractionMethod) = RuleField(id = "t", name = "t", fieldType = FieldType.STRING, method = method)

        private fun valueOf(text: String, proposal: ExtractionProposer.Proposal): String? = (FieldExtractor.extract(text, build(proposal.method)) as? ExtractionResult.Success)?.value

        @Test
        fun `no proposal for the revolut sample has a digit in its context`() {
            proposals(revolut, "MediaMarkt").forEach { proposal ->
                contextsOf(proposal.method).forEach { context ->
                    withClue("${proposal.method}") { context.any { it.isDigit() } shouldBe false }
                }
            }
        }

        @Test
        fun `at most one proposal per method kind and at most four in total`() {
            listOf(revolut, amazon, otp, spanish, multiline).forEach { text ->
                ExtractionProposer.tokens(text).forEach { token ->
                    val found = ExtractionProposer.propose(text, token.range)
                    withClue("'${token.text}' in '$text'") {
                        (found.size <= 4) shouldBe true
                        found.map { it.method::class }.distinct().size shouldBe found.size
                    }
                }
            }
        }

        @Test
        fun `every revolut proposal survives a different amount and merchant`() {
            val second = "You spent €12.40 at Lidl. Balance: €98.10"
            val found = proposals(revolut, "MediaMarkt")
            found.shouldNotBeEmpty()
            found.forEach { withClue("${it.method}") { valueOf(second, it) shouldBe "Lidl" } }
        }

        @Test
        fun `every amazon proposal survives a different date, time and product`() {
            val second = "Arriving Friday by 7 PM: Echo Dot"
            val found = proposals(amazon, "Kindle")
            found.shouldNotBeEmpty()
            found.forEach { withClue("${it.method}") { valueOf(second, it) shouldBe "Echo" } }
        }
    }

    @Nested
    inner class Verification {

        private fun extract(text: String, method: ExtractionMethod): ExtractionResult.Success {
            val field = RuleField(id = "t", name = "t", fieldType = FieldType.STRING, method = method)
            return FieldExtractor.extract(text, field).shouldBeInstanceOf<ExtractionResult.Success>()
        }

        @Test
        fun `every proposal for every token extracts exactly the tapped text`() {
            listOf(revolut, amazon, otp, spanish, multiline).forEach { text ->
                ExtractionProposer.tokens(text).forEach { token ->
                    val found = ExtractionProposer.propose(text, token.range)
                    found.forEach { proposal ->
                        val hit = extract(text, proposal.method)
                        hit.startIndex shouldBe token.range.first
                        hit.endIndex shouldBe token.range.last + 1
                        hit.value shouldBe token.text
                    }
                }
            }
        }

        @Test
        fun `every token of the realistic samples gets at least one proposal`() {
            listOf(revolut, amazon, otp, spanish, multiline).forEach { text ->
                // A word right after a detected or digit-bearing token (e.g. "at" after an amount) has only volatile context: none is offered
                val tokens = ExtractionProposer.tokens(text)
                tokens.filterIndexed { i, _ -> tokens.getOrNull(i - 1).let { it == null || (it.kind == ExtractionProposer.TokenKind.WORD && it.text.none(Char::isDigit)) } }.forEach { token ->
                    withClue("'${token.text}' in '$text'") { ExtractionProposer.propose(text, token.range).shouldNotBeEmpty() }
                }
            }
        }

        @Test
        fun `a range outside the text or blank yields nothing`() {
            ExtractionProposer.propose(revolut, 500..510) shouldBe emptyList()
            ExtractionProposer.propose("a  b", 1..1) shouldBe emptyList()
        }
    }
}
