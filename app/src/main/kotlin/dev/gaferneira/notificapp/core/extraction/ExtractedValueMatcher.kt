package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import java.time.LocalDate

/**
 * Evaluates a [RuleCondition.ExtractedValueCondition] against the typed values a rule extracted.
 * Pure and total: a missing value, a comparator that does not fit the field's type, or an operand
 * that does not parse all resolve to false. [RuleCondition.ExtractedValueCondition.negate] inverts
 * only an evaluable condition, so a field that failed extraction never satisfies it.
 */
internal object ExtractedValueMatcher {

    fun matches(condition: RuleCondition.ExtractedValueCondition, extracted: Map<String, ExtractedValue>, today: LocalDate): Boolean {
        val value = extracted[condition.fieldId]?.takeIf { condition.comparator.appliesTo(it.fieldType) } ?: return false
        val result = compare(condition, value, today)
        return result != null && result != condition.negate
    }

    /** The comparison result, or null when it cannot be evaluated (value or operand not parseable). */
    private fun compare(condition: RuleCondition.ExtractedValueCondition, value: ExtractedValue, today: LocalDate): Boolean? = when (condition.comparator) {
        ValueComparator.IS_PRESENT -> true
        ValueComparator.IS_TRUE -> value.text.trim().equals("true", ignoreCase = true)
        ValueComparator.IS_FALSE -> value.text.trim().equals("false", ignoreCase = true)
        ValueComparator.IS_TODAY -> value.date?.let { it == today }
        ValueComparator.BEFORE, ValueComparator.AFTER, ValueComparator.ON -> compareDate(condition, value.date)
        ValueComparator.CONTAINS -> value.text.contains(condition.value.trim(), ignoreCase = true)
        ValueComparator.EQUALS -> if (value.fieldType == RuleField.FieldType.STRING) {
            value.text.trim().equals(condition.value.trim(), ignoreCase = true)
        } else {
            compareNumber(condition, value.number)
        }
        else -> compareNumber(condition, value.number)
    }

    private fun compareDate(condition: RuleCondition.ExtractedValueCondition, date: LocalDate?): Boolean? {
        val operand = runCatching { LocalDate.parse(condition.value.trim()) }.getOrNull()
        return if (date == null || operand == null) {
            null
        } else {
            when (condition.comparator) {
                ValueComparator.BEFORE -> date < operand
                ValueComparator.AFTER -> date > operand
                else -> date == operand
            }
        }
    }

    private fun compareNumber(condition: RuleCondition.ExtractedValueCondition, number: Double?): Boolean? {
        val operand = condition.value.trim().toDoubleOrNull()
        return if (number == null || operand == null) {
            null
        } else {
            when (condition.comparator) {
                ValueComparator.GREATER_THAN -> number > operand
                ValueComparator.GREATER_OR_EQUAL -> number >= operand
                ValueComparator.LESS_THAN -> number < operand
                ValueComparator.LESS_OR_EQUAL -> number <= operand
                else -> number == operand
            }
        }
    }
}
