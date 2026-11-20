package dev.gaferneira.notificapp.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Room entity representing a single extracted field value.
 *
 * Enables efficient type-specific filtering of extracted data.
 * Supplements the JSON extracted_data in rule_executions table.
 *
 * @property id Unique identifier for this value
 * @property ruleExecutionId Foreign key to the parent rule execution
 * @property ruleFieldId Foreign key to the field definition; `NULL` once the field was removed
 *   (`ON DELETE SET NULL`) so the value survives
 * @property fieldName Snapshot of the field's name at extraction time
 * @property fieldType Snapshot of the field's `FieldType` enum name at extraction time
 * @property valueText String value for STRING/CURRENCY types
 * @property valueNumber Numeric value for NUMBER type
 * @property valueEpochDay `LocalDate.toEpochDay()` for DATE type (zone-independent calendar day)
 * @property valueUnit Unit of the quantity: ISO 4217 code for CURRENCY, free-form for NUMBER, `NULL` otherwise
 */
@Entity(
    tableName = "extracted_field_values",
    foreignKeys = [
        ForeignKey(
            entity = RuleExecutionEntity::class,
            parentColumns = ["id"],
            childColumns = ["rule_execution_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RuleFieldEntity::class,
            parentColumns = ["id"],
            childColumns = ["rule_field_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["rule_execution_id"]), // For querying values by execution
        Index(value = ["rule_field_id", "value_number"]), // By field (leading column) and numeric range queries
        Index(value = ["rule_field_id", "value_epoch_day"]), // By field and date range queries
    ],
)
@Serializable
internal data class ExtractedFieldValueEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "rule_execution_id")
    val ruleExecutionId: String,

    @ColumnInfo(name = "rule_field_id")
    val ruleFieldId: String?,

    @ColumnInfo(name = "field_name")
    val fieldName: String,

    @ColumnInfo(name = "field_type")
    val fieldType: String,

    @ColumnInfo(name = "value_text")
    val valueText: String?,

    @ColumnInfo(name = "value_number")
    val valueNumber: Double?,

    @ColumnInfo(name = "value_epoch_day")
    val valueEpochDay: Long?,

    @ColumnInfo(name = "value_unit")
    val valueUnit: String? = null,
)
