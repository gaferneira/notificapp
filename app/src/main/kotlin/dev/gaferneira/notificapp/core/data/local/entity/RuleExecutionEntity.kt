package dev.gaferneira.notificapp.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Room entity representing a rule execution (when a rule matches a notification).
 *
 * Stores a per-action snapshot (type + outcome) for audit and history purposes. The values extracted by
 * the match live in `extracted_field_values` (one typed row per field), not in this table.
 *
 * @property id Unique identifier for this execution
 * @property notificationId Foreign key to the matched notification; `NULL` once retention removed the
 *   notification (`ON DELETE SET NULL`): captured data outlives the raw notification
 * @property packageName Snapshot of the source app's package at capture time (the notification may be gone)
 * @property appName Snapshot of the source app's display name at capture time
 * @property notificationTimestamp Snapshot of the notification's capture time (epoch millis)
 * @property notificationUtcOffsetMinutes Snapshot of the notification's UTC offset at capture, in minutes
 * @property ruleId Foreign key to the rule that matched; `NULL` once the rule was deleted
 *   (`ON DELETE SET NULL`) so the execution history survives
 * @property ruleName Snapshot of the rule's name at execution time, shown when [ruleId] is `NULL`
 * @property actionResults JSON list of `{actionId, type, outcome?, reason?}` (see `ActionResultDto`), one per
 *   enabled action at execution time; type is snapshotted so history survives editing the rule
 * @property wasDryRun Snapshot of the rule's dry-run flag at match time
 */
@Entity(
    tableName = "rule_executions",
    foreignKeys = [
        ForeignKey(
            entity = NotificationEntity::class,
            parentColumns = ["id"],
            childColumns = ["notification_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = RuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["rule_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["notification_id"]), // For querying executions by notification
        Index(value = ["rule_id", "created_at"]), // Executions by rule (also serves rule_id-only lookups), newest first
        Index(value = ["was_dry_run", "created_at"]), // Insights/data browser: live executions in a time window
        Index(value = ["created_at"]), // Time-only queries without was_dry_run (history list, retention purge)
        Index(value = ["package_name", "created_at"]), // Per-app filters/throttle lookback without the (possibly gone) notification
    ],
)
@Serializable
internal data class RuleExecutionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "notification_id")
    val notificationId: String?,

    @ColumnInfo(name = "rule_id")
    val ruleId: String?,

    @ColumnInfo(name = "rule_name")
    val ruleName: String,

    @ColumnInfo(name = "action_results", defaultValue = "'[]'")
    val actionResults: String = "[]", // JSON List<ActionResultDto>

    @ColumnInfo(name = "package_name", defaultValue = "''")
    val packageName: String = "",

    @ColumnInfo(name = "app_name", defaultValue = "''")
    val appName: String = "",

    @ColumnInfo(name = "notification_timestamp", defaultValue = "0")
    val notificationTimestamp: Long = 0L,

    @ColumnInfo(name = "notification_utc_offset_minutes", defaultValue = "0")
    val notificationUtcOffsetMinutes: Int = 0,

    @ColumnInfo(name = "was_dry_run", defaultValue = "0")
    val wasDryRun: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)
