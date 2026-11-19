package dev.gaferneira.notificapp.domain.model

/**
 * Aggregate of the numeric values of one field and unit across the records matching a Data Browser
 * filter. Currencies and units are never mixed: each distinct unit is its own total.
 *
 * @property fieldName Field name (current name, or the extraction-time snapshot if the field was removed)
 * @property type NUMBER or CURRENCY
 * @property unit ISO 4217 code for CURRENCY, free-form for NUMBER; null when the values carry no unit
 * @property sum Sum of the values
 * @property count Number of values summed (one per capture)
 * @property min Smallest value
 * @property max Largest value
 * @property latest Value of the most recent matching capture (by capture time)
 */
data class DataTotal(
    val fieldName: String,
    val type: RuleField.FieldType,
    val unit: String?,
    val sum: Double,
    val count: Int,
    val min: Double,
    val max: Double,
    val latest: Double,
) {
    /** Mean value; [count] is at least 1 for every total the repository emits. */
    val average: Double get() = if (count == 0) 0.0 else sum / count
}
