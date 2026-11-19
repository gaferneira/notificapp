package dev.gaferneira.notificapp.core.extraction

import com.google.re2j.Pattern
import com.google.re2j.PatternSyntaxException
import java.util.Collections

/**
 * Single entry point for regular expressions written by the user (rule regex conditions and regex
 * extraction fields). Runs on RE2/J, which matches in time linear in the subject: catastrophic
 * backtracking (`(a+)+$`) cannot happen, and no deadline is needed. The cost is RE2 syntax: no
 * lookarounds, backreferences or possessive/atomic groups (ADR 016). Callers fail closed.
 *
 * Built-in detectors keep `kotlin.text.Regex`; only patterns typed by the user come through here.
 */
object UserRegex {

    /** What happened when a user regex was compiled and run. */
    sealed interface Outcome<out T> {
        data class Value<T>(val value: T) : Outcome<T>

        /** The pattern does not compile; [description] is the engine's (English) reason. */
        data class InvalidPattern(val description: String) : Outcome<Nothing>

        /** The pattern uses syntax RE2 does not support (lookaround, backreference, ...). */
        data object Unsupported : Outcome<Nothing>

        /** The pattern nests so deeply that the engine's parser ran out of stack. */
        data object TooComplex : Outcome<Nothing>
    }

    /** Result of checking a pattern without running it. */
    sealed interface ValidationResult {
        data object Valid : ValidationResult

        /** Lookaround, backreference, possessive quantifier or atomic group: valid in Java, not in RE2. */
        data object Unsupported : ValidationResult

        data class Invalid(val description: String) : ValidationResult
    }

    /** Checks [pattern] without a subject, telling unsupported syntax apart from a plain syntax error. */
    fun validate(pattern: String): ValidationResult = when (val compiled = compile(pattern, ignoreCase = false)) {
        is Outcome.Value -> ValidationResult.Valid
        is Outcome.InvalidPattern -> ValidationResult.Invalid(compiled.description)
        Outcome.Unsupported -> ValidationResult.Unsupported
        Outcome.TooComplex -> ValidationResult.Invalid("Pattern too complex")
    }

    /** True when [pattern] is a valid, supported regular expression. */
    fun isValid(pattern: String): Boolean = validate(pattern) == ValidationResult.Valid

    /** Compiles [pattern] (cached) and runs [block] on it. */
    fun <T> evaluate(pattern: String, ignoreCase: Boolean, block: (Pattern) -> T): Outcome<T> = when (val compiled = compile(pattern, ignoreCase)) {
        is Outcome.Value -> try {
            Outcome.Value(block(compiled.value))
        } catch (ignored: StackOverflowError) {
            Outcome.TooComplex
        }
        is Outcome.InvalidPattern -> compiled
        Outcome.Unsupported -> Outcome.Unsupported
        Outcome.TooComplex -> Outcome.TooComplex
    }

    /** True when [pattern] matches anywhere in [subject]; fails with the non-value outcome otherwise. */
    fun containsMatch(pattern: String, ignoreCase: Boolean, subject: String): Outcome<Boolean> = evaluate(pattern, ignoreCase) { it.matcher(subject).find() }

    private fun compile(pattern: String, ignoreCase: Boolean): Outcome<Pattern> {
        val key = Key(pattern, ignoreCase)
        cache[key]?.let { return Outcome.Value(it) }
        return try {
            Outcome.Value(Pattern.compile(pattern, if (ignoreCase) Pattern.CASE_INSENSITIVE else 0).also { cache[key] = it })
        } catch (e: PatternSyntaxException) {
            if (isUnsupported(pattern, e)) Outcome.Unsupported else Outcome.InvalidPattern(e.description.orEmpty())
        } catch (ignored: StackOverflowError) {
            Outcome.TooComplex
        }
    }

    /** RE2's own messages for the constructs it deliberately leaves out, plus a scan for the ones it reports generically. */
    private fun isUnsupported(pattern: String, e: PatternSyntaxException): Boolean {
        val description = e.description.orEmpty()
        return description.startsWith("invalid or unsupported Perl syntax") ||
            (description.startsWith("invalid named capture") && LOOKBEHIND.containsMatchIn(pattern)) ||
            (description.startsWith("invalid escape sequence") && BACKREFERENCE.containsMatchIn(pattern)) ||
            (description.startsWith("invalid nested repetition operator") && POSSESSIVE.containsMatchIn(pattern))
    }

    private val BACKREFERENCE = Regex("""(?<!\\)(?:\\\\)*\\[1-9]|\\k<""")
    private val LOOKBEHIND = Regex("""\(\?<[=!]""")
    private val POSSESSIVE = Regex("""[*+?}]\+""")

    private data class Key(val pattern: String, val ignoreCase: Boolean)

    private const val CACHE_MAX = 64

    private val cache: MutableMap<Key, Pattern> = Collections.synchronizedMap(
        object : LinkedHashMap<Key, Pattern>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Pattern>) = size > CACHE_MAX
        },
    )
}
