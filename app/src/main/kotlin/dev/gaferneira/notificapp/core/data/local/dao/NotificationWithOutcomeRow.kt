package dev.gaferneira.notificapp.core.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Embedded
import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity

/**
 * Read-only projection of the paged inbox queries: a notification plus aggregates over its
 * `rule_executions` rows. Not an entity; it adds no table or column.
 */
internal data class NotificationWithOutcomeRow(
    @Embedded val notification: NotificationEntity,
    @ColumnInfo(name = "execution_count") val executionCount: Int,
    @ColumnInfo(name = "live_execution_count") val liveExecutionCount: Int,
    @ColumnInfo(name = "has_failed_action") val hasFailedAction: Boolean,
)
