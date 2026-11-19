package dev.gaferneira.notificapp.core.extraction

/**
 * Finds a number, preferably followed by a known unit ("4.5 GB", "72%", "-4 °C", "1,250 steps").
 * Numbers that are really part of a date, time, masked card number or currency amount are never
 * returned. Pure Kotlin.
 */
internal object SmartNumberDetector {

    /** One detected number; [unit] is the canonical unit, null for a bare number. */
    data class Candidate(val range: IntRange, val unit: String?)

    private const val NUMBER =
        """\d{1,3}(?:[.,'’  ]\d{3})+(?:[.,]\d+)?|\d+(?:[.,]\d+)?"""

    private const val SIGNED_NUMBER = """(?:(?<![\p{L}\d])[-−])?(?:$NUMBER)(?!\d)"""

    private const val NOT_AFTER_WORD_OR_NUMBER = """(?<![\p{L}\d.,'’])"""

    /** Group 1 is the number, group 2 the unit token. */
    private val UNIT_NUMBER = Regex("""$NOT_AFTER_WORD_OR_NUMBER($SIGNED_NUMBER)[  ]?(${UnitTable.PATTERN})""")

    private val BARE_NUMBER = Regex("""$NOT_AFTER_WORD_OR_NUMBER$SIGNED_NUMBER(?!\p{L})""")

    private val CURRENCY_BEFORE = Regex("""(?:${FieldExtractor.CURRENCY_MARKER})[  ]*[-−]?\z""")

    private val CURRENCY_AFTER = Regex("""[  ]*(?:${FieldExtractor.CURRENCY_MARKER})""")

    private const val CURRENCY_LOOKBEHIND = 8

    /** Unit-bearing numbers in text order, or (when there are none) the bare numbers in text order. */
    fun candidates(text: String): List<Candidate> {
        val dateRanges = FieldExtractor.smartDateRanges(text)
        val withUnit = UNIT_NUMBER.findAll(text)
            .map { Candidate(it.groups[1]!!.range, UnitTable.canonical(it.groupValues[2])) to it.range }
            .filter { (candidate, _) -> isPlainNumber(text, candidate.range, dateRanges) }
            .map { (candidate, whole) -> candidate.copy(range = whole.first..whole.last) }
            .toList()
        return withUnit.ifEmpty {
            BARE_NUMBER.findAll(text)
                .filter { isPlainNumber(text, it.range, dateRanges) }
                .map { Candidate(it.range, unit = null) }
                .toList()
        }
    }

    /**
     * The number of [text] picked by [occurrence] (null = the first), with its canonical unit when it
     * has one.
     */
    fun detect(text: String, occurrence: Int? = null): ExtractionResult {
        val candidates = candidates(text)
        if (occurrence == null && candidates.isEmpty()) return ExtractionResult.Failure(ExtractionFailureReason.NoNumber)
        return Occurrence.select(candidates, occurrence ?: 1) { chosen ->
            ExtractionResult.Success(
                value = text.substring(chosen.range.first, chosen.range.last + 1),
                startIndex = chosen.range.first,
                endIndex = chosen.range.last + 1,
                unit = chosen.unit,
            )
        }
    }

    /** Canonical unit of the first unit-bearing number in [text], or null. */
    fun detectUnit(text: String): String? = UNIT_NUMBER.findAll(text)
        .firstOrNull { isPlainNumber(text, it.groups[1]!!.range, emptyList()) }
        ?.let { UnitTable.canonical(it.groupValues[2]) }

    private fun isPlainNumber(text: String, range: IntRange, dateRanges: List<IntRange>): Boolean = !FieldExtractor.isDateTimeOrMaskFragment(text, range) &&
        dateRanges.none { it.first <= range.last && range.first <= it.last } &&
        !isCurrencyAdjacent(text, range)

    private fun isCurrencyAdjacent(text: String, range: IntRange): Boolean {
        val before = text.substring((range.first - CURRENCY_LOOKBEHIND).coerceAtLeast(0), range.first)
        return CURRENCY_BEFORE.containsMatchIn(before) || CURRENCY_AFTER.matchAt(text, range.last + 1) != null
    }
}
