package dev.gaferneira.notificapp.features.insights.ui

import dev.gaferneira.notificapp.core.designsystem.component.BarChartEntry
import dev.gaferneira.notificapp.core.ui.text.integerFormat
import dev.gaferneira.notificapp.domain.model.InsightsPeriod
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.TrendPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

private const val MONEY_FRACTION_DIGITS = 2

/** Number formats for field sums with the locale's grouping; currency fields always show 2 decimals. */
internal class FieldSumFormats(private val locale: Locale) {
    private val number = decimalFormat(locale, minFractionDigits = 0)
    private val currency = decimalFormat(locale, minFractionDigits = MONEY_FRACTION_DIGITS)

    /**
     * Formats [sum] for [fieldType] and [unit]: a valid ISO 4217 currency code renders with the locale's
     * currency format (e.g. "SEK 1,450.00"); any other unit is appended as text ("540 min"); no unit
     * keeps the plain number.
     */
    fun format(sum: Double, fieldType: RuleField.FieldType, unit: String? = null): String {
        val currencyCode = unit?.takeIf { fieldType == RuleField.FieldType.CURRENCY }
        val iso = currencyCode?.let { runCatching { Currency.getInstance(it) }.getOrNull() }
        return when {
            iso != null -> NumberFormat.getCurrencyInstance(locale).apply { currency = iso }.format(sum)
            unit != null -> "${(if (fieldType == RuleField.FieldType.CURRENCY) currency else number).format(sum)} $unit"
            else -> (if (fieldType == RuleField.FieldType.CURRENCY) currency else number).format(sum)
        }
    }

    private fun decimalFormat(locale: Locale, minFractionDigits: Int): NumberFormat = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = MONEY_FRACTION_DIGITS
        minimumFractionDigits = minFractionDigits
    }
}

/** Periods this short label bars with weekday names; longer ones use the day of the month. */
private const val WEEKDAY_LABEL_MAX_DAYS = 7

/** Epoch day of a Material date picker selection, which reports the selected day as UTC midnight millis. */
internal fun pickerMillisToEpochDay(utcMillis: Long): Long = Math.floorDiv(utcMillis, MILLIS_PER_DAY)

/** UTC midnight millis of [epochDay], the form the Material date picker takes and returns. */
internal fun epochDayToPickerMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000

/** Localized short range label of a custom period, e.g. "1/5/26 - 1/12/26"; a single day shows one date. */
internal fun InsightsPeriod.Custom.rangeLabel(locale: Locale): String {
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
    val start = LocalDate.ofEpochDay(startEpochDay).format(format)
    val end = LocalDate.ofEpochDay(endEpochDay).format(format)
    return if (startEpochDay == endEpochDay) start else "$start \u2013 $end"
}

/** Chart-ready data derived from a trend series. */
internal data class TrendChart(
    val entries: ImmutableList<BarChartEntry>,
    val total: Int,
    /** Mean count per day over every day of the trend (zero days included); 0 for an empty trend. */
    val average: Double,
    val peakCount: Int,
    /** Human-readable day of the highest bar, or null when every day is zero. */
    val peakDayLabel: String?,
)

/**
 * Maps [trend] to bar entries: localized short weekday labels for a 7-day period, day of month for
 * 30 days. Unparseable dates fall back to the raw string so a bad row never crashes the screen.
 */
internal fun buildTrendChart(trend: List<TrendPoint>, period: InsightsPeriod, locale: Locale): TrendChart {
    val parsed = trend.map { it to runCatching { LocalDate.parse(it.date) }.getOrNull() }
    val entries = parsed.map { (point, date) ->
        val label = when {
            date == null -> point.date
            period.dayCount <= WEEKDAY_LABEL_MAX_DAYS -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            else -> date.dayOfMonth.toString()
        }
        val description = date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)) ?: point.date
        BarChartEntry(label = label, value = point.count, description = description)
    }.toImmutableList()
    val peak = parsed.maxByOrNull { it.first.count }?.takeIf { it.first.count > 0 }
    val peakLabel = peak?.let { (point, date) ->
        when {
            date == null -> point.date
            period.dayCount <= WEEKDAY_LABEL_MAX_DAYS -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
        }
    }
    return TrendChart(
        entries = entries,
        total = trend.sumOf { it.count },
        average = if (trend.isEmpty()) 0.0 else trend.sumOf { it.count }.toDouble() / trend.size,
        peakCount = peak?.first?.count ?: 0,
        peakDayLabel = peakLabel,
    )
}

private val COMPACT_UNITS = listOf(1_000_000_000L to "B", 1_000_000L to "M", 1_000L to "k")

/**
 * A short figure for tight spaces: 1,234 -> "1.2k", 12,543 -> "12.5k", 1,200,000 -> "1.2M". Values
 * under 1,000 keep the locale's plain format. The fraction is truncated, never rounded up, so a
 * count is not overstated ("12,999" is "12.9k"); a trailing ".0" is dropped. The unit letters are
 * not localized. Pair it with the full value as the accessibility description.
 */
internal fun formatCompactCount(count: Int, locale: Locale): String {
    val magnitude = abs(count.toLong())
    val (divisor, suffix) = COMPACT_UNITS.firstOrNull { magnitude >= it.first } ?: return integerFormat(locale).format(count)
    val format = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = 1
        minimumFractionDigits = 0
        roundingMode = RoundingMode.DOWN
    }
    // BigDecimal keeps the division exact: 2,900 / 1,000 as a Double would truncate to "2.8".
    return format.format(BigDecimal.valueOf(count.toLong()).divide(BigDecimal.valueOf(divisor))) + suffix
}
