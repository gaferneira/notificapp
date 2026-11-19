package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import kotlin.system.measureTimeMillis

/**
 * User-supplied regexes must never hang or crash notification processing: RE2/J matches in linear
 * time (no catastrophic backtracking, also on Android where native ICU ignores any deadline), and
 * stack overflows are contained. Conditions fail closed; extraction reports a failure.
 */
class RegexSafetyTest {

    private val now = LocalDateTime.of(2026, 7, 6, 12, 0)

    /** Exponential under a backtracking engine on a run of 'a's that does not end the text. */
    private val catastrophicPattern = "(.*a){25}$"
    private val catastrophicText = "a".repeat(CATASTROPHIC_LENGTH) + "!"

    /** Hundreds of nested groups overflow the regex compiler's recursion. */
    private val deeplyNestedPattern = "(".repeat(20_000) + "a" + ")".repeat(20_000)

    private fun conditionMatches(pattern: String, content: String, negate: Boolean = false): Boolean = RuleMatcher.matches(
        createTestNotification(content = content),
        listOf(createTestCondition(operator = MatchingOperator.REGEX_MATCH, value = pattern, negate = negate)),
        now,
    )

    private fun extract(pattern: String, text: String): ExtractionResult = FieldExtractor.extract(text, createTestField(method = ExtractionMethod.RegexPattern(pattern = pattern, captureGroup = 0)))

    // region RuleMatcher

    @Test
    fun `a catastrophic regex condition returns false quickly`() {
        var result = true

        val elapsed = measureTimeMillis { result = conditionMatches(catastrophicPattern, catastrophicText) }

        result shouldBe false
        elapsed shouldBeLessThan 1_000L
    }

    @Test
    fun `the textbook nested-quantifier regex returns quickly`() {
        var result = true

        val elapsed = measureTimeMillis { result = conditionMatches("(a+)+$", catastrophicText) }

        result shouldBe false
        elapsed shouldBeLessThan 1_000L
    }

    @Test
    fun `a catastrophic negated regex condition is evaluated normally and matches`() {
        // The engine finishes, so "does not match" is a real answer, not a failure to evaluate.
        conditionMatches(catastrophicPattern, catastrophicText, negate = true) shouldBe true
    }

    @Test
    fun `a deeply nested regex condition does not crash and does not match`() {
        conditionMatches(deeplyNestedPattern, "a") shouldBe false
    }

    @Test
    fun `a regex that recurses deeply on a long notification does not crash`() {
        // Alternation inside a repeated group recurses once per character in java.util.regex.
        conditionMatches("(?:a|b)*c", "ab".repeat(200_000)) shouldBe false
    }

    @Test
    fun `an ordinary regex condition is unaffected by the guard`() {
        conditionMatches("code: \\d{4}", "Your code: 4821") shouldBe true
        conditionMatches("code: \\d{4}", "No digits here") shouldBe false
    }

    // endregion

    // region FieldExtractor

    @Test
    fun `catastrophic extraction regexes finish quickly and report no match`() {
        listOf(catastrophicPattern, "(a+)+$").forEach { pattern ->
            var result: ExtractionResult = ExtractionResult.Success("x")

            val elapsed = measureTimeMillis { result = extract(pattern, catastrophicText) }

            result shouldBe ExtractionResult.Failure(ExtractionFailureReason.PatternNoMatch)
            elapsed shouldBeLessThan 1_000L
        }
    }

    @Test
    fun `a deeply nested extraction regex fails instead of crashing`() {
        extract(deeplyNestedPattern, "a").shouldBeInstanceOf<ExtractionResult.Failure>()
    }

    @Test
    fun `an ordinary extraction regex still extracts`() {
        extract("\\d{4}", "Your code: 4821").shouldBeInstanceOf<ExtractionResult.Success>().value shouldBe "4821"
    }

    // endregion

    // region UserRegex

    @Test
    fun `evaluate reports an invalid pattern with its description`() {
        val outcome = UserRegex.containsMatch("(unclosed", ignoreCase = false, subject = "x")

        outcome.shouldBeInstanceOf<UserRegex.Outcome.InvalidPattern>()
    }

    @Test
    fun `lookarounds and backreferences are reported as unsupported`() {
        listOf("foo(?=bar)", "foo(?!bar)", "(?<=a)b", "(?<!a)b", "(a)\\1", "a++", "(?>a)").forEach { pattern ->
            UserRegex.validate(pattern) shouldBe UserRegex.ValidationResult.Unsupported
        }
    }

    @Test
    fun `a plain syntax error is invalid rather than unsupported`() {
        UserRegex.validate("(unclosed").shouldBeInstanceOf<UserRegex.ValidationResult.Invalid>()
        UserRegex.validate("[a-").shouldBeInstanceOf<UserRegex.ValidationResult.Invalid>()
        UserRegex.validate("\\d+(?:a|b)") shouldBe UserRegex.ValidationResult.Valid
    }

    @Test
    fun `the case-insensitive flag is honored`() {
        UserRegex.containsMatch("hello", ignoreCase = true, subject = "HELLO") shouldBe UserRegex.Outcome.Value(true)
        UserRegex.containsMatch("hello", ignoreCase = false, subject = "HELLO") shouldBe UserRegex.Outcome.Value(false)
    }

    @Test
    fun `unicode classes are supported`() {
        UserRegex.containsMatch("^\\p{L}+$", ignoreCase = false, subject = "canción") shouldBe UserRegex.Outcome.Value(true)
        UserRegex.containsMatch("^\\p{L}+$", ignoreCase = false, subject = "can1ción") shouldBe UserRegex.Outcome.Value(false)
    }

    @Test
    fun `an unsupported pattern fails a condition closed and an extraction with a reason`() {
        conditionMatches("foo(?=bar)", "foobar") shouldBe false
        conditionMatches("foo(?=bar)", "foobar", negate = true) shouldBe false
        extract("foo(?=bar)", "foobar").shouldBeInstanceOf<ExtractionResult.Failure>()
    }

    // endregion

    private companion object {
        const val CATASTROPHIC_LENGTH = 10_000
    }
}
