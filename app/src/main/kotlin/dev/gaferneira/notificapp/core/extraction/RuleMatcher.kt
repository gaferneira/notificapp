package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleCondition
import java.text.Normalizer
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Pure Kotlin object for checking if a notification matches rule conditions.
 *
 * No Android dependencies - fully unit testable. "Now" arrives as a parameter (never read from a
 * clock internally) so day-of-week/time-range evaluation stays a pure function of its inputs -
 * `core/extraction` cannot depend on `core/notification`'s `CurrentTimeProvider` (reverse
 * dependency).
 */
object RuleMatcher {

    private const val NBSP = '\u00A0'
    private const val NARROW_NBSP = '\u202F'
    private const val WORD_CHAR = "[\\p{L}\\p{N}\\p{M}]"

    /**
     * Check if a notification matches the given conditions according to [combinator].
     *
     * @param notification The notification to check
     * @param conditions List of conditions to evaluate
     * @param now The evaluation instant, for day-of-week/time-range conditions
     * @param combinator How to combine the conditions: ALL (AND) or ANY (OR)
     * @param extracted The rule's extracted values by field id, for conditions on extracted values
     *   (a field missing from the map failed extraction, so its conditions are false)
     * @return true if the conditions match according to the combinator, false otherwise
     */
    fun matches(
        notification: Notification,
        conditions: List<RuleCondition>,
        now: LocalDateTime,
        combinator: ConditionCombinator = ConditionCombinator.ALL,
        extracted: Map<String, ExtractedValue> = emptyMap(),
    ): Boolean {
        if (conditions.isEmpty()) return true
        return when (combinator) {
            ConditionCombinator.ALL -> conditions.all { condition ->
                matchesCondition(notification, condition, now, extracted)
            }
            ConditionCombinator.ANY -> conditions.any { condition ->
                matchesCondition(notification, condition, now, extracted)
            }
        }
    }

    /**
     * Check if a single condition matches the notification. Total and fail-closed: every sealed
     * member resolves to a boolean, never throws.
     */

    private fun matchesCondition(
        notification: Notification,
        condition: RuleCondition,
        now: LocalDateTime,
        extracted: Map<String, ExtractedValue>,
    ): Boolean = when (condition) {
        is RuleCondition.ContentMatchCondition -> matchesContent(notification, condition)
        is RuleCondition.ExtractedValueCondition -> ExtractedValueMatcher.matches(condition, extracted, now.toLocalDate())
        is RuleCondition.DetectedValueCondition -> DetectedValueMatcher.matches(condition, notification.title, notification.content)
        is RuleCondition.DayOfWeekCondition -> now.dayOfWeek in condition.days
        is RuleCondition.TimeRangeCondition -> matchesTimeRange(condition, now.toLocalTime().truncatedTo(ChronoUnit.MINUTES))
        // An empty group is fail-closed (unlike the top-level list, where empty means "global rule").
        is RuleCondition.Group -> condition.children.isNotEmpty() &&
            matches(notification, condition.children, now, condition.combinator, extracted)
    }

    private fun matchesContent(notification: Notification, condition: RuleCondition.ContentMatchCondition): Boolean {
        val satisfied = when (condition.condition) {
            MatchingCondition.TITLE_OR_CONTENT -> anyField(notification.title, notification.content, condition)
            else -> matchesField(getValueForCondition(notification, condition.condition), condition)
        }
        // An unevaluable regex (too slow / too complex) fails closed: false even when negated.
        return satisfied != null && satisfied != condition.negate
    }

    /** True if either field satisfies [condition]; null only when none did and one could not be evaluated. */
    private fun anyField(first: String?, second: String?, condition: RuleCondition.ContentMatchCondition): Boolean? {
        val a = matchesField(first, condition)
        if (a == true) return true
        val b = matchesField(second, condition)
        return if (b == true) {
            true
        } else if (a == null || b == null) {
            null
        } else {
            false
        }
    }

    /** A missing title/content is empty text, so a negated condition on it matches. */
    private fun matchesField(text: String?, condition: RuleCondition.ContentMatchCondition): Boolean? = matchesAnyValue(normalizeForMatching(text.orEmpty()), condition)

    /**
     * True when any value of [condition] matches [subject]; null when none did and one could not be
     * evaluated (an unevaluable regex), so a bad pattern never makes the condition pass.
     */
    private fun matchesAnyValue(subject: String, condition: RuleCondition.ContentMatchCondition): Boolean? {
        var unevaluable = false
        for (value in condition.values) {
            when (matchesText(subject, value, condition)) {
                true -> return true
                null -> unevaluable = true
                false -> Unit
            }
        }
        return if (unevaluable) null else false
    }

    private fun matchesText(subject: String, value: String, condition: RuleCondition.ContentMatchCondition): Boolean? {
        val ignoreCase = condition.ignoreCase
        if (condition.operator == MatchingOperator.REGEX_MATCH) return matchesRegex(subject, value, ignoreCase)

        val needle = normalizeForMatching(value).trim()
        return when (condition.operator) {
            MatchingOperator.CONTAINS -> subject.contains(needle, ignoreCase)
            MatchingOperator.STARTS_WITH -> subject.startsWith(needle, ignoreCase)
            MatchingOperator.ENDS_WITH -> subject.endsWith(needle, ignoreCase)
            MatchingOperator.EQUALS -> subject.equals(needle, ignoreCase)
            MatchingOperator.CONTAINS_WORD -> containsWord(subject, needle, ignoreCase)
            MatchingOperator.REGEX_MATCH -> false
        }
    }

    /**
     * Makes visually identical text compare equal: Unicode NFC (a decomposed "o" + combining acute
     * equals "ó") and NBSP / narrow NBSP folded to a plain space. Applied to the notification text
     * and to non-regex condition values; stored values keep exactly what the user typed.
     */
    private fun normalizeForMatching(text: String): String {
        val composed = if (Normalizer.isNormalized(text, Normalizer.Form.NFC)) text else Normalizer.normalize(text, Normalizer.Form.NFC)
        return if (composed.indexOf(NBSP) >= 0 || composed.indexOf(NARROW_NBSP) >= 0) {
            composed.replace(NBSP, ' ').replace(NARROW_NBSP, ' ')
        } else {
            composed
        }
    }

    /**
     * Whole-word containment with Unicode-aware boundaries: the match may not be glued to a letter,
     * digit or combining mark on either side. The value is matched literally. Boundaries are only
     * enforced on an edge that is itself a word character, so a value like "$45" still matches
     * after a letter-free separator.
     */
    private fun containsWord(subject: String, needle: String, ignoreCase: Boolean): Boolean {
        if (needle.isEmpty()) return false
        val before = if (needle.first().isWordChar()) "(?<!$WORD_CHAR)" else ""
        val after = if (needle.last().isWordChar()) "(?!$WORD_CHAR)" else ""
        return RegexCache.compiled(before + Regex.escape(needle) + after, ignoreCase).containsMatchIn(subject)
    }

    private fun Char.isWordChar(): Boolean = isLetterOrDigit() ||
        Character.getType(this).let {
            it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() || it == Character.ENCLOSING_MARK.toInt()
        }

    /**
     * Evaluate a [RuleCondition.TimeRangeCondition] against a minute-truncated [t]. Closed-inclusive:
     * `start <= end` matches `[start, end]`; `start > end` wraps midnight, matching `t >= start` OR
     * `t <= end`. A degenerate `start == end` range therefore matches only that exact minute.
     */
    private fun matchesTimeRange(condition: RuleCondition.TimeRangeCondition, t: LocalTime): Boolean = if (condition.start <= condition.end) {
        t >= condition.start && t <= condition.end
    } else {
        t >= condition.start || t <= condition.end
    }

    /**
     * Extract the relevant value from the notification based on the condition type.
     */
    private fun getValueForCondition(
        notification: Notification,
        condition: MatchingCondition,
    ): String? = when (condition) {
        MatchingCondition.TEXT_CONTENT -> notification.content
        MatchingCondition.TITLE -> notification.title
        MatchingCondition.APP_NAME -> notification.appName
        MatchingCondition.PACKAGE_NAME -> notification.packageName
        MatchingCondition.TITLE_OR_CONTENT -> null // evaluated per field in matchesContent
    }

    /**
     * Check if a value matches a regex pattern.
     */
    private fun matchesRegex(value: String, pattern: String, ignoreCase: Boolean): Boolean? = when (val outcome = UserRegex.containsMatch(pattern, ignoreCase, value)) {
        is UserRegex.Outcome.Value -> outcome.value
        // Invalid, unsupported or too complex: the condition cannot be evaluated.
        else -> null
    }
}
