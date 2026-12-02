package dev.gaferneira.notificapp.domain.repository

import dev.gaferneira.notificapp.domain.model.Rule
import kotlinx.coroutines.flow.Flow

/**
 * Repository for managing extraction rules.
 */
interface RuleRepository {

    /**
     * Observe all rules as a Flow.
     */
    fun observeAllRules(): Flow<List<Rule>>

    /**
     * Observe a single rule as a Flow. Emits `null` when the rule does not exist or is deleted.
     */
    fun observeRule(id: String): Flow<Rule?>

    /**
     * Get all rules.
     */
    suspend fun getAllRules(): Result<List<Rule>>

    /**
     * Get a specific rule by ID.
     */
    suspend fun getRule(id: String): Result<Rule?>

    /**
     * Fetch several rules at once (a fixed number of queries regardless of [ids] size).
     * Ids that no longer exist are simply absent from the result.
     */
    suspend fun getRules(ids: Collection<String>): Result<List<Rule>>

    /**
     * Get rules that apply to a specific app.
     */
    suspend fun getRulesForApp(packageName: String): Result<List<Rule>>

    /**
     * Save a new rule.
     */
    suspend fun saveRule(rule: Rule): Result<Unit>

    /**
     * Update an existing rule.
     */
    suspend fun updateRule(rule: Rule): Result<Unit>

    /**
     * Delete a rule.
     */
    suspend fun deleteRule(id: String): Result<Unit>

    /**
     * Delete several rules atomically (all or none), with the same cascade as [deleteRule].
     */
    suspend fun deleteRules(ids: Collection<String>): Result<Unit>

    /**
     * Enable or disable several rules atomically (all or none).
     */
    suspend fun setRulesActive(ids: Collection<String>, active: Boolean): Result<Unit>

    /**
     * Toggle a rule's active state.
     */
    suspend fun toggleRuleActive(id: String): Result<Unit>

    /**
     * Get count of rules.
     */
    suspend fun getRuleCount(): Result<Int>

    /**
     * Get count of active rules.
     */
    suspend fun getActiveRuleCount(): Result<Int>

    /**
     * Check whether background image [uri] is referenced by any `CREATE_ALARM` action's
     * background-image config other than the one identified by [excludingActionId].
     *
     * Used to decide whether it's safe to release a persistable URI permission when an alarm
     * action's background image changes or is removed - the same image may still be in use by
     * another alarm action.
     */
    suspend fun isImageUriReferencedByOtherAlarmAction(uri: String, excludingActionId: String): Result<Boolean>
}
