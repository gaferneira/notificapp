package dev.gaferneira.notificapp.core.ui.text

import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.extraction.ExtractionFailureReason
import dev.gaferneira.notificapp.core.ui.UiText

/** Localized, user-facing explanation of an extraction failure (the engine's [ExtractionFailureReason.message] is English, for logs). */
fun ExtractionFailureReason.toUiText(): UiText = anchorText() ?: regexText() ?: positionText() ?: detectionText() ?: UiText.StringResource(R.string.extraction_failure_unexpected)

private fun ExtractionFailureReason.anchorText(): UiText? = when (this) {
    ExtractionFailureReason.StartAnchorEmpty -> UiText.StringResource(R.string.extraction_failure_start_anchor_empty)
    ExtractionFailureReason.EndAnchorEmpty -> UiText.StringResource(R.string.extraction_failure_end_anchor_empty)
    is ExtractionFailureReason.StartAnchorNotFound -> UiText.StringResource(R.string.extraction_failure_start_anchor_not_found, arrayOf(anchor))
    is ExtractionFailureReason.EndAnchorNotFound -> UiText.StringResource(R.string.extraction_failure_end_anchor_not_found, arrayOf(anchor))
    ExtractionFailureReason.TermsEmpty -> UiText.StringResource(R.string.extraction_failure_terms_empty)
    ExtractionFailureReason.KeywordEmpty -> UiText.StringResource(R.string.extraction_failure_keyword_empty)
    ExtractionFailureReason.MaxLengthInvalid -> UiText.StringResource(R.string.extraction_failure_max_length_invalid)
    is ExtractionFailureReason.KeywordNotFound -> UiText.StringResource(R.string.extraction_failure_keyword_not_found, arrayOf(keyword))
    else -> null
}

private fun ExtractionFailureReason.regexText(): UiText? = when (this) {
    is ExtractionFailureReason.InvalidRegex -> UiText.StringResource(R.string.extraction_failure_invalid_regex, arrayOf(description))
    ExtractionFailureReason.UnsupportedRegex -> UiText.StringResource(R.string.extraction_failure_unsupported_regex)
    ExtractionFailureReason.PatternTooComplex -> UiText.StringResource(R.string.extraction_failure_pattern_too_complex)
    is ExtractionFailureReason.CaptureGroupMissing -> UiText.StringResource(R.string.extraction_failure_capture_group_missing, arrayOf(group))
    ExtractionFailureReason.PatternNoMatch -> UiText.StringResource(R.string.extraction_failure_pattern_no_match)
    is ExtractionFailureReason.CaptureGroupEmpty -> UiText.StringResource(R.string.extraction_failure_capture_group_empty, arrayOf(group))
    else -> null
}

private fun ExtractionFailureReason.positionText(): UiText? = when (this) {
    ExtractionFailureReason.LineNumberInvalid -> UiText.StringResource(R.string.extraction_failure_line_number_invalid)
    is ExtractionFailureReason.LineNotFound -> UiText.PluralResource(R.plurals.extraction_failure_line_not_found, lineCount, arrayOf(line, lineCount))
    ExtractionFailureReason.DelimiterEmpty -> UiText.StringResource(R.string.extraction_failure_delimiter_empty)
    is ExtractionFailureReason.PartOutOfRange -> UiText.PluralResource(
        R.plurals.extraction_failure_part_out_of_range,
        partCount,
        arrayOf(index + 1, partCount),
    )
    is ExtractionFailureReason.OccurrenceNotFound -> UiText.PluralResource(
        R.plurals.extraction_failure_occurrence_not_found,
        candidateCount,
        arrayOf(occurrence, candidateCount),
    )
    else -> null
}

private fun ExtractionFailureReason.detectionText(): UiText? = when (this) {
    ExtractionFailureReason.NoAmount -> UiText.StringResource(R.string.extraction_failure_no_amount)
    ExtractionFailureReason.NoDate -> UiText.StringResource(R.string.extraction_failure_no_date)
    ExtractionFailureReason.NoTime -> UiText.StringResource(R.string.extraction_failure_no_time)
    ExtractionFailureReason.NoNumber -> UiText.StringResource(R.string.extraction_failure_no_number)
    ExtractionFailureReason.NoCode -> UiText.StringResource(R.string.extraction_failure_no_code)
    ExtractionFailureReason.EmptyValue -> UiText.StringResource(R.string.extraction_failure_empty_value)
    is ExtractionFailureReason.NotANumber -> UiText.StringResource(R.string.extraction_failure_not_a_number, arrayOf(value))
    is ExtractionFailureReason.Unexpected -> UiText.StringResource(R.string.extraction_failure_unexpected)
    else -> null
}
