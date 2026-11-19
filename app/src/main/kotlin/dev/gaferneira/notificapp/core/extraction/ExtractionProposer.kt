package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.domain.model.RuleField.FieldType

/**
 * "Tap the value you want" logic. [tokens] splits a sample notification into tappable spans; [propose]
 * turns a selected span into extraction methods that are each verified against the sample: running a
 * proposal through [FieldExtractor] returns exactly the selected text, at exactly that position.
 *
 * Pure Kotlin: no I/O, no Android.
 */
object ExtractionProposer {

    enum class TokenKind { AMOUNT, DATE, TIME, NUMBER, CODE, WORD }

    /** A tappable span of the sample; [range] is inclusive, like Kotlin's [IntRange]. */
    data class Token(val range: IntRange, val text: String, val kind: TokenKind)

    /** Why a method is proposed; the UI maps it to a label. */
    enum class Reason { SMART_AMOUNT, SMART_DATE, SMART_TIME, SMART_NUMBER, SMART_CODE, BETWEEN_ANCHORS, AFTER_KEYWORD, REGEX, BEFORE_KEYWORD, WHOLE_LINE }

    data class Proposal(val method: ExtractionMethod, val fieldType: FieldType, val reason: Reason)

    private const val MAX_PROPOSALS = 4
    private const val MAX_CONTEXT_WORDS = 3
    private const val MAX_REGEX_CONTEXT_WORDS = 2
    private val WORD_REGEX = Regex("""[\p{L}\p{N}]+(?:['’.\-][\p{L}\p{N}]+)*""")
    private val LINE_BREAK_REGEX = Regex("""\r\n|\n|\r""")
    private val CHUNK_REGEX = Regex("""\S+\s*""")
    private const val NUMERIC_CLASS = """\d+(?:[.,]\d+)*"""
    private const val WORD_CLASS = """[\p{L}\p{N}]+(?:['’.\-][\p{L}\p{N}]+)*"""
    private const val NON_SPACE_CLASS = """\S+"""
    private const val ANY_CLASS = """[^\r\n]+?"""

    /** One smart-detector candidate: [index] is its 1-based position among the detector's candidates. */
    private data class Span(val kind: TokenKind, val range: IntRange, val index: Int)

    /** Detector spans first (they win), then the remaining words; in text order, never overlapping. */
    fun tokens(text: String): List<Token> {
        if (text.isBlank()) return emptyList()
        val kept = mutableListOf<IntRange>()
        val tokens = mutableListOf<Token>()
        fun add(range: IntRange, kind: TokenKind) {
            if (kept.none { it.overlaps(range) }) {
                kept += range
                tokens += Token(range, text.substring(range.first, range.last + 1), kind)
            }
        }
        smartSpans(text).sortedBy { priority(it.kind) }.forEach { add(it.range, it.kind) }
        WORD_REGEX.findAll(text).forEach { add(it.range, TokenKind.WORD) }
        return tokens.sortedBy { it.range.first }
    }

    /**
     * Verified proposals for the selected [range] of [text], best first: at most one per method kind (the
     * shortest stable one) and at most [MAX_PROPOSALS]. Contexts never include digits or smart-detector spans,
     * so a proposal keeps working on the next notification of the same shape.
     */
    fun propose(text: String, range: IntRange): List<Proposal> {
        val selectable = range.first >= 0 &&
            range.last < text.length &&
            !range.isEmpty() &&
            text.substring(range.first, range.last + 1).isNotBlank()
        if (!selectable) return emptyList()
        val found = LinkedHashMap<Reason, Proposal>()
        (smartProposals(text, range) + manualProposals(text, range))
            .filter { verify(text, range, it.method) }
            .forEach { found.putIfAbsent(it.reason, it) }
        return found.values.take(MAX_PROPOSALS)
    }

    // region smart

    private fun priority(kind: TokenKind) = when (kind) {
        TokenKind.AMOUNT -> 0
        TokenKind.DATE -> 1
        TokenKind.TIME -> 2
        TokenKind.CODE -> 3
        TokenKind.NUMBER -> 4
        TokenKind.WORD -> 5
    }

    private fun smartSpans(text: String): List<Span> = buildList {
        addAll(
            candidates(text, ExtractionMethod.SmartAmountDetection(null)) {
                ExtractionMethod.SmartAmountDetection(it)
            }.filter { (_, hit) -> hit.unit != null }.map { (index, hit) -> Span(TokenKind.AMOUNT, hit.range(), index) },
        )
        addAll(
            candidates(text, ExtractionMethod.SmartDateDetection(null)) { ExtractionMethod.SmartDateDetection(it) }
                .map { (index, hit) -> Span(TokenKind.DATE, hit.range(), index) },
        )
        addAll(
            candidates(text, ExtractionMethod.SmartTimeDetection(null)) { ExtractionMethod.SmartTimeDetection(it) }
                .map { (index, hit) -> Span(TokenKind.TIME, hit.range(), index) },
        )
        addAll(
            candidates(text, ExtractionMethod.SmartNumberDetection(null)) { ExtractionMethod.SmartNumberDetection(it) }
                .map { (index, hit) -> Span(TokenKind.NUMBER, hit.range(), index) },
        )
        (extract(text, ExtractionMethod.SmartCodeDetection) as? ExtractionResult.Success)
            ?.let { add(Span(TokenKind.CODE, it.range(), 1)) }
    }

    /** Every candidate of a smart detector, as (1-based index, hit), found by asking for each occurrence. */
    private fun candidates(
        text: String,
        countMethod: ExtractionMethod,
        withOccurrence: (Int) -> ExtractionMethod,
    ): List<Pair<Int, ExtractionResult.Success>> {
        val count = FieldExtractor.candidateCount(text, countMethod) ?: return emptyList()
        return (1..count).mapNotNull { index ->
            (extract(text, withOccurrence(index)) as? ExtractionResult.Success)?.takeIf { it.hasPosition }?.let { index to it }
        }
    }

    private fun smartProposals(text: String, range: IntRange): List<Proposal> = smartSpans(text)
        .filter { it.range == range }
        .sortedBy { priority(it.kind) }
        .map { span ->
            val smart = smartFor(span)
            Proposal(if (verify(text, range, smart.auto)) smart.auto else smart.nth, smart.type, smart.reason)
        }

    private fun smartFor(span: Span): Smart = when (span.kind) {
        TokenKind.AMOUNT -> Smart(ExtractionMethod.SmartAmountDetection(null), ExtractionMethod.SmartAmountDetection(span.index), FieldType.CURRENCY, Reason.SMART_AMOUNT)
        TokenKind.DATE -> Smart(ExtractionMethod.SmartDateDetection(null), ExtractionMethod.SmartDateDetection(span.index), FieldType.DATE, Reason.SMART_DATE)
        TokenKind.TIME -> Smart(ExtractionMethod.SmartTimeDetection(null), ExtractionMethod.SmartTimeDetection(span.index), FieldType.STRING, Reason.SMART_TIME)
        TokenKind.NUMBER -> Smart(ExtractionMethod.SmartNumberDetection(null), ExtractionMethod.SmartNumberDetection(span.index), FieldType.NUMBER, Reason.SMART_NUMBER)
        else -> Smart(ExtractionMethod.SmartCodeDetection, ExtractionMethod.SmartCodeDetection, FieldType.STRING, Reason.SMART_CODE)
    }

    private data class Smart(val auto: ExtractionMethod, val nth: ExtractionMethod, val type: FieldType, val reason: Reason)

    // endregion

    // region manual

    private fun manualProposals(text: String, range: IntRange): List<Proposal> {
        val volatile = volatileMask(text)
        val rightEnds = rightAnchors(text, range)
        val lefts = leftContexts(text, range, MAX_CONTEXT_WORDS, volatile)
        return buildList {
            for (left in lefts) {
                for (right in rightEnds) {
                    add(manual(ExtractionMethod.TextBetweenAnchors(left, right, ignoreCase = true), Reason.BETWEEN_ANCHORS))
                }
            }
            addAll(afterKeywordProposals(text, range, lefts))
            regexProposals(text, range, rightEnds, volatile).forEach { add(manual(it, Reason.REGEX)) }
            if (text.substring(0, range.first).isBlank()) {
                rightKeywords(text, range).filter { isStable(volatile, range.last + 1, it.length) }.forEach { add(manual(ExtractionMethod.TextBeforeKeyword(it, ignoreCase = true), Reason.BEFORE_KEYWORD)) }
            }
            lineNumber(text, range)?.let { add(manual(ExtractionMethod.LineExtraction(it), Reason.WHOLE_LINE)) }
        }
    }

    /**
     * "Text after keyword" reads to the end of the text, so it is only proposed when the span ends the text;
     * a length cap would break as soon as the value is shorter or longer.
     */
    private fun afterKeywordProposals(text: String, range: IntRange, lefts: List<String>): List<Proposal> = if (range.last == text.trimEnd().length - 1) {
        lefts.map { manual(ExtractionMethod.TextAfterKeyword(it, maxLength = null, ignoreCase = true), Reason.AFTER_KEYWORD) }
    } else {
        emptyList()
    }

    private fun manual(method: ExtractionMethod, reason: Reason) = Proposal(method, FieldType.STRING, reason)

    /**
     * Text just left of [range] on the same line, from the last 1..[maxWords] whitespace-separated chunks
     * up to the span (trailing whitespace included), shortest first. A span at the start of a line (not of
     * the text) is anchored on the line break, optionally preceded by the end of the previous line.
     */
    private fun leftContexts(text: String, range: IntRange, maxWords: Int, volatile: BooleanArray): List<String> {
        if (range.first == 0) return emptyList()
        val lineStart = text.lastIndexOfAny(charArrayOf('\n', '\r'), range.first - 1) + 1
        val before = text.substring(lineStart, range.first)
        val chunks = if (before.isEmpty()) lineBreakContexts(text, lineStart, maxWords) else lastChunks(before, maxWords)
        val stable = chunks.filter { isStable(volatile, range.first - it.length, it.length) }
        // Whatever follows the last volatile token (e.g. ": " after "9 PM") is a stable context of its own.
        val firstStable = (lineStart until range.first).lastOrNull { volatile[it] }?.plus(1) ?: lineStart
        val tail = text.substring(firstStable, range.first)
        return if (tail.isNotBlank() && tail !in stable) stable + tail else stable
    }

    /** True when none of the [length] characters from [from] is volatile. */
    private fun isStable(volatile: BooleanArray, from: Int, length: Int): Boolean = (from until from + length).none { volatile.getOrElse(it) { false } }

    /**
     * Characters that change from one notification to the next: every smart-detector span (amounts, dates,
     * times, numbers, codes) and every word that contains a digit.
     */
    private fun volatileMask(text: String): BooleanArray {
        val mask = BooleanArray(text.length)
        smartSpans(text).forEach { span -> span.range.forEach { mask[it] = true } }
        WORD_REGEX.findAll(text).filter { m -> m.value.any { it.isDigit() } }.forEach { m -> m.range.forEach { mask[it] = true } }
        text.forEachIndexed { i, c -> if (c.isDigit()) mask[i] = true }
        return mask
    }

    private fun lastChunks(text: String, maxWords: Int, suffix: String = ""): List<String> {
        val starts = CHUNK_REGEX.findAll(text).map { it.range.first }.toList()
        return (1..maxWords.coerceAtMost(starts.size)).map { count -> text.substring(starts[starts.size - count]) + suffix }
    }

    /** The line break before [lineStart], alone and with the last words of the line it ends. */
    private fun lineBreakContexts(text: String, lineStart: Int, maxWords: Int): List<String> {
        val breakStart = if (lineStart >= 2 && text[lineStart - 2] == '\r') lineStart - 2 else lineStart - 1
        val lineBreak = text.substring(breakStart, lineStart)
        val previousLine = text.substring(text.lastIndexOfAny(charArrayOf('\n', '\r'), breakStart - 1) + 1, breakStart)
        return listOf(lineBreak) + lastChunks(previousLine, maxWords - 1, suffix = lineBreak)
    }

    /** Candidate end anchors right of [range]: the punctuation mark that follows (a next word is content, not structure). */
    private fun rightAnchors(text: String, range: IntRange): List<String> {
        val rest = text.substring(range.last + 1)
        if (rest.isEmpty()) return emptyList()
        return buildList {
            rest.first().takeIf { !it.isLetterOrDigit() && !it.isWhitespace() }?.let { add(it.toString()) }
        }
    }

    /** Keywords for "text before": the text that follows the span, one and two words long. */
    private fun rightKeywords(text: String, range: IntRange): List<String> {
        val rest = text.substring(range.last + 1)
        val words = Regex("""^[^\S\r\n]*\S+""").find(rest)?.value ?: return emptyList()
        val two = Regex("""^[^\S\r\n]*\S+[^\S\r\n]+\S+""").find(rest)?.value
        return listOfNotNull(words, two).filter { it.isNotBlank() }
    }

    private fun regexProposals(
        text: String,
        range: IntRange,
        rightEnds: List<String>,
        volatile: BooleanArray,
    ): List<ExtractionMethod.RegexPattern> {
        val value = text.substring(range.first, range.last + 1)
        val classes = buildList {
            if (value.all { it.isDigit() || it == '.' || it == ',' }) add(NUMERIC_CLASS)
            add(WORD_CLASS)
            add(NON_SPACE_CLASS)
        }
        val patterns = mutableListOf<String>()
        if (range.first == 0) {
            classes.forEach { patterns += "^($it)" }
        } else {
            leftContexts(text, range, MAX_REGEX_CONTEXT_WORDS, volatile)
                .filter { it.isNotBlank() || it.any { c -> c == '\n' || c == '\r' } }
                .forEach { left -> classes.forEach { patterns += escape(left) + "($it)" } }
        }
        if (value.any { it.isWhitespace() }) {
            val lefts = leftContexts(text, range, MAX_REGEX_CONTEXT_WORDS, volatile).filter { it.isNotBlank() }
            for (left in lefts) for (right in rightEnds) patterns += escape(left) + "($ANY_CLASS)" + escape(right)
        }
        return patterns.map { ExtractionMethod.RegexPattern(pattern = it, captureGroup = 1) }
    }

    /** Escapes RE2 metacharacters so [text] matches literally. */
    private fun escape(text: String): String = buildString {
        text.forEach { c ->
            if (c in """\.+*?()|[]{}^$""") append('\\')
            append(c)
        }
    }

    /** 1-based line number when [range] is a whole (trimmed) line of [text]. */
    private fun lineNumber(text: String, range: IntRange): Int? {
        val breaks = LINE_BREAK_REGEX.findAll(text).map { it.range }.toList()
        val starts = listOf(0) + breaks.map { it.last + 1 }
        val ends = breaks.map { it.first } + text.length
        return starts.zip(ends).indexOfFirst { (lineStart, lineEnd) ->
            val line = text.substring(lineStart, lineEnd)
            val trimmedStart = lineStart + (line.length - line.trimStart().length)
            line.isNotBlank() && trimmedStart == range.first && trimmedStart + line.trim().length == range.last + 1
        }.takeIf { it >= 0 }?.plus(1)
    }

    // endregion

    private fun extract(text: String, method: ExtractionMethod): ExtractionResult = FieldExtractor.extract(
        text,
        RuleField(id = "propose", name = "propose", fieldType = FieldType.STRING, method = method),
    )

    private fun verify(text: String, range: IntRange, method: ExtractionMethod): Boolean {
        val hit = extract(text, method) as? ExtractionResult.Success ?: return false
        return hit.startIndex == range.first &&
            hit.endIndex == range.last + 1 &&
            hit.value == text.substring(range.first, range.last + 1)
    }

    private fun ExtractionResult.Success.range(): IntRange = startIndex until endIndex

    private fun IntRange.overlaps(other: IntRange): Boolean = first <= other.last && other.first <= last
}
