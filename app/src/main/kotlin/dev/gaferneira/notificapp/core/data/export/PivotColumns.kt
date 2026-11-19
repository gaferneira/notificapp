package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.RuleField
import java.math.BigDecimal

/** One (field name, type, unit) combination present in the exported records. */
internal data class PivotFieldProfile(val name: String, val type: RuleField.FieldType, val unit: String?)

/**
 * The field columns of a pivoted (one row per capture) export.
 *
 * @property fieldNames Field columns in output order: the rule's current field order first, then any
 * snapshot-only names (fields since deleted from the rule) in first-seen order
 * @property unitFields Numeric fields that carry a unit in at least one exported record; each gets an
 * extra `<field> unit` column right after its value column, so the value columns stay purely numeric
 */
internal data class PivotColumns(val fieldNames: List<String>, val unitFields: Set<String>) {

    companion object {
        fun resolve(ruleFieldOrder: List<String>, profile: List<PivotFieldProfile>): PivotColumns {
            val names = (ruleFieldOrder + profile.map { it.name }).distinct()
            val unitFields = profile.filter { it.type.isNumeric() && !it.unit.isNullOrBlank() }.map { it.name }.toSet()
            return PivotColumns(names, unitFields)
        }
    }
}

/** Suffix of the unit column header of a numeric field. */
internal fun unitColumnHeader(fieldName: String): String = "$fieldName unit"

internal fun RuleField.FieldType.isNumeric(): Boolean = this == RuleField.FieldType.NUMBER || this == RuleField.FieldType.CURRENCY

/** First value of each field name; a record never has two values for one field, so ties are not expected. */
internal fun List<DataRecordField>.byName(): Map<String, DataRecordField> = buildMap { this@byName.forEach { putIfAbsent(it.name, it) } }

/** Plain decimal text of [value] (no exponent, no trailing zeros): `80.0` becomes `80`. */
internal fun plainNumber(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
