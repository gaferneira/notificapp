package dev.gaferneira.notificapp.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.gaferneira.notificapp.core.data.local.entity.ExtractedFieldValueEntity
import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleActionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleConditionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleExecutionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleFieldEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleTargetAppEntity
import dev.gaferneira.notificapp.core.data.local.entity.SelectedAppEntity
import dev.gaferneira.notificapp.core.data.local.entity.SuggestionDismissalEntity
import dev.gaferneira.notificapp.core.data.local.entity.WebhookEntity

/**
 * Bulk, table-level access used only by backup and restore. Reads are plain `SELECT *` (history is
 * read in keyset-paged chunks so a large history is never held in memory at once); writes are plain
 * inserts into emptied tables, so nothing here uses `REPLACE` (ADR 015).
 */
@Dao
internal interface BackupDao {

    // --- configuration reads ---

    @Query("SELECT * FROM rules ORDER BY id")
    suspend fun rules(): List<RuleEntity>

    @Query("SELECT * FROM rule_target_apps ORDER BY rule_id, package_name")
    suspend fun ruleTargetApps(): List<RuleTargetAppEntity>

    @Query("SELECT * FROM rule_conditions ORDER BY id")
    suspend fun ruleConditions(): List<RuleConditionEntity>

    @Query("SELECT * FROM rule_actions ORDER BY id")
    suspend fun ruleActions(): List<RuleActionEntity>

    @Query("SELECT * FROM rule_fields ORDER BY id")
    suspend fun ruleFields(): List<RuleFieldEntity>

    @Query("SELECT * FROM webhooks ORDER BY id")
    suspend fun webhooks(): List<WebhookEntity>

    @Query("SELECT * FROM selected_apps ORDER BY package_name")
    suspend fun selectedApps(): List<SelectedAppEntity>

    @Query("SELECT * FROM suggestion_dismissals ORDER BY package_name, normalized_title_key")
    suspend fun suggestionDismissals(): List<SuggestionDismissalEntity>

    // --- history reads (keyset pagination on the primary key) ---

    @Query("SELECT * FROM notifications WHERE id > :afterId ORDER BY id LIMIT :limit")
    suspend fun notificationsAfter(afterId: String, limit: Int): List<NotificationEntity>

    @Query("SELECT * FROM rule_executions WHERE id > :afterId ORDER BY id LIMIT :limit")
    suspend fun executionsAfter(afterId: String, limit: Int): List<RuleExecutionEntity>

    @Query("SELECT * FROM extracted_field_values WHERE id > :afterId ORDER BY id LIMIT :limit")
    suspend fun extractedValuesAfter(afterId: String, limit: Int): List<ExtractedFieldValueEntity>

    // --- counts ---

    @Query("SELECT COUNT(*) FROM rules")
    suspend fun ruleCount(): Int

    @Query("SELECT COUNT(*) FROM webhooks")
    suspend fun webhookCount(): Int

    @Query("SELECT COUNT(*) FROM selected_apps")
    suspend fun selectedAppCount(): Int

    @Query("SELECT COUNT(*) FROM notifications")
    suspend fun notificationCount(): Int

    @Query("SELECT COUNT(*) FROM rule_executions")
    suspend fun executionCount(): Int

    @Query("SELECT COUNT(*) FROM extracted_field_values")
    suspend fun extractedValueCount(): Int

    // --- wipe (children before parents) ---

    @Query("DELETE FROM extracted_field_values")
    suspend fun deleteExtractedValues()

    @Query("DELETE FROM rule_executions")
    suspend fun deleteExecutions()

    @Query("DELETE FROM notifications")
    suspend fun deleteNotifications()

    @Query("DELETE FROM webhook_deliveries")
    suspend fun deleteWebhookDeliveries()

    @Query("DELETE FROM rule_fields")
    suspend fun deleteRuleFields()

    @Query("DELETE FROM rule_actions")
    suspend fun deleteRuleActions()

    @Query("DELETE FROM rule_conditions")
    suspend fun deleteRuleConditions()

    @Query("DELETE FROM rule_target_apps")
    suspend fun deleteRuleTargetApps()

    @Query("DELETE FROM rules")
    suspend fun deleteRules()

    @Query("DELETE FROM webhooks")
    suspend fun deleteWebhooks()

    @Query("DELETE FROM selected_apps")
    suspend fun deleteSelectedApps()

    @Query("DELETE FROM suggestion_dismissals")
    suspend fun deleteSuggestionDismissals()

    // --- inserts (tables are emptied first, so a conflict is a corrupt backup and must abort) ---

    @Insert
    suspend fun insertRules(rows: List<RuleEntity>)

    @Insert
    suspend fun insertRuleTargetApps(rows: List<RuleTargetAppEntity>)

    @Insert
    suspend fun insertRuleConditions(rows: List<RuleConditionEntity>)

    @Insert
    suspend fun insertRuleActions(rows: List<RuleActionEntity>)

    @Insert
    suspend fun insertRuleFields(rows: List<RuleFieldEntity>)

    @Insert
    suspend fun insertWebhooks(rows: List<WebhookEntity>)

    @Insert
    suspend fun insertSelectedApps(rows: List<SelectedAppEntity>)

    @Insert
    suspend fun insertSuggestionDismissals(rows: List<SuggestionDismissalEntity>)

    @Insert
    suspend fun insertNotifications(rows: List<NotificationEntity>)

    @Insert
    suspend fun insertExecutions(rows: List<RuleExecutionEntity>)

    @Insert
    suspend fun insertExtractedValues(rows: List<ExtractedFieldValueEntity>)
}
