package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import java.time.LocalDate
import java.time.ZoneOffset

/** The value a detected-value condition compares: its [number] and a short [text] such as `612.40 EUR`. */
data class DetectedReading(val number: Double, val text: String)

/** Candidate spans per searched text plus the [reading] to compare; see [DetectedValueMatcher.inspect]. */
data class DetectedValueInspection(
    val titleSpans: List<IntRange>,
    val contentSpans: List<IntRange>,
    val reading: DetectedReading?,
)

/**
 * Evaluates a [RuleCondition.DetectedValueCondition] against a notification's title/content.
 *
 * Detection and number parsing reuse exactly what an equivalent Smart amount / Smart number Extract
 * data field does ([FieldExtractor], [ExtractedValueParser], [UnitResolver]), so the value read here
 * equals the value such a field would store. Pure and total: no candidate, an unparseable operand, a
 * disallowed comparator or source, or a unit that cannot be resolved all make the condition false,
 * also when negated; `negate` only inverts an evaluable comparison.
 */
internal object DetectedValueMatcher {

    fun matches(condition: RuleCondition.DetectedValueCondition, title: String?, content: String?): Boolean {
        val operand = operandOf(condition) ?: return false
        val satisfied = when (condition.source) {
            MatchingCondition.TITLE -> evaluate(condition, title, operand)
            MatchingCondition.TEXT_CONTENT -> evaluate(condition, content, operand)
            MatchingCondition.TITLE_OR_CONTENT -> either(evaluate(condition, title, operand), evaluate(condition, content, operand))
            else -> null
        }
        return satisfied != null && satisfied != condition.negate
    }

    /** True if either side is, false if at least one side was evaluable, null when neither was. */
    private fun either(first: Boolean?, second: Boolean?): Boolean? = when {
        first == true || second == true -> true
        first == null && second == null -> null
        else -> false
    }

    /** The numeric operand (0 when the comparator takes none), or null when the condition cannot be evaluated. */
    private fun operandOf(condition: RuleCondition.DetectedValueCondition): Double? = when {
        condition.comparator !in ValueComparator.forDetectedValue -> null
        !condition.comparator.needsValue -> 0.0
        else -> condition.value.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** The comparison on one text, or null when nothing evaluable was detected in it. */
    private fun evaluate(condition: RuleCondition.DetectedValueCondition, text: String?, operand: Double): Boolean? = read(condition, text)?.let { compare(condition.comparator, it.number, operand) }

    /** The value the detector reads in [text] under the condition's occurrence and unit filter, or null when none. */
    private fun read(condition: RuleCondition.DetectedValueCondition, text: String?): DetectedReading? {
        val field = detectorField(condition)
        val extracted = text?.takeIf { it.isNotBlank() }?.let { FieldExtractor.extract(it, field) as? ExtractionResult.Success }
        val number = extracted?.let { ExtractedValueParser.parse(field, it.value, REFERENCE_DATE, ZoneOffset.UTC).number }
        val unit = extracted?.let { UnitResolver.resolveUnit(field, it.value) }
        return if (extracted == null || number == null || unitMatches(condition.unit, unit, condition.detector) == null) {
            null
        } else {
            DetectedReading(number, readableText(extracted.value, unit))
        }
    }

    /** `612.40 EUR` out of `€612.40`: the digits as written plus the resolved unit, if any. */
    private fun readableText(raw: String, unit: String?): String {
        val digits = NUMBER_TEXT.find(raw)?.value ?: raw.trim()
        return if (unit.isNullOrBlank()) digits else "$digits $unit"
    }

    /**
     * What an editor needs to preview [condition] on a notification: the spans of every candidate its
     * detector finds in the searched texts (for underlining) and the value the condition would compare.
     * With a title-or-content source, the side that satisfies the comparison is preferred as the reading.
     */
    fun inspect(condition: RuleCondition.DetectedValueCondition, title: String?, content: String?): DetectedValueInspection {
        val useTitle = condition.source != MatchingCondition.TEXT_CONTENT
        val useContent = condition.source != MatchingCondition.TITLE
        val readings = listOfNotNull(
            title.takeIf { useTitle }?.let { read(condition, it) },
            content.takeIf { useContent }?.let { read(condition, it) },
        )
        val operand = operandOf(condition)
        val satisfying = operand?.let { readings.firstOrNull { reading -> compare(condition.comparator, reading.number, it) } }
        return DetectedValueInspection(
            titleSpans = if (useTitle) candidateSpans(condition.detector, title) else emptyList(),
            contentSpans = if (useContent) candidateSpans(condition.detector, content) else emptyList(),
            reading = satisfying ?: readings.firstOrNull(),
        )
    }

    /** Every candidate of the detector in [text], in text order. */
    private fun candidateSpans(detector: ValueDetector, text: String?): List<IntRange> {
        val count = text?.takeIf { it.isNotBlank() }?.let { FieldExtractor.candidateCount(it, detectorField(detector, null).method) } ?: 0
        return (1..count).mapNotNull { index ->
            (FieldExtractor.extract(text.orEmpty(), detectorField(detector, index)) as? ExtractionResult.Success)
                ?.takeIf { it.hasPosition }
                ?.let { it.startIndex until it.endIndex }
        }
    }

    /** The field a Smart detection equivalent to [condition] would use. */
    private fun detectorField(condition: RuleCondition.DetectedValueCondition): RuleField = detectorField(condition.detector, condition.occurrence)

    private fun detectorField(detector: ValueDetector, occurrence: Int?): RuleField = when (detector) {
        ValueDetector.AMOUNT -> RuleField(
            id = FIELD_ID,
            name = FIELD_ID,
            fieldType = RuleField.FieldType.CURRENCY,
            method = RuleField.ExtractionMethod.SmartAmountDetection(occurrence),
        )
        ValueDetector.NUMBER -> RuleField(
            id = FIELD_ID,
            name = FIELD_ID,
            fieldType = RuleField.FieldType.NUMBER,
            method = RuleField.ExtractionMethod.SmartNumberDetection(occurrence),
        )
    }

    /**
     * Whether the detected [resolved] unit satisfies the [filter]: true when there is no filter or
     * the canonical units agree (case-insensitive), and null otherwise. A unit filter scopes which
     * values count, so a different unit, no unit or an ambiguous marker (`$`/`kr`) reads as "nothing
     * detected" and stays false even when the condition is negated.
     */
    private fun unitMatches(filter: String?, resolved: String?, detector: ValueDetector): Boolean? {
        val wanted = filter?.trim()?.takeIf { it.isNotEmpty() } ?: return true
        return true.takeIf { resolved != null && resolved.equals(canonicalUnit(wanted, detector), ignoreCase = true) }
    }

    private fun canonicalUnit(unit: String, detector: ValueDetector): String = when (detector) {
        ValueDetector.AMOUNT -> unit.uppercase()
        ValueDetector.NUMBER -> UnitTable.canonical(unit) ?: unit
    }

    private fun compare(comparator: ValueComparator, number: Double, operand: Double): Boolean = when (comparator) {
        ValueComparator.IS_PRESENT -> true
        ValueComparator.GREATER_THAN -> number > operand
        ValueComparator.GREATER_OR_EQUAL -> number >= operand
        ValueComparator.LESS_THAN -> number < operand
        ValueComparator.LESS_OR_EQUAL -> number <= operand
        ValueComparator.EQUALS -> number == operand
        else -> false
    }

    private const val FIELD_ID = "detected"

    private val NUMBER_TEXT = Regex("""-?\d(?:[\d.,'\u2019 \u00A0\u202F]*\d)?""")

    /** Numbers never depend on the reference day; any fixed value works. */
    private val REFERENCE_DATE: LocalDate = LocalDate.of(1970, 1, 1)
}
