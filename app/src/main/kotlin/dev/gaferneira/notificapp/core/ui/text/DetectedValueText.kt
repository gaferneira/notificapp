package dev.gaferneira.notificapp.core.ui.text

import androidx.compose.runtime.Composable
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector

/**
 * One-line, localized summary of a detected value condition: `Amount > 500 EUR`, `Has an amount`,
 * `Number ≥ 90 %`, `Last amount < 20`, negated `Amount not > 500`, with a `(in title)` hint when it
 * does not search title and content. Returned as parts so the caller joins them with spaces; the
 * mapping itself is pure and unit-testable.
 */
internal fun RuleCondition.DetectedValueCondition.summaryParts(): List<UiText> = buildList {
    if (comparator == ValueComparator.IS_PRESENT) {
        add(UiText.StringResource(hasText(detector, negate)))
    } else {
        add(nameText())
        if (negate) add(UiText.StringResource(R.string.condition_detected_not))
        comparator.symbolRes()?.let { add(UiText.StringResource(it)) }
        add(UiText.DynamicString(operandText()))
    }
    when (source) {
        MatchingCondition.TITLE -> add(UiText.StringResource(R.string.condition_detected_in_title))
        MatchingCondition.TEXT_CONTENT -> add(UiText.StringResource(R.string.condition_detected_in_content))
        else -> Unit
    }
}

/** The summary parts joined with spaces. */
@Composable
internal fun RuleCondition.DetectedValueCondition.summary(): String = summaryParts().map { it.asString() }.joinToString(" ")

/** `500 EUR`, `90 %` or just the number when no unit filter is set. */
private fun RuleCondition.DetectedValueCondition.operandText(): String = listOfNotNull(value.trim(), unit?.trim()?.takeIf { it.isNotEmpty() }).joinToString(" ")

private fun hasText(detector: ValueDetector, negate: Boolean): Int = when (detector) {
    ValueDetector.AMOUNT -> if (negate) R.string.condition_detected_has_no_amount else R.string.condition_detected_has_amount
    ValueDetector.NUMBER -> if (negate) R.string.condition_detected_has_no_number else R.string.condition_detected_has_number
}

/** `Amount`, or with an occurrence `1st amount`, `Last amount`, `Amount #4`; Auto has no prefix. */
private fun RuleCondition.DetectedValueCondition.nameText(): UiText {
    val amount = detector == ValueDetector.AMOUNT
    val id = when (occurrence) {
        null -> if (amount) R.string.condition_detected_amount else R.string.condition_detected_number
        1 -> if (amount) R.string.condition_detected_amount_first else R.string.condition_detected_number_first
        2 -> if (amount) R.string.condition_detected_amount_second else R.string.condition_detected_number_second
        3 -> if (amount) R.string.condition_detected_amount_third else R.string.condition_detected_number_third
        -1 -> if (amount) R.string.condition_detected_amount_last else R.string.condition_detected_number_last
        else -> return UiText.StringResource(
            if (amount) R.string.condition_detected_amount_nth else R.string.condition_detected_number_nth,
            arrayOf(occurrence),
        )
    }
    return UiText.StringResource(id)
}

/** The symbol of a numeric comparator (`>`, `≥`, `<`, `≤`, `=`), or null for the others. */
internal fun ValueComparator.symbolRes(): Int? = when (this) {
    ValueComparator.GREATER_THAN -> R.string.condition_symbol_gt
    ValueComparator.GREATER_OR_EQUAL -> R.string.condition_symbol_gte
    ValueComparator.LESS_THAN -> R.string.condition_symbol_lt
    ValueComparator.LESS_OR_EQUAL -> R.string.condition_symbol_lte
    ValueComparator.EQUALS -> R.string.condition_symbol_eq
    else -> null
}
