package dev.gaferneira.notificapp.core.extraction

import com.google.re2j.Matcher
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod

/**
 * Pure Kotlin extraction engine for extracting fields from notification text.
 * No Android dependencies - fully unit testable.
 */
object FieldExtractor {

    internal const val CURRENCY_CODES = "USD|EUR|GBP|JPY|SEK|NOK|DKK|CHF|CAD|AUD|MXN|BRL|CLP|COP|ARS|PEN|INR|CNY|" +
        "PLN|CZK|HUF|RON|TRY|ZAR|NZD|SGD|HKD|KRW|RUB|ILS|PHP|THB|IDR|MYR|AED|SAR|UYU|PYG|BOB|NGN|KES|EGP|VND|TWD"

    /** Currency symbol, or an ISO code / "kr" that is not embedded in a longer word. */
    internal const val CURRENCY_MARKER =
        """(?:R\$|(?<!\p{L})S/|[\$€£¥₹₩₽₺₪₱฿]|(?<!\p{L})(?:$CURRENCY_CODES|kr|zł|Kč|Rs\.?)(?!\p{L}))"""

    /** A number that starts and ends with a digit, with optional thousands separators and decimals. */
    private const val AMOUNT_NUMBER =
        """\d{1,3}(?:[.,'\u2019 \u00A0\u202F]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?"""

    /** Group 1 is the prefix currency marker, group 2 the suffix marker (both optional). */
    private val SMART_AMOUNT_REGEX: Regex = (
        """(?:(?<![\p{L}\d])[-\u2212])?(?:($CURRENCY_MARKER)[ \u00A0]*[-\u2212]?)?(?:$AMOUNT_NUMBER)(?!\d)""" +
            """(?:[ \u00A0]*($CURRENCY_MARKER))?"""
        ).toRegex()

    private const val BALANCE_LOOKBEHIND = 25

    /** Words that mark an amount as an account balance or limit rather than a transaction. */
    private val BALANCE_KEYWORD = (
        """(?<!\p{L})(?:balance|available|avail\.?\s+bal\.?|limit|saldo|disponible|l[i\u00ED]mite)(?!\p{L})"""
        ).toRegex(RegexOption.IGNORE_CASE)

    private const val MONTH_WORDS =
        "january|february|march|april|june|july|august|september|october|november|december|" +
            "enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre|" +
            "jan|feb|mar|apr|jun|jul|aug|sept|sep|oct|nov|dec|ene|abr|ago|dic"

    /** Month names with `may` accepted only in its explicit full form (the English verb "may" is common). */
    private const val MONTH_NAMES = "(?:$MONTH_WORDS|may)(?!\\p{L})"

    /** Same, but the English "may" must be capitalized; used where no year disambiguates the match. */
    private const val STRICT_MONTH_NAMES = "(?:$MONTH_WORDS|(?-i:May|MAY))(?!\\p{L})"
    private const val YEAR = """(\d{4}|\d{2})(?!\d)"""
    private const val ORDINAL = "(?:st|nd|rd|th)?"
    private const val DE = """(?:\s+de)?"""

    /** Day not glued to a longer number, time, percentage or currency. */
    private const val YEARLESS_DAY_END = """(?![\d:%]|[.,]\d|\s*\p{Sc}|\p{L})"""

    private class DatePattern(val regex: Regex, val isValid: (MatchResult) -> Boolean)

    private val SMART_DATE_PATTERNS: List<DatePattern> = listOf(
        // DD/MM/YYYY or MM/DD/YYYY
        DatePattern("""(?<!\d)(\d{1,2})/(\d{1,2})/$YEAR""".toRegex(), ::isPlausibleDayMonth),
        // DD-MM-YYYY or MM-DD-YYYY
        DatePattern("""(?<!\d)(\d{1,2})-(\d{1,2})-$YEAR""".toRegex(), ::isPlausibleDayMonth),
        // DD.MM.YYYY (European)
        DatePattern("""(?<![\d.])(\d{1,2})\.(\d{1,2})\.(\d{4}|\d{2})(?!\d|\.\d)""".toRegex(), ::isPlausibleDayMonth),
        // YYYY-MM-DD
        DatePattern("""(?<!\d)(\d{4})-(\d{2})-(\d{2})(?!\d)""".toRegex()) { isMonthDay(it, monthGroup = 2, dayGroup = 3) },
        // 12 Jan 2024, 12th January 2024, 12 de marzo de 2025
        DatePattern(
            """(?<!\d)(\d{1,2})$ORDINAL$DE\s+$MONTH_NAMES\.?$DE\s+(\d{4})(?!\d)""".toRegex(RegexOption.IGNORE_CASE),
        ) { isDay(it.groupValues[1]) },
        // Jan 12, 2024, January 12th 2024, marzo 12, 2025
        DatePattern(
            """(?<!\p{L})$MONTH_NAMES\.?\s+(\d{1,2})$ORDINAL,?\s+(\d{4})(?!\d)""".toRegex(RegexOption.IGNORE_CASE),
        ) { isDay(it.groupValues[1]) },
        // Yearless: 18 Nov, 12 de marzo
        DatePattern(
            """(?<![\d.,:/-])(\d{1,2})$ORDINAL$DE\s+$STRICT_MONTH_NAMES(?!\.?\d)""".toRegex(RegexOption.IGNORE_CASE),
        ) { isDay(it.groupValues[1]) },
        // Yearless: Nov 18, Mar 14th
        DatePattern(
            """(?<!\p{L})$STRICT_MONTH_NAMES\.?\s+(\d{1,2})$ORDINAL$YEARLESS_DAY_END""".toRegex(RegexOption.IGNORE_CASE),
        ) { isDay(it.groupValues[1]) },
    )

    private const val WEEKDAY_WORDS = "monday|tuesday|wednesday|thursday|friday|saturday|sunday|" +
        "lunes|martes|mi[e\u00E9]rcoles|jueves|viernes|s[a\u00E1]bado|domingo"

    /**
     * Relative day words. "mañana" is skipped right after "la"/"esta" (the noun "morning", as in
     * "a las 9 de la mañana").
     */
    private val RELATIVE_DATE_REGEX = (
        """(?<!\p{L})(?:pasado\s+ma[\u00F1n]ana|today|tonight|tomorrow|yesterday|hoy|ayer|""" +
            """(?<!\bla\s)(?<!\besta\s)ma[\u00F1n]ana|$WEEKDAY_WORDS)(?!\p{L})(?!['\u2019]s(?!\p{L}))"""
        ).toRegex(RegexOption.IGNORE_CASE)

    private val NUMERIC_FIELD_TYPES = setOf(RuleField.FieldType.NUMBER, RuleField.FieldType.CURRENCY)

    private val MASK_SEPARATORS = setOf('/', ':', '*')

    /** A card-number mask ("****", "\u2022\u2022\u2022\u2022", "xxxx") followed by an optional space right before a number. */
    private val MASK_BEFORE = Regex("""(?:[*\u2022]+|[xX]{2,})[  ]?\z""")

    /**
     * Extract a field value from the given text using the field's extraction method.
     * A [ExtractionResult.Success] always carries a non-blank value (and, for numeric field
     * types, at least one digit); anything else is reported as a [ExtractionResult.Failure].
     *
     * @param text The source text to extract from
     * @param field The extraction field configuration
     * @return ExtractionResult containing the extracted value or failure reason
     */
    fun extract(text: String, field: RuleField): ExtractionResult = try {
        validate(dispatch(text, field.method), field)
    } catch (e: Exception) {
        ExtractionResult.Failure(ExtractionFailureReason.Unexpected(e.message))
    }

    private fun dispatch(text: String, method: ExtractionMethod): ExtractionResult = when (method) {
        is ExtractionMethod.TextBetweenAnchors -> extractTextBetweenAnchors(text, method)
        is ExtractionMethod.RegexPattern -> extractWithRegex(text, method)
        is ExtractionMethod.TextAfterKeyword -> extractTextAfterKeyword(text, method)
        is ExtractionMethod.TextBeforeKeyword -> extractTextBeforeKeyword(text, method)
        is ExtractionMethod.LineExtraction -> extractLine(text, method)
        is ExtractionMethod.SplitByDelimiter -> extractSplitByDelimiter(text, method)
        is ExtractionMethod.ContainsText -> extractContainsText(text, method)
        is ExtractionMethod.SmartAmountDetection -> extractSmartAmount(text, method.occurrence)
        is ExtractionMethod.SmartDateDetection -> extractSmartDate(text, method.occurrence)
        is ExtractionMethod.SmartNumberDetection -> SmartNumberDetector.detect(text, method.occurrence)
        is ExtractionMethod.SmartTimeDetection -> SmartTimeDetector.detect(text, method.occurrence)
        is ExtractionMethod.SmartCodeDetection -> extractSmartCode(text)
    }

    private fun validate(result: ExtractionResult, field: RuleField): ExtractionResult = when {
        result !is ExtractionResult.Success -> result
        result.value.isBlank() -> ExtractionResult.Failure(ExtractionFailureReason.EmptyValue)
        field.fieldType in NUMERIC_FIELD_TYPES && result.value.none { it.isDigit() } ->
            ExtractionResult.Failure(ExtractionFailureReason.NotANumber(result.value))
        else -> result
    }

    /** Builds a Success for [text] trimmed in the range [from, to), with positions of the trimmed value. */
    private fun trimmedSuccess(text: String, from: Int, to: Int): ExtractionResult.Success {
        val raw = text.substring(from, to)
        val trimmed = raw.trim()
        val start = from + (raw.length - raw.trimStart().length)
        return ExtractionResult.Success(value = trimmed, startIndex = start, endIndex = start + trimmed.length)
    }

    private fun extractTextBetweenAnchors(text: String, method: ExtractionMethod.TextBetweenAnchors): ExtractionResult {
        val startIndex = text.indexOf(method.startAnchor, ignoreCase = method.ignoreCase)
        val afterStart = startIndex + method.startAnchor.length
        val endIndex = if (startIndex == -1) -1 else text.indexOf(method.endAnchor, afterStart, ignoreCase = method.ignoreCase)

        return when {
            method.startAnchor.isEmpty() -> ExtractionResult.Failure(ExtractionFailureReason.StartAnchorEmpty)
            method.endAnchor.isEmpty() -> ExtractionResult.Failure(ExtractionFailureReason.EndAnchorEmpty)
            startIndex == -1 -> ExtractionResult.Failure(ExtractionFailureReason.StartAnchorNotFound(method.startAnchor))
            endIndex == -1 -> ExtractionResult.Failure(ExtractionFailureReason.EndAnchorNotFound(method.endAnchor))
            else -> trimmedSuccess(text, afterStart, endIndex)
        }
    }

    private fun extractContainsText(text: String, method: ExtractionMethod.ContainsText): ExtractionResult {
        val terms = method.terms.filter { it.isNotBlank() }
        val firstHit = terms
            .mapNotNull { term -> text.indexOf(term, ignoreCase = method.ignoreCase).takeIf { it >= 0 }?.let { it to term } }
            .minByOrNull { it.first }

        return when {
            terms.isEmpty() -> ExtractionResult.Failure(ExtractionFailureReason.TermsEmpty)
            firstHit == null -> ExtractionResult.Success(value = "false")
            else -> ExtractionResult.Success(value = "true", startIndex = firstHit.first, endIndex = firstHit.first + firstHit.second.length)
        }
    }

    private fun extractWithRegex(text: String, method: ExtractionMethod.RegexPattern): ExtractionResult = when (
        val outcome = UserRegex.evaluate(method.pattern, ignoreCase = false) { pattern ->
            matchRegex(pattern.matcher(text), pattern.groupCount(), method.captureGroup)
        }
    ) {
        is UserRegex.Outcome.Value -> outcome.value
        is UserRegex.Outcome.InvalidPattern -> ExtractionResult.Failure(ExtractionFailureReason.InvalidRegex(outcome.description))
        UserRegex.Outcome.Unsupported -> ExtractionResult.Failure(ExtractionFailureReason.UnsupportedRegex)
        UserRegex.Outcome.TooComplex -> ExtractionResult.Failure(ExtractionFailureReason.PatternTooComplex)
    }

    /**
     * A pattern without groups always yields the whole match, so the editor's default
     * `captureGroup = 1` works for plain patterns like `\d+`. A pattern that does have groups
     * must reference an existing one — never silently fall back to a different group.
     */
    private fun matchRegex(matcher: Matcher, groupCount: Int, requestedGroup: Int): ExtractionResult {
        val captureGroup = if (groupCount == 0) 0 else requestedGroup
        val found = captureGroup in 0..groupCount && matcher.find()

        return when {
            captureGroup !in 0..groupCount ->
                ExtractionResult.Failure(ExtractionFailureReason.CaptureGroupMissing(captureGroup))
            !found -> ExtractionResult.Failure(ExtractionFailureReason.PatternNoMatch)
            matcher.start(captureGroup) < 0 -> ExtractionResult.Failure(ExtractionFailureReason.CaptureGroupEmpty(captureGroup))
            else -> ExtractionResult.Success(matcher.group(captureGroup), matcher.start(captureGroup), matcher.end(captureGroup))
        }
    }

    private fun extractTextAfterKeyword(text: String, method: ExtractionMethod.TextAfterKeyword): ExtractionResult {
        val index = text.indexOf(method.keyword, ignoreCase = method.ignoreCase)
        val maxLength = method.maxLength

        return when {
            method.keyword.isEmpty() -> ExtractionResult.Failure(ExtractionFailureReason.KeywordEmpty)
            maxLength != null && maxLength <= 0 -> ExtractionResult.Failure(ExtractionFailureReason.MaxLengthInvalid)
            index == -1 -> ExtractionResult.Failure(ExtractionFailureReason.KeywordNotFound(method.keyword))
            else -> {
                val afterKeyword = index + method.keyword.length
                val end = if (maxLength != null) (afterKeyword + maxLength).coerceAtMost(text.length) else text.length
                trimmedSuccess(text, afterKeyword, end)
            }
        }
    }

    private fun extractTextBeforeKeyword(text: String, method: ExtractionMethod.TextBeforeKeyword): ExtractionResult {
        val index = text.indexOf(method.keyword, ignoreCase = method.ignoreCase)

        return when {
            method.keyword.isEmpty() -> ExtractionResult.Failure(ExtractionFailureReason.KeywordEmpty)
            index == -1 -> ExtractionResult.Failure(ExtractionFailureReason.KeywordNotFound(method.keyword))
            else -> trimmedSuccess(text, 0, index)
        }
    }

    /** Start (inclusive) and end (exclusive, terminator excluded) offsets of every line, for \n, \r\n and \r. */
    private fun lineBounds(text: String): List<Pair<Int, Int>> {
        val bounds = mutableListOf<Pair<Int, Int>>()
        var lineStart = 0
        var i = 0
        while (i < text.length) {
            val char = text[i]
            if (char == '\n' || char == '\r') {
                bounds.add(lineStart to i)
                if (char == '\r' && text.getOrNull(i + 1) == '\n') i++
                lineStart = i + 1
            }
            i++
        }
        bounds.add(lineStart to text.length)
        return bounds
    }

    private fun extractLine(text: String, method: ExtractionMethod.LineExtraction): ExtractionResult {
        val bounds = lineBounds(text)
        val lineNumber = method.lineNumber

        return when {
            lineNumber < 1 -> ExtractionResult.Failure(ExtractionFailureReason.LineNumberInvalid)
            lineNumber > bounds.size -> ExtractionResult.Failure(ExtractionFailureReason.LineNotFound(lineNumber, bounds.size))
            else -> trimmedSuccess(text, bounds[lineNumber - 1].first, bounds[lineNumber - 1].second)
        }
    }

    private fun extractSplitByDelimiter(text: String, method: ExtractionMethod.SplitByDelimiter): ExtractionResult {
        val parts = if (method.delimiter.isEmpty()) emptyList() else text.split(method.delimiter)
        val index = method.takeIndex

        return when {
            method.delimiter.isEmpty() -> ExtractionResult.Failure(ExtractionFailureReason.DelimiterEmpty)
            index !in parts.indices ->
                ExtractionResult.Failure(ExtractionFailureReason.PartOutOfRange(index, parts.size))
            else -> {
                val partStart = parts.take(index).sumOf { it.length + method.delimiter.length }
                trimmedSuccess(text, partStart, partStart + parts[index].length)
            }
        }
    }

    /**
     * How many candidates the smart detector of [method] finds in [text]: the choices its "Which
     * one" (occurrence) picker can address. Null for a method without an occurrence choice.
     */
    fun candidateCount(text: String, method: ExtractionMethod): Int? = when (method) {
        is ExtractionMethod.SmartAmountDetection -> {
            val matches = SMART_AMOUNT_REGEX.findAll(text).toList()
            amountCandidates(text, matches, matches.filter { it.groups[1] != null || it.groups[2] != null }).size
        }
        is ExtractionMethod.SmartDateDetection -> dateCandidates(text).size
        is ExtractionMethod.SmartNumberDetection -> SmartNumberDetector.candidates(text).size
        is ExtractionMethod.SmartTimeDetection -> SmartTimeDetector.candidates(text).size
        else -> null
    }

    private fun extractSmartAmount(text: String, occurrence: Int?): ExtractionResult {
        val matches = SMART_AMOUNT_REGEX.findAll(text).toList()
        val withCurrency = matches.filter { it.groups[1] != null || it.groups[2] != null }
        if (occurrence != null) {
            return Occurrence.select(amountCandidates(text, matches, withCurrency), occurrence, ::amountSuccess)
        }
        val chosen = preferTransactions(text, matches, withCurrency).firstOrNull()
            ?: matches.firstOrNull { !isDateTimeOrMaskFragment(text, it.range) }

        return if (chosen != null) amountSuccess(chosen) else ExtractionResult.Failure(ExtractionFailureReason.NoAmount)
    }

    /** Every currency amount in text order, or every bare number that is not a date, time or mask fragment. */
    private fun amountCandidates(text: String, all: List<MatchResult>, withCurrency: List<MatchResult>): List<MatchResult> {
        if (withCurrency.isNotEmpty()) return withCurrency
        val dateRanges = smartDateRanges(text)
        return all.filter { match ->
            !isDateTimeOrMaskFragment(text, match.range) && dateRanges.none { it.overlaps(match.range) }
        }
    }

    private fun amountSuccess(match: MatchResult) = ExtractionResult.Success(
        value = match.value,
        startIndex = match.range.first,
        endIndex = match.range.last + 1,
        unit = match.groups[1]?.value ?: match.groups[2]?.value,
    )

    /** Currency amounts, minus balance-like ones when at least one other currency amount remains. */
    private fun preferTransactions(text: String, all: List<MatchResult>, withCurrency: List<MatchResult>): List<MatchResult> {
        if (withCurrency.size < 2) return withCurrency
        val transactions = withCurrency.filterNot { match ->
            val previousEnd = all.lastOrNull { it.range.last < match.range.first }?.range?.last?.plus(1) ?: 0
            val from = maxOf(previousEnd, match.range.first - BALANCE_LOOKBEHIND)
            BALANCE_KEYWORD.containsMatchIn(text.substring(from, match.range.first))
        }
        return transactions.ifEmpty { withCurrency }
    }

    /** True when a bare number is really part of a time, date or masked card number. */
    internal fun isDateTimeOrMaskFragment(text: String, range: IntRange): Boolean {
        val before = text.getOrNull(range.first - 1)
        val after = text.getOrNull(range.last + 1)
        val touchesSeparator = before in MASK_SEPARATORS || after in MASK_SEPARATORS
        val afterMask = before == 'x' || before == 'X' || MASK_BEFORE.containsMatchIn(text.substring(0, range.first))
        return touchesSeparator ||
            afterMask ||
            isDashedOrDottedDate(text, range.first - 1, before, -1) ||
            isDashedOrDottedDate(text, range.last + 1, after, 1)
    }

    /** True when the separator at [index] is `-` or `.` joined to another digit (e.g. 2024-01-15, 25.12.2024). */
    private fun isDashedOrDottedDate(text: String, index: Int, separator: Char?, direction: Int): Boolean = (separator == '-' || separator == '.') && text.getOrNull(index + direction)?.isDigit() == true

    private fun extractSmartDate(text: String, occurrence: Int?): ExtractionResult {
        if (occurrence != null) {
            return Occurrence.select(dateCandidates(text), occurrence) { range ->
                ExtractionResult.Success(text.substring(range.first, range.last + 1), range.first, range.last + 1)
            }
        }
        val best = SMART_DATE_PATTERNS
            .mapNotNull { pattern -> pattern.regex.findAll(text).firstOrNull(pattern.isValid) }
            .minWithOrNull(compareBy<MatchResult> { it.range.first }.thenByDescending { it.value.length })
            ?: RELATIVE_DATE_REGEX.find(text)

        return if (best != null) {
            ExtractionResult.Success(
                value = best.value,
                startIndex = best.range.first,
                endIndex = best.range.last + 1,
            )
        } else {
            ExtractionResult.Failure(ExtractionFailureReason.NoDate)
        }
    }

    /** Valid dates in text order; overlapping matches from different patterns count once (the longest wins). */
    private fun dateCandidates(text: String): List<IntRange> {
        val kept = mutableListOf<IntRange>()
        smartDateRanges(text)
            .sortedWith(compareByDescending<IntRange> { it.last - it.first }.thenBy { it.first })
            .forEach { range -> if (kept.none { it.overlaps(range) }) kept.add(range) }
        return kept.sortedBy { it.first }
    }

    private fun extractSmartCode(text: String): ExtractionResult = SmartCodeDetector.detect(text)

    /** Ranges of every plausible date in [text]; lets other smart detectors skip date fragments. */
    internal fun smartDateRanges(text: String): List<IntRange> = SMART_DATE_PATTERNS.flatMap { pattern ->
        pattern.regex.findAll(text).filter(pattern.isValid).map { it.range }.toList()
    } + RELATIVE_DATE_REGEX.findAll(text).map { it.range }

    private fun IntRange.overlaps(other: IntRange): Boolean = first <= other.last && other.first <= last

    private fun isDay(value: String): Boolean = value.toIntOrNull() in 1..31

    private fun isMonth(value: String): Boolean = value.toIntOrNull() in 1..12

    private fun isMonthDay(match: MatchResult, monthGroup: Int, dayGroup: Int): Boolean = isMonth(match.groupValues[monthGroup]) && isDay(match.groupValues[dayGroup])

    /** Numeric D/M/Y is accepted when either day-first or month-first ordering is valid. */
    private fun isPlausibleDayMonth(match: MatchResult): Boolean = isMonthDay(match, monthGroup = 2, dayGroup = 1) || isMonthDay(match, monthGroup = 1, dayGroup = 2)
}

/**
 * Result of a field extraction attempt.
 */
sealed class ExtractionResult {
    /**
     * Successful extraction with the extracted value and position info.
     * @param value The extracted text
     * @param startIndex The start index of the extracted text in the original text (inclusive)
     * @param endIndex The end index of the extracted text in the original text (exclusive)
     * @param unit The raw currency marker (symbol or code) detected next to the amount, if any; only
     *   set by smart amount detection. Resolve it with [UnitResolver.resolveMarker].
     */
    data class Success(
        val value: String,
        val startIndex: Int = -1,
        val endIndex: Int = -1,
        val unit: String? = null,
    ) : ExtractionResult() {
        /**
         * Whether position information is available for highlighting.
         */
        val hasPosition: Boolean get() = startIndex >= 0 && endIndex > startIndex
    }

    /**
     * Failed extraction with the reason for failure.
     */
    data class Failure(val reason: ExtractionFailureReason) : ExtractionResult() {
        /** English description of [reason], for logs and debugging only (the UI localizes [reason]). */
        val message: String get() = reason.message
    }
}
