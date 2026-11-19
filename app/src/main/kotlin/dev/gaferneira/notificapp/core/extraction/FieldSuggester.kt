package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.domain.model.RuleField.FieldType

/**
 * Pure Kotlin "wand" logic: runs the smart detectors on a sample notification and proposes the fields
 * a user most likely wants. Names are left to the caller (they are localized user data).
 */
object FieldSuggester {

    enum class Kind { AMOUNT, DATE, TIME, CODE, QUANTITY }

    data class Suggestion(
        val kind: Kind,
        val method: ExtractionMethod,
        val fieldType: FieldType,
        val source: ExtractionSource,
        val defaultUnit: String? = null,
    )

    /**
     * Suggestions for [title]/[content], at most one per [Kind]. Each detector looks in the content
     * first and falls back to the title. An amount is only suggested when a currency marker is present;
     * a quantity only when it carries a unit and does not overlap the amount.
     */
    fun suggest(title: String?, content: String?): List<Suggestion> {
        val sources = listOf(ExtractionSource.CONTENT to content.orEmpty(), ExtractionSource.TITLE to title.orEmpty())
            .filter { it.second.isNotBlank() }
        val result = mutableListOf<Suggestion>()

        val amount = firstHit(sources, ExtractionMethod.SmartAmountDetection(), FieldType.CURRENCY) { _, hit -> hit.unit != null }
        amount?.let { result += it.first }
        firstHit(sources, ExtractionMethod.SmartDateDetection(), FieldType.DATE)?.let { result += it.first }
        firstHit(sources, ExtractionMethod.SmartTimeDetection(), FieldType.STRING)?.let { result += it.first }
        firstHit(sources, ExtractionMethod.SmartCodeDetection, FieldType.STRING)?.let { result += it.first }

        val quantity = firstHit(sources, ExtractionMethod.SmartNumberDetection(), FieldType.NUMBER) { source, number ->
            number.unit != null && !(amount != null && amount.first.source == source && amount.second.overlaps(number))
        }
        quantity?.let { result += it.first.copy(defaultUnit = it.second.unit) }
        return result
    }

    private fun ExtractionResult.Success.overlaps(other: ExtractionResult.Success): Boolean = hasPosition && other.hasPosition && startIndex < other.endIndex && other.startIndex < endIndex

    private fun firstHit(
        sources: List<Pair<ExtractionSource, String>>,
        method: ExtractionMethod,
        type: FieldType,
        accept: (ExtractionSource, ExtractionResult.Success) -> Boolean = { _, _ -> true },
    ): Pair<Suggestion, ExtractionResult.Success>? {
        for ((source, text) in sources) {
            val probe = RuleField(id = "suggest", name = "suggest", fieldType = type, method = method, source = source)
            val hit = FieldExtractor.extract(text, probe) as? ExtractionResult.Success ?: continue
            if (accept(source, hit)) return Suggestion(kindOf(method), method, type, source) to hit
        }
        return null
    }

    private fun kindOf(method: ExtractionMethod): Kind = when (method) {
        is ExtractionMethod.SmartAmountDetection -> Kind.AMOUNT
        is ExtractionMethod.SmartDateDetection -> Kind.DATE
        is ExtractionMethod.SmartTimeDetection -> Kind.TIME
        is ExtractionMethod.SmartNumberDetection -> Kind.QUANTITY
        else -> Kind.CODE
    }
}
