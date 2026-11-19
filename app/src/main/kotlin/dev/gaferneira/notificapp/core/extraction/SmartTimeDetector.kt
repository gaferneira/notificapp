package dev.gaferneira.notificapp.core.extraction

/**
 * Finds a time of day: `3:30 PM`, `3:30pm`, `3:30 p.m.`, `9pm`, `15:30`, `21h`, `21:30 h`, `21h30`,
 * `9.30 am`. Hours and minutes are range-checked; decimals such as `3.30`, dates, ratios and
 * single-digit `5h` durations are not times. Pure Kotlin.
 */
internal object SmartTimeDetector {

    private const val MAX_MINUTE = 59
    private const val MAX_HOUR_24 = 23
    private const val MAX_HOUR_12 = 12

    /** Not glued to a longer number, decimal, date or word. */
    private const val START = """(?<![\p{L}\d:.,/])"""

    private const val SPACE = """[   ]?"""

    /** Group 1 hour, 2 minutes: `3:30 PM`, `9pm`, `9.30 am`, `3:30:15 p.m.`. */
    private val TWELVE_HOUR = Regex(
        """$START(\d{1,2})(?:[:.](\d{2}))?(?::\d{2})?$SPACE(?:[ap]m|[ap]\.m\.)(?!\p{L})""",
        RegexOption.IGNORE_CASE,
    )

    /** Group 1 hour, 2 minutes: `15:30`, `21:30 h`, `01:30:00`. */
    private val COLON_24H = Regex("""$START(\d{1,2}):(\d{2})(?::(\d{2}))?(?![\d:]|[.,]\d)(?:[  ]?h(?![\p{L}\d]))?""")

    /** Group 1 hour, 2 minutes: `21h30`, or a two-digit hour alone (`21h`); `5h` is a duration. */
    private val H_SUFFIX = Regex("""$START(\d{2}|\d)h(\d{2})?(?![\p{L}\d])""", RegexOption.IGNORE_CASE)

    /** Words that introduce a clock time in front of a bare `21h`. */
    private val TIME_CUE = Regex("""(?<!\p{L})(?:at|a las?|[\u00E0a]|um|vers|ab)[  ]*\z""", RegexOption.IGNORE_CASE)

    /** A result word, optionally followed by one more word. */
    private val SCORE_CUE = Regex(
        """(?<!\p{L})(?:scores?|results?|marcador|resultado)[:\s]+(?:\p{L}+[:\s]+)?\z""",
        RegexOption.IGNORE_CASE,
    )

    /** Times in text order, overlapping matches counted once (the longest wins). */
    fun candidates(text: String): List<IntRange> {
        val dateRanges = FieldExtractor.smartDateRanges(text)
        val found = TWELVE_HOUR.findAll(text).filter { isValid(it, twelveHour = true) }.toList() +
            COLON_24H.findAll(text).filter { isValid(it, twelveHour = false) && it.groups[3].isValidSecond() && !isScore(it, text) }.toList() +
            H_SUFFIX.findAll(text).filter { isValidHSuffix(it, text) }.toList()
        val kept = mutableListOf<IntRange>()
        found.map { it.range }
            .filter { range -> dateRanges.none { it.first <= range.last && range.first <= it.last } }
            .sortedWith(compareByDescending<IntRange> { it.last - it.first }.thenBy { it.first })
            .forEach { range -> if (kept.none { it.first <= range.last && range.first <= it.last }) kept.add(range) }
        return kept.sortedBy { it.first }
    }

    /** The time of [text] picked by [occurrence] (null = the first), as written. */
    fun detect(text: String, occurrence: Int? = null): ExtractionResult {
        val candidates = candidates(text)
        if (occurrence == null && candidates.isEmpty()) return ExtractionResult.Failure(ExtractionFailureReason.NoTime)
        return Occurrence.select(candidates, occurrence ?: 1) { range ->
            ExtractionResult.Success(text.substring(range.first, range.last + 1), range.first, range.last + 1)
        }
    }

    private fun isValid(match: MatchResult, twelveHour: Boolean): Boolean {
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
        val hourOk = if (twelveHour) hour in 1..MAX_HOUR_12 else hour in 0..MAX_HOUR_24
        return hourOk && minute <= MAX_MINUTE
    }

    private fun MatchGroup?.isValidSecond(): Boolean = this == null || value.toInt() <= MAX_MINUTE

    /** `21h30` is a time; a bare `21h` only after a time cue ("at 21h"), otherwise it is a duration ("Took 12h"). */
    private fun isValidHSuffix(match: MatchResult, text: String): Boolean {
        val hasMinutes = match.groupValues[2].isNotEmpty()
        val twoDigitHour = match.groupValues[1].length == 2
        val plausible = hasMinutes || (twoDigitHour && TIME_CUE.containsMatchIn(text.substring(0, match.range.first)))
        return plausible && isValid(match, twelveHour = false)
    }

    /** A "H:MM" right after a score word is a result ("Score 10:30"), not a time. Limitation: only those words, within two words. */
    private fun isScore(match: MatchResult, text: String): Boolean = SCORE_CUE.containsMatchIn(text.substring(0, match.range.first))
}
