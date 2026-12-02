package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleMatch
import dev.gaferneira.notificapp.domain.model.saveDataFields
import dev.gaferneira.notificapp.domain.model.usesExtractedValues
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Pure rule evaluation engine: matches a notification against a set of rules
 * and extracts fields from the matches. No I/O, no persistence, no coroutines —
 * loading rules and recording results is the caller's responsibility
 * (see `ProcessNotificationUseCase`).
 */
class RuleEngine @Inject constructor() {

    /** What the condition sheet shows for a detected-value [condition] on [notification]: candidate spans and the compared value. */
    fun inspectDetectedValue(notification: Notification, condition: RuleCondition.DetectedValueCondition): DetectedValueInspection = DetectedValueMatcher.inspect(condition, notification.title, notification.content)

    /**
     * Evaluate a notification against a list of rules.
     *
     * @param notification The notification to check
     * @param rules The rules to evaluate against
     * @param now The evaluation instant, forwarded to [RuleMatcher] for day-of-week/time-range
     *   conditions and used as the reference day for relative and yearless extracted dates
     * @param zone Zone used only to read an epoch-millis extracted date as a calendar day
     * @return One [RuleMatch] per rule whose conditions matched
     */
    fun evaluate(
        notification: Notification,
        rules: List<Rule>,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<RuleMatch> = rules.mapNotNull { rule -> evaluateRule(notification, rule, now, zone) }

    /**
     * Whether one [condition] alone matches [notification]; the rule editor's live "matches this
     * notification" check. A condition on extracted values first extracts the referenced [fields]
     * from the notification exactly as [evaluate] does, so both always agree.
     */
    fun matchesCondition(
        notification: Notification,
        condition: RuleCondition,
        fields: List<RuleField>,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        val typed = if (condition.usesExtractedValues()) {
            typedValues(fields, extractedData(extractionTraces(notification, fields, ruleId = null)), now.toLocalDate(), zone)
        } else {
            emptyMap()
        }
        return RuleMatcher.matches(notification, listOf(condition), now, ConditionCombinator.ALL, typed)
    }

    /**
     * Replay [rule] against [notification] and report every step: the extraction per field, the
     * condition tree with what the notification actually had, and whether it matched. [evaluate] is
     * built on this same function, so the two cannot drift.
     *
     * A rule with conditions on extracted values extracts its fields first, so every condition can
     * see them; any other rule matches first and only extracts when it matched ([RuleTrace.extraction]
     * is null when it did not). Rule state (active/dry run) and app scope are the caller's concern.
     */
    fun trace(
        notification: Notification,
        rule: Rule,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): RuleTrace {
        val fields = rule.saveDataFields()
        val needsExtraction = rule.conditions.any { it.usesExtractedValues() }
        val early = if (needsExtraction) extractionTraces(notification, fields, rule.id) else null
        val typed = early?.let { typedValues(fields, extractedData(it), now.toLocalDate(), zone) }.orEmpty()
        val conditions = RuleMatcher.explain(notification, rule.conditions, now, rule.conditionLogic, typed)
        val matched = conditions.outcome == TraceOutcome.PASSED
        val extraction = early ?: if (matched) extractionTraces(notification, fields, rule.id) else null
        return RuleTrace(
            ruleId = rule.id,
            extraction = extraction,
            extractedBeforeConditions = early != null,
            conditions = conditions,
            matched = matched,
            extractedData = if (matched && extraction != null) extractedData(extraction) else emptyMap(),
        )
    }

    private fun evaluateRule(
        notification: Notification,
        rule: Rule,
        now: LocalDateTime,
        zone: ZoneId,
    ): RuleMatch? {
        val trace = trace(notification, rule, now, zone)
        if (!trace.matched) {
            Timber.d("Rule ${rule.id} did not match notification ${notification.id}")
            return null
        }

        Timber.d("Rule ${rule.id} matched notification ${notification.id}")
        if (trace.extractedData.isEmpty() && rule.saveDataFields().isNotEmpty()) {
            Timber.w("Rule ${rule.id} matched but no fields could be extracted")
        }

        return RuleMatch(rule = rule, extractedData = trace.extractedData)
    }

    private fun typedValues(fields: List<RuleField>, extractedData: Map<String, String>, referenceDate: LocalDate, zone: ZoneId): Map<String, ExtractedValue> = fields.mapNotNull { field ->
        extractedData[field.id]?.let { text -> field.id to ExtractedValueParser.parse(field, text, referenceDate, zone) }
    }.toMap()

    /** Extract all fields from the notification, keeping each field's result (value or failure reason). */
    private fun extractionTraces(
        notification: Notification,
        fields: List<RuleField>,
        ruleId: String?,
    ): List<FieldTrace> = fields.map { field ->
        val result = FieldExtractor.extract(extractionText(notification, field.source), field)
        if (result is ExtractionResult.Success) {
            Timber.d("Extracted field ${field.name}: ${result.value}")
        } else if (field.isRequired) {
            // If a required field fails, we might want to mark this execution as partial
            Timber.w("Failed to extract required field ${field.name} for rule $ruleId")
        }
        FieldTrace(field, result)
    }

    /** The successfully extracted text per field id; failed fields are omitted. */
    private fun extractedData(traces: List<FieldTrace>): Map<String, String> {
        val data = LinkedHashMap<String, String>(traces.size)
        for (trace in traces) {
            (trace.result as? ExtractionResult.Success)?.let { data[trace.field.id] = it.value }
        }
        return data
    }
}
