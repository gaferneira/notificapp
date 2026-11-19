package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.RuleField
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/**
 * An extracted field value with its typed readings: [number] for NUMBER/CURRENCY fields and [date]
 * for DATE fields, null when the text carries no parseable one. Built by [ExtractedValueParser].
 */
data class ExtractedValue(
    val fieldType: RuleField.FieldType,
    val text: String,
    val number: Double? = null,
    val date: LocalDate? = null,
)

/**
 * Pure parsing of extracted text into numbers and calendar days, shared by the persistence mapper
 * (typed columns) and [RuleMatcher] (conditions on extracted values) so both always agree. Dates
 * that depend on "today" (relative words, yearless dates) resolve against an explicit reference
 * day. No I/O, no Android.
 */
object ExtractedValueParser {

    private const val MAX_MONTH = 12
    private const val YEAR_BASE = 2000

    /** The typed reading of [text] extracted for [field], relative to [referenceDate]. */
    fun parse(field: RuleField, text: String, referenceDate: LocalDate, zone: ZoneId): ExtractedValue = when (field.fieldType) {
        RuleField.FieldType.NUMBER -> ExtractedValue(
            fieldType = field.fieldType,
            text = text,
            number = parseNumber(text, dotIsDecimal = dotIsDecimal(UnitResolver.resolveUnit(field, text))),
        )
        RuleField.FieldType.CURRENCY -> ExtractedValue(field.fieldType, text, number = parseNumber(text))
        RuleField.FieldType.DATE -> ExtractedValue(field.fieldType, text, date = parseDate(text, zone, referenceDate))
        else -> ExtractedValue(field.fieldType, text)
    }

    /** True when a single `.` next to [unit] is a decimal point: any measurement unit except counters. */
    fun dotIsDecimal(unit: String?): Boolean = unit != null && !UnitTable.isCountUnit(unit)

    private val NUMBER_RUN = Regex(
        """(?:(?<![\p{L}\d])([-\u2212])\p{Sc}?)?""" +
            """((?<![\d.,'\u2019])\d{1,3}(?:[ \u00A0\u202F]\d{3}(?!\d))+(?:[.,]\d+)?|\d(?:[\d.,'\u2019]*\d)?)""",
    )
    private val GROUP_SEPARATORS = Regex("""[ \u00A0\u202F'\u2019]""")
    private val ISO_DATE = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")
    private val MONTH_FIRST = Regex("""([A-Za-z]{3,10})\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(\d{4}))?""", RegexOption.IGNORE_CASE)
    private val DAY_FIRST = Regex("""(\d{1,2})(?:st|nd|rd|th)?(?:\s+de)?\s+([A-Za-z]{3,10})\.?(?:,?(?:\s+de)?\s+(\d{4}))?""", RegexOption.IGNORE_CASE)
    private val NUMERIC_DATE = Regex("""(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}|\d{2})""")

    /**
     * Attempt to extract a numeric value from a NUMBER/CURRENCY string, locale-tolerantly.
     *
     * Handles both separator conventions so the expense-tracking use case works on real bank
     * notifications: US/UK `"$1,234.56"` and European/Spanish `"1.234,56 EUR"` both yield
     * `1234.56`, and `"153,50 kr"` yields `153.5`. A minus sign directly before the number
     * (`"-12.50"`) makes it negative. Returns null when there is no parseable number.
     *
     * Disambiguation heuristic within the first number run:
     * - Both `.` and `,` present: the one that appears *last* is the decimal separator (thousands
     *   separators always precede the decimal); the other groups thousands and is removed.
     * - Only one separator type, appearing more than once (`"1.234.567"`): thousands grouping.
     * - Only one separator, appearing once: a decimal point, unless it leaves exactly 3 trailing
     *   digits (`"1,234"` → 1234), which reads as thousands grouping — the standard convention for
     *   currency, where 3-decimal amounts are vanishingly rare.
     * - With [dotIsDecimal] (NUMBER fields carrying a non-count unit such as km, kg, L, °C), a lone
     *   `.` is always the decimal point: `"12.345 km"` → 12.345. A lone `,` keeps the heuristic.
     */
    fun parseNumber(value: String, dotIsDecimal: Boolean = false): Double? {
        // First contiguous run of digits and separators, e.g. "1.234,56" out of "€1.234,56 EUR".
        // The run never captures a trailing separator, so it always ends on a digit. A leading
        // minus (optionally before a currency symbol) counts only when it is not glued to a preceding letter/digit (e.g. "2024-01").
        val match = NUMBER_RUN.find(value) ?: return null
        val run = match.groupValues[2].replace(GROUP_SEPARATORS, "")
        val isSingleDot = run.count { it == '.' } == 1 && ',' !in run
        val normalized = if (dotIsDecimal && isSingleDot) run else normalizeSeparators(run)
        val magnitude = normalized.toDoubleOrNull()
        return if (match.groupValues[1].isNotEmpty()) magnitude?.unaryMinus() else magnitude
    }

    /**
     * Parse [value] into a calendar day, or null when it is not a recognized, unambiguous date.
     * An epoch-millis input is read as a calendar day in [zone]; every other format carries its own
     * calendar day and ignores [zone]. Never throws.
     *
     * Accepts an epoch-millis long, ISO `yyyy-MM-dd`, English month-name formats ("Jan 12, 2024",
     * "12 January 2024", "Jan 12th, 2024") and numeric `d/m/y` with `/ - .` separators — the latter
     * only when one of the first two parts exceeds 12 (otherwise day/month order is ambiguous).
     * Two-digit years map to 2000+yy.
     */
    fun parseDate(value: String, zone: ZoneId, referenceDate: LocalDate): LocalDate? {
        val text = value.trim()
        return text.toLongOrNull()?.let { millis ->
            runCatching { Instant.ofEpochMilli(millis).atZone(zone).toLocalDate() }.getOrNull()
        } ?: parseLocalDate(text, referenceDate)
    }

    private fun parseLocalDate(text: String, referenceDate: LocalDate): LocalDate? = runCatching {
        resolveRelativeDate(text, referenceDate)?.let { return@runCatching it }
        ISO_DATE.matchEntire(text)?.let { m ->
            return@runCatching LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        MONTH_FIRST.matchEntire(text)?.let { m ->
            val month = monthOf(m.groupValues[1]) ?: return@runCatching null
            return@runCatching resolveDate(m.groupValues[3], month, m.groupValues[2].toInt(), referenceDate)
        }
        DAY_FIRST.matchEntire(text)?.let { m ->
            val month = monthOf(m.groupValues[2]) ?: return@runCatching null
            return@runCatching resolveDate(m.groupValues[3], month, m.groupValues[1].toInt(), referenceDate)
        }
        NUMERIC_DATE.matchEntire(text)?.let { m ->
            val first = m.groupValues[1].toInt()
            val second = m.groupValues[2].toInt()
            val year = expandYear(m.groupValues[3])
            return@runCatching when {
                first > MAX_MONTH && second <= MAX_MONTH -> LocalDate.of(year, second, first)
                second > MAX_MONTH && first <= MAX_MONTH -> LocalDate.of(year, first, second)
                else -> null // ambiguous (both <= 12) or impossible (both > 12)
            }
        }
        null
    }.getOrNull()

    /** A relative day word ("tomorrow", "ayer", "viernes") placed relative to [referenceDate], or null. */
    private fun resolveRelativeDate(text: String, referenceDate: LocalDate): LocalDate? {
        val word = text.lowercase().replace(WHITESPACE, " ")
        RELATIVE_DAY_OFFSETS[word]?.let { return referenceDate.plusDays(it) }
        return WEEKDAYS[word]?.let { referenceDate.with(TemporalAdjusters.nextOrSame(it)) }
    }

    private fun expandYear(raw: String): Int = raw.toInt().let { if (raw.length <= 2) YEAR_BASE + it else it }

    /** A date with an explicit [yearText], or a yearless one placed in the year closest to [referenceDate]. */
    private fun resolveDate(yearText: String, month: Int, day: Int, referenceDate: LocalDate): LocalDate? = if (yearText.isNotEmpty()) {
        LocalDate.of(expandYear(yearText), month, day)
    } else {
        (referenceDate.year - 1..referenceDate.year + 1)
            .mapNotNull { year -> runCatching { LocalDate.of(year, month, day) }.getOrNull() }
            .minByOrNull { abs(ChronoUnit.DAYS.between(referenceDate, it)) }
    }

    private fun monthOf(name: String): Int? = MONTHS[name.lowercase()]

    private val WHITESPACE = Regex("""\s+""")

    private val RELATIVE_DAY_OFFSETS: Map<String, Long> = mapOf(
        "today" to 0L, "tonight" to 0L, "hoy" to 0L,
        "tomorrow" to 1L, "ma\u00F1ana" to 1L, "manana" to 1L,
        "yesterday" to -1L, "ayer" to -1L,
        "pasado ma\u00F1ana" to 2L, "pasado manana" to 2L,
    )

    private val WEEKDAYS: Map<String, DayOfWeek> = buildMap {
        listOf(
            "monday|lunes",
            "tuesday|martes",
            "wednesday|mi\u00E9rcoles|miercoles",
            "thursday|jueves",
            "friday|viernes",
            "saturday|s\u00E1bado|sabado",
            "sunday|domingo",
        ).forEachIndexed { index, names -> names.split('|').forEach { put(it, DayOfWeek.of(index + 1)) } }
    }

    private val MONTHS: Map<String, Int> = buildMap {
        listOf(
            "january|jan|enero|ene", "february|feb|febrero", "march|mar|marzo", "april|apr|abril|abr",
            "may|mayo", "june|jun|junio", "july|jul|julio", "august|aug|agosto|ago",
            "september|sept|sep|septiembre|setiembre", "october|oct|octubre", "november|nov|noviembre",
            "december|dec|diciembre|dic",
        ).forEachIndexed { index, names -> names.split('|').forEach { put(it, index + 1) } }
    }

    /**
     * Collapse locale-specific thousands/decimal separators in [numberRun] into a plain
     * `.`-decimal string parseable by [String.toDoubleOrNull]. See [parseNumber] for the
     * heuristic.
     */
    private fun normalizeSeparators(numberRun: String): String {
        val lastDot = numberRun.lastIndexOf('.')
        val lastComma = numberRun.lastIndexOf(',')
        return when {
            lastDot >= 0 && lastComma >= 0 -> {
                val decimalSep = if (lastDot > lastComma) '.' else ','
                val thousandsSep = if (decimalSep == '.') ',' else '.'
                numberRun.replace(thousandsSep.toString(), "").replace(decimalSep, '.')
            }
            lastComma >= 0 -> disambiguateSingleSeparator(numberRun, ',')
            lastDot >= 0 -> disambiguateSingleSeparator(numberRun, '.')
            else -> numberRun
        }
    }

    private fun disambiguateSingleSeparator(numberRun: String, separator: Char): String {
        val occurrences = numberRun.count { it == separator }
        // A repeated single separator can only be thousands grouping ("1.234.567").
        if (occurrences > 1) return numberRun.replace(separator.toString(), "")
        val digitsAfter = numberRun.substringAfterLast(separator).length
        return if (digitsAfter == 3) {
            numberRun.replace(separator.toString(), "")
        } else {
            numberRun.replace(separator, '.')
        }
    }
}
