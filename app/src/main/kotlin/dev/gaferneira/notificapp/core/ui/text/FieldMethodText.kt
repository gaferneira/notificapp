package dev.gaferneira.notificapp.core.ui.text

import androidx.compose.runtime.Composable
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod

/**
 * One-line, localized summary of how a field is extracted, e.g. "Smart amount · 2nd" or
 * "Contains: declined, rejected · from Title". Returned as parts so the caller joins them
 * (see [summary]); the mapping itself is pure and unit-testable.
 */
internal fun RuleField.summaryParts(): List<UiText> = buildList {
    add(method.summaryText())
    occurrenceText(method)?.let { add(it) }
    when (source) {
        ExtractionSource.CONTENT -> Unit
        ExtractionSource.TITLE -> add(UiText.StringResource(R.string.field_summary_from_title))
        ExtractionSource.TITLE_AND_CONTENT -> add(UiText.StringResource(R.string.field_summary_from_title_and_content))
    }
}

/** The summary parts joined with " · ". */
@Composable
internal fun RuleField.summary(): String = summaryParts().map { it.asString() }.joinToString(" · ")

private fun ExtractionMethod.summaryText(): UiText = when (this) {
    is ExtractionMethod.TextBetweenAnchors -> UiText.StringResource(R.string.field_summary_between, arrayOf(startAnchor, endAnchor))
    is ExtractionMethod.RegexPattern -> UiText.StringResource(R.string.field_summary_regex)
    is ExtractionMethod.TextAfterKeyword -> UiText.StringResource(R.string.field_summary_after, arrayOf(keyword))
    is ExtractionMethod.TextBeforeKeyword -> UiText.StringResource(R.string.field_summary_before, arrayOf(keyword))
    is ExtractionMethod.LineExtraction -> UiText.StringResource(R.string.field_summary_line, arrayOf(lineNumber))
    is ExtractionMethod.SplitByDelimiter -> UiText.StringResource(R.string.field_summary_split, arrayOf(takeIndex + 1, delimiter))
    is ExtractionMethod.ContainsText -> UiText.StringResource(
        R.string.field_summary_contains,
        arrayOf(terms.filter { it.isNotBlank() }.joinToString(", ")),
    )
    is ExtractionMethod.SmartAmountDetection -> UiText.StringResource(R.string.field_summary_smart_amount)
    is ExtractionMethod.SmartDateDetection -> UiText.StringResource(R.string.field_summary_smart_date)
    is ExtractionMethod.SmartNumberDetection -> UiText.StringResource(R.string.field_summary_smart_number)
    is ExtractionMethod.SmartTimeDetection -> UiText.StringResource(R.string.field_summary_smart_time)
    ExtractionMethod.SmartCodeDetection -> UiText.StringResource(R.string.field_summary_smart_code)
}

private fun occurrenceText(method: ExtractionMethod): UiText? {
    val occurrence = when (method) {
        is ExtractionMethod.SmartAmountDetection -> method.occurrence
        is ExtractionMethod.SmartDateDetection -> method.occurrence
        is ExtractionMethod.SmartNumberDetection -> method.occurrence
        is ExtractionMethod.SmartTimeDetection -> method.occurrence
        else -> null
    }
    return when (occurrence) {
        null -> null
        1 -> UiText.StringResource(R.string.occurrence_first)
        2 -> UiText.StringResource(R.string.occurrence_second)
        3 -> UiText.StringResource(R.string.occurrence_third)
        -1 -> UiText.StringResource(R.string.occurrence_last)
        else -> UiText.StringResource(R.string.field_summary_occurrence_nth, arrayOf(occurrence))
    }
}
