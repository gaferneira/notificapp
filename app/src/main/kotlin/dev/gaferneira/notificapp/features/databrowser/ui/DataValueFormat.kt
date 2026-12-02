package dev.gaferneira.notificapp.features.databrowser.ui

import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.features.databrowser.contract.metricValue
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val MONEY_FRACTION_DIGITS = 2
private const val NUMBER_MAX_FRACTION_DIGITS = 6

/**
 * Display text for a row's extracted value, or null when the row holds no value. Currency prefers the
 * original text (keeps the unit the user saw) and otherwise uses locale grouping with 2 decimals; numbers
 * use the locale's grouping, dates use an absolute localized date (never the relative notification time,
 * which would show "12:00 AM" for today); anything else falls back to the stored text.
 */
internal fun formatDataValue(row: DataBrowserRow, locale: Locale): String? = formatDataValue(row.fieldType, row.valueText, row.valueNumber, row.valueDate, locale)

/** [formatDataValue] for one value of a [DataRecord]. */
internal fun formatDataValue(field: DataRecordField, locale: Locale): String? = formatDataValue(field.type, field.valueText, field.valueNumber, field.valueDate, locale)

private fun formatDataValue(
    type: RuleField.FieldType,
    text: String?,
    number: Double?,
    date: LocalDate?,
    locale: Locale,
): String? = when {
    type == RuleField.FieldType.CURRENCY && !text.isNullOrBlank() -> text
    number != null && type == RuleField.FieldType.CURRENCY -> {
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = MONEY_FRACTION_DIGITS
            maximumFractionDigits = MONEY_FRACTION_DIGITS
        }.format(number)
    }
    number != null && type == RuleField.FieldType.NUMBER -> {
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = NUMBER_MAX_FRACTION_DIGITS }.format(number)
    }
    date != null -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)
    else -> text ?: number?.let { NumberFormat.getNumberInstance(locale).format(it) }
}

private const val TOTAL_FRACTION_DIGITS = 2

/**
 * Locale-formatted aggregate (sum or average) with its unit as written: grouped digits, 2 decimals for
 * currency (at most 2 for plain numbers), then the ISO 4217 code or free-form unit, e.g. `1,240.50 SEK`.
 */
internal fun formatTotalAmount(value: Double, type: RuleField.FieldType, unit: String?, locale: Locale): String {
    val number = NumberFormat.getNumberInstance(locale).apply {
        if (type == RuleField.FieldType.CURRENCY) minimumFractionDigits = TOTAL_FRACTION_DIGITS
        maximumFractionDigits = TOTAL_FRACTION_DIGITS
    }.format(value)
    return if (unit.isNullOrBlank()) number else "$number $unit"
}

/**
 * Locale-formatted [metric] of [total]: a count is a plain grouped integer, every other numeric metric
 * is formatted like a total ([formatTotalAmount]) with the group's unit, unless [withUnit] is off
 * (the tile already names the unit).
 */
internal fun formatSummaryMetric(total: DataTotal, metric: DataSummaryMetric, locale: Locale, withUnit: Boolean = true): String = if (metric == DataSummaryMetric.COUNT) {
    NumberFormat.getIntegerInstance(locale).format(total.count)
} else {
    formatTotalAmount(total.metricValue(metric), total.type, total.unit.takeIf { withUnit }, locale)
}
