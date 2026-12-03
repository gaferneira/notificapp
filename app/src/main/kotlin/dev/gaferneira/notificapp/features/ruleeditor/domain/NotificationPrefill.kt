package dev.gaferneira.notificapp.features.ruleeditor.domain

import dev.gaferneira.notificapp.core.extraction.ExtractionResult
import dev.gaferneira.notificapp.core.extraction.FieldExtractor
import dev.gaferneira.notificapp.core.extraction.FieldSuggester
import dev.gaferneira.notificapp.core.extraction.RuleMatcher
import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import java.time.LocalDateTime
import java.util.UUID

/** Longest value a prefilled condition carries, so a long headline doesn't become an unmatchable rule. */
const val PREFILL_VALUE_MAX_LENGTH = 60

/**
 * The single content condition a rule created from [notification] starts with: the title when it has
 * one, otherwise the first non-blank line of the body (looked up in title or content), otherwise none. Always a "contains" match,
 * trimmed and capped at [PREFILL_VALUE_MAX_LENGTH] characters.
 */
fun prefillConditionFrom(notification: Notification, newId: () -> String = { UUID.randomUUID().toString() }): RuleCondition? {
    val title = notification.title?.trim().orEmpty()
    val bodyLine = notification.content?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }.orEmpty()
    val (field, value) = when {
        title.isNotEmpty() -> MatchingCondition.TITLE to title
        bodyLine.isNotEmpty() -> MatchingCondition.TITLE_OR_CONTENT to bodyLine
        else -> return null
    }
    return RuleCondition.ContentMatchCondition(
        id = newId(),
        condition = field,
        operator = MatchingOperator.CONTAINS,
        values = listOf(value.take(PREFILL_VALUE_MAX_LENGTH).trim()),
    )
}

/** What a rule created from a notification starts with: AND-combined [conditions] and Extract data [fields]. */
data class NotificationPrefill(
    val conditions: List<RuleCondition>,
    val fields: List<RuleField>,
) {
    val isEmpty: Boolean get() = conditions.isEmpty() && fields.isEmpty()
}

/** Fewest recent same-app titles that must share a prefix with the sample for it to count as "stable". */
private const val MIN_PREFIX_SUPPORT = 2
private const val MIN_PREFIX_LENGTH = 3
private const val MAX_FIELDS = 3
private val WHITESPACE = Regex("\\s+")
private val EDGE_PUNCTUATION = Regex("^[\\p{P}\\s]+|[\\p{P}\\s]+$")
private val PREFIX_TRAILING = Regex("[\\s:,;\\-\\u2013\\u2014(]+$")
private val PREFILLED_KINDS = listOf(
    FieldSuggester.Kind.AMOUNT,
    FieldSuggester.Kind.CODE,
    FieldSuggester.Kind.QUANTITY,
)

/**
 * A smarter draft for a rule created from [sample], using the same app's [recent] notifications as history.
 *
 * Conditions (at most two, AND-combined): the stable part of the title when [recent] titles share a
 * digit-free word prefix with it ("starts with"), else today's [prefillConditionFrom]; plus "an amount is
 * present" when the sample carries one. Each is checked against the sample with [RuleMatcher] and dropped
 * when it would not match, so the draft always matches the notification it came from.
 *
 * Fields (at most three): the amount, code and quantity [FieldSuggester] finds (dates and times are skipped: relative words like "today" make them too noisy), named with [fieldName]
 * and kept only when extracting them from the sample really yields a value.
 *
 * Pure: no I/O. [now] only feeds the matcher.
 */
fun notificationPrefillFrom(
    sample: Notification,
    recent: List<Notification>,
    fieldName: (FieldSuggester.Kind) -> String,
    now: LocalDateTime = LocalDateTime.now(),
    newId: () -> String = { UUID.randomUUID().toString() },
): NotificationPrefill {
    val suggestions = FieldSuggester.suggest(sample.title, sample.content)
    val candidates = listOfNotNull(
        stablePrefixCondition(sample, recent, newId) ?: prefillConditionFrom(sample, newId),
        suggestions.firstOrNull { it.kind == FieldSuggester.Kind.AMOUNT }?.let { amountPresentCondition(it, newId) },
    )
    val conditions = candidates.filter { RuleMatcher.matches(sample, listOf(it), now) }
    val fields = suggestions
        .filter { it.kind in PREFILLED_KINDS }
        .sortedBy { PREFILLED_KINDS.indexOf(it.kind) }
        .map { suggestion ->
            RuleField(
                id = newId(),
                name = fieldName(suggestion.kind),
                fieldType = suggestion.fieldType,
                method = suggestion.method,
                defaultUnit = suggestion.defaultUnit,
                source = suggestion.source,
            )
        }
        .filter { extractsFrom(sample, it) }
        .take(MAX_FIELDS)
    return NotificationPrefill(conditions, fields)
}

private fun amountPresentCondition(amount: FieldSuggester.Suggestion, newId: () -> String): RuleCondition = RuleCondition.DetectedValueCondition(
    id = newId(),
    detector = ValueDetector.AMOUNT,
    source = if (amount.source == ExtractionSource.TITLE) MatchingCondition.TITLE else MatchingCondition.TEXT_CONTENT,
    comparator = ValueComparator.IS_PRESENT,
)

private fun extractsFrom(sample: Notification, field: RuleField): Boolean {
    val text = when (field.source) {
        ExtractionSource.TITLE -> sample.title
        ExtractionSource.CONTENT -> sample.content
        ExtractionSource.TITLE_AND_CONTENT -> listOfNotNull(sample.title, sample.content).joinToString("\n")
    }
    return !text.isNullOrBlank() && FieldExtractor.extract(text, field) is ExtractionResult.Success
}

/**
 * "Title starts with <stable words>" when at least [MIN_PREFIX_SUPPORT] [recent] titles share a leading run of
 * words with the sample's title that is shorter than the whole title and contains no digits (so "Payment
 * received: $12" and "Payment received: $40" yield "Payment received"). Null when there is no such prefix.
 */
private fun stablePrefixCondition(sample: Notification, recent: List<Notification>, newId: () -> String): RuleCondition? {
    val words = sample.title.orEmpty().trim().split(WHITESPACE).filter { it.isNotEmpty() }
    val others = recent.filter { it.id != sample.id }.map { it.title.orEmpty().trim().split(WHITESPACE).filter { w -> w.isNotEmpty() } }
    val stableLimit = words.indexOfFirst { word -> word.any { it.isDigit() } }.let { if (it < 0) words.size else it }
    val shared = others.map { commonWordPrefix(words, it) }
    val length = (minOf(stableLimit, words.size - 1) downTo 1).firstOrNull { len -> shared.count { it >= len } >= MIN_PREFIX_SUPPORT }
    val prefix = length?.let { words.take(it).joinToString(" ").replace(PREFIX_TRAILING, "") }
    if (prefix == null || prefix.length < MIN_PREFIX_LENGTH) return null
    return RuleCondition.ContentMatchCondition(
        id = newId(),
        condition = MatchingCondition.TITLE,
        operator = MatchingOperator.STARTS_WITH,
        values = listOf(prefix.take(PREFILL_VALUE_MAX_LENGTH).trim()),
    )
}

private fun commonWordPrefix(a: List<String>, b: List<String>): Int {
    var count = 0
    while (count < a.size && count < b.size && a[count].normalizedWord() == b[count].normalizedWord()) count++
    return count
}

private fun String.normalizedWord(): String = replace(EDGE_PUNCTUATION, "").lowercase()
