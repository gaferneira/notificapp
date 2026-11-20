package dev.gaferneira.notificapp.domain.model

import java.time.LocalDate

/**
 * One captured record of the Data Browser: a single rule execution together with every value it
 * extracted. This is the unit the browse/search surfaces display (one card per capture), as opposed
 * to [DataBrowserRow], which stays the per-value shape used by export.
 *
 * @property executionId The owning `RuleExecution.id`; identifies the record
 * @property notificationId The source `Notification.id`, for drill-down to its details; `null` once retention removed the notification
 * @property ruleName Name of the rule (current name, or the execution-time snapshot if the rule was deleted)
 * @property packageName Source app's package name
 * @property appName Source app's display name
 * @property createdAt When the rule execution occurred (epoch millis)
 * @property fields The extracted values of this execution, in extraction order
 */
data class DataRecord(
    val executionId: String,
    val notificationId: String?,
    val ruleName: String,
    val packageName: String,
    val appName: String,
    val createdAt: Long,
    val fields: List<DataRecordField>,
)

/** One extracted value of a [DataRecord]; mirrors the value part of [DataBrowserRow]. */
data class DataRecordField(
    val valueId: String,
    val name: String,
    val type: RuleField.FieldType,
    val valueText: String?,
    val valueNumber: Double?,
    val valueDate: LocalDate?,
    val unit: String? = null,
)

/** The field a record card emphasizes: the first CURRENCY or NUMBER field, else the first field. */
fun DataRecord.prominentField(): DataRecordField? = fields.firstOrNull {
    it.type == RuleField.FieldType.CURRENCY || it.type == RuleField.FieldType.NUMBER
} ?: fields.firstOrNull()
