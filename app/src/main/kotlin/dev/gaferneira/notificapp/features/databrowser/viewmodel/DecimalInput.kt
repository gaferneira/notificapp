package dev.gaferneira.notificapp.features.databrowser.viewmodel

import java.text.NumberFormat
import java.util.Locale

private const val MAX_INPUT_FRACTION_DIGITS = 6

/** Result of parsing a user-typed decimal. */
sealed interface DecimalInput {
    /** Nothing typed: no bound. */
    data object Blank : DecimalInput

    data class Valid(val value: Double) : DecimalInput

    /** Typed text that is not a single finite number in the locale's notation. */
    data object Invalid : DecimalInput
}

/** Optional sign, digits with at most one `.` or `,` decimal separator (`12`, `12.5`, `12,5`, `,5`, `12.`). */
private val DECIMAL_PATTERN = Regex("""[+-]?(\d+([.,]\d*)?|[.,]\d+)""")

/**
 * Parses [text] as a plain decimal. Both `.` and `,` are accepted as THE decimal separator, whatever
 * the locale: decimal keyboards often offer only one of them, and a locale-aware parser would read the
 * other as digit grouping (in `es`, `12.5` silently became 125). Grouping is therefore never accepted:
 * `1,234.5` is [DecimalInput.Invalid]; a lone `1,234` means 1.234.
 */
fun parseDecimalInput(text: String): DecimalInput {
    val trimmed = text.trim()
    val value = trimmed.takeIf { DECIMAL_PATTERN.matches(it) }?.replace(',', '.')?.toDoubleOrNull()
    return when {
        trimmed.isEmpty() -> DecimalInput.Blank
        value == null || !value.isFinite() -> DecimalInput.Invalid
        else -> DecimalInput.Valid(value)
    }
}

/** Text to show in an input for [value] in [locale]'s notation, without digit grouping. */
fun formatDecimalInput(value: Double, locale: Locale): String = NumberFormat.getNumberInstance(locale).apply {
    isGroupingUsed = false
    maximumFractionDigits = MAX_INPUT_FRACTION_DIGITS
}.format(value)
