package dev.gaferneira.notificapp.domain.model

/**
 * One frequent text value of a STRING field across the records matching a Data Browser filter,
 * e.g. merchant "ICA" captured 9 times.
 *
 * @property fieldName Field name (current name, or the extraction-time snapshot if the field was removed)
 * @property value The text value, exactly as extracted
 * @property count Number of matching captures holding this value for the field
 */
data class DataTopValue(
    val fieldName: String,
    val value: String,
    val count: Int,
)
