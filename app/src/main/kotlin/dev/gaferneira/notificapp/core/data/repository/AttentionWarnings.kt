package dev.gaferneira.notificapp.core.data.repository

import dev.gaferneira.notificapp.core.data.local.dao.QuietRuleRow
import dev.gaferneira.notificapp.core.data.local.dao.RuleOutcomesRow
import dev.gaferneira.notificapp.core.data.local.dao.UnmonitoredTargetRow
import dev.gaferneira.notificapp.core.data.local.mapper.RuleExecutionMapper
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.AttentionItem
import dev.gaferneira.notificapp.domain.model.RuleActivity
import dev.gaferneira.notificapp.domain.model.preferences.MutedWarning
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

/** Days since the rule was last saved, at least 1 and capped at the 30-day quiet window. */
internal fun QuietRuleRow.toQuietItem(nowMillis: Long): AttentionItem.QuietRule {
    val days = ((nowMillis - lastSavedAt) / AttentionThresholds.DAY_MILLIS).coerceIn(1L, AttentionThresholds.QUIET_WINDOW_DAYS)
    return AttentionItem.QuietRule(ruleId, ruleName, days.toInt())
}

/** Whole days in dry run (counted from the last save), at least [AttentionThresholds.DRY_RUN_DAYS]. */
internal fun QuietRuleRow.toDryRunItem(nowMillis: Long): AttentionItem.LongDryRun {
    val days = ((nowMillis - lastSavedAt) / AttentionThresholds.DAY_MILLIS).coerceAtLeast(AttentionThresholds.DRY_RUN_DAYS)
    return AttentionItem.LongDryRun(ruleId, ruleName, days.toInt())
}

/** One item per rule, listing its unmonitored apps by name (rows arrive ordered; the first row names the rule). */
internal fun unmonitoredAppItems(rows: List<UnmonitoredTargetRow>): List<AttentionItem.UnmonitoredApp> = rows
    .groupBy { it.ruleId }
    .map { (ruleId, ruleRows) ->
        AttentionItem.UnmonitoredApp(ruleId, ruleRows.first().ruleName, ruleRows.map { it.appName }.distinct().toImmutableList())
    }

/**
 * Rules that matched strictly more than [AttentionThresholds.BROAD_SHARE] of [totalNotifications]. Nothing is
 * flagged below [AttentionThresholds.BROAD_MIN_NOTIFICATIONS] notifications. Rows with a deleted rule (null id) are ignored.
 */
internal fun tooBroadItems(runCounts: List<RuleActivity>, totalNotifications: Int): List<AttentionItem.TooBroad> {
    if (totalNotifications < AttentionThresholds.BROAD_MIN_NOTIFICATIONS) return emptyList()
    return runCounts.mapNotNull { row ->
        val ruleId = row.ruleId ?: return@mapNotNull null
        if (row.runCount.toDouble() / totalNotifications <= AttentionThresholds.BROAD_SHARE) return@mapNotNull null
        AttentionItem.TooBroad(
            ruleId = ruleId,
            ruleName = row.ruleName,
            matched = row.runCount,
            total = totalNotifications,
            percent = (row.runCount * 100.0 / totalNotifications).roundToInt(),
        )
    }.sortedWith(compareByDescending<AttentionItem.TooBroad> { it.matched }.thenBy { it.ruleName })
}

/** Rules with at least [AttentionThresholds.FAILURE_MIN_COUNT] failed action outcomes in [rows]; deleted rules are ignored. */
internal fun failingActionItems(rows: List<RuleOutcomesRow>): List<AttentionItem.FailingActions> {
    val failures = mutableMapOf<String, Int>()
    val names = mutableMapOf<String, String>()
    rows.forEach { row ->
        val ruleId = row.ruleId ?: return@forEach
        val failed = RuleExecutionMapper.decodeActionResults(row.actionResults).count { it.outcome == ActionOutcome.FAILED }
        if (failed > 0) {
            failures[ruleId] = (failures[ruleId] ?: 0) + failed
            names[ruleId] = row.ruleName
        }
    }
    return failures
        .filterValues { it >= AttentionThresholds.FAILURE_MIN_COUNT }
        .map { (ruleId, count) -> AttentionItem.FailingActions(ruleId, names.getValue(ruleId), count) }
        .sortedWith(compareByDescending<AttentionItem.FailingActions> { it.failures }.thenBy { it.ruleName })
}

/** [items] split into those shown and those hidden by an active mute at [nowMillis]; expired mutes no longer hide anything. */
internal fun partitionByMutes(
    items: List<AttentionItem>,
    mutes: List<MutedWarning>,
    nowMillis: Long,
): Pair<List<AttentionItem>, List<AttentionItem>> {
    val active = mutes.filter { it.isActiveAt(nowMillis) }.mapTo(mutableSetOf()) { it.type to it.ruleId }
    return items.partition { (it.type.name to it.ruleId) !in active }
}
