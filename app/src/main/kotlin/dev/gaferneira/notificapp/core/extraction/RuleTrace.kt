package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.RuleField

/** What extracting one [field] from the notification produced: a value or the [ExtractionFailureReason]. */
data class FieldTrace(val field: RuleField, val result: ExtractionResult)

/**
 * Everything [RuleEngine] does for one rule and one notification, step by step. Produced by
 * [RuleEngine.trace]; [RuleEngine.evaluate] is built on the same internals, so
 * `trace(...).matched` equals "evaluate returned a match" and [extractedData] equals that match's data.
 *
 * Ordering mirrors the engine: a rule with conditions on extracted values extracts first
 * ([extractedBeforeConditions] = true, [extraction] always present); any other rule evaluates its
 * conditions first and extracts only when it matched, so [extraction] is null when it did not match.
 *
 * Rule state (active / dry run) and app scope are not part of this trace.
 */
data class RuleTrace(
    val ruleId: String,
    /** One entry per Save-data field, in order; null when the engine would not extract (no match, nothing extracted early). */
    val extraction: List<FieldTrace>?,
    val extractedBeforeConditions: Boolean,
    val conditions: ConditionsTrace,
    val matched: Boolean,
    /** Field id to extracted text, exactly what a match carries; empty when not [matched]. */
    val extractedData: Map<String, String>,
)
