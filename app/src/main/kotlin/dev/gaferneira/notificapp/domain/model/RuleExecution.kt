package dev.gaferneira.notificapp.domain.model

/**
 * Domain model representing a rule execution.
 *
 * Captures when a rule matched a notification and what data was extracted. The extracted values
 * are loaded from the typed `extracted_field_values` rows; they are never written through this model.
 *
 * @property id Unique identifier for this execution
 * @property notificationId The matched notification, or `null` once retention removed it (the execution and its
 *   extracted values outlive the raw notification)
 * @property packageName Snapshot of the source app's package at capture time
 * @property appName Snapshot of the source app's display name at capture time
 * @property notificationTimestamp Snapshot of the notification's capture time (epoch millis)
 * @property notificationUtcOffsetMinutes Snapshot of the notification's UTC offset at capture, in minutes
 * @property ruleId The rule that matched, or `null` if that rule has since been deleted
 * @property ruleName Snapshot of the rule's name at execution time (survives rule deletion/rename)
 * @property extractedValues Values extracted by this execution, each carrying a snapshot of its field's
 *   name and type so it stays readable after the field is removed. Empty when not loaded.
 * @property actionResults The rule's enabled actions as they were at execution time, each with its type and
 *   outcome snapshotted (so history survives editing or deleting the action/rule), in rule order
 * @property wasDryRun Snapshot of the rule's dry-run flag at match time
 * @property createdAt When the execution occurred
 */
data class RuleExecution(
    val id: String,
    val notificationId: String?,
    val ruleId: String?,
    val ruleName: String,
    val packageName: String = "",
    val appName: String = "",
    val notificationTimestamp: Long = 0L,
    val notificationUtcOffsetMinutes: Int = 0,
    val actionResults: List<ActionResult> = emptyList(),
    val extractedValues: List<ExtractedFieldValue> = emptyList(),
    /** Snapshot of the rule's dry-run flag at match time - actions never ran when true */
    val wasDryRun: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
