package dev.gaferneira.notificapp.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * Window of the Insights dashboard, in local calendar days: a [Preset] look-back ending today, or a
 * [Custom] user-picked range. Days are inclusive on both ends.
 */
sealed interface InsightsPeriod {
    /** Number of local calendar days the window covers. */
    val dayCount: Int

    /** The last [days] local days, today included. */
    data class Preset(val days: Int) : InsightsPeriod {
        init {
            require(days > 0) { "days must be positive" }
        }

        override val dayCount: Int get() = days
    }

    /** Inclusive range of local days, as epoch days ([java.time.LocalDate.toEpochDay]); [startEpochDay] <= [endEpochDay]. */
    data class Custom(val startEpochDay: Long, val endEpochDay: Long) : InsightsPeriod {
        init {
            require(startEpochDay <= endEpochDay) { "start must not be after end" }
        }

        override val dayCount: Int get() = (endEpochDay - startEpochDay + 1).toInt()
    }

    companion object {
        val DAYS_7: InsightsPeriod = Preset(7)
        val DAYS_30: InsightsPeriod = Preset(30)
        val DAYS_90: InsightsPeriod = Preset(90)

        /** Quick options offered next to the custom range, shortest first. */
        val PRESETS: List<InsightsPeriod> = listOf(DAYS_7, DAYS_30, DAYS_90)
    }
}

/** Success / failed / skipped action counts for one [ActionType]. Suppressed outcomes count as skipped. */
@Immutable
data class OutcomeCounts(val success: Int = 0, val failed: Int = 0, val skipped: Int = 0)

/** What the Insights activity chart counts per day. */
enum class TrendMetric {
    /** Captured notifications. */
    NOTIFICATIONS,

    /** Notifications processed by at least one rule. */
    HANDLED,

    /** Non-dry-run rule executions. */
    RULE_RUNS,

    /** Failed action outcomes. */
    ACTIONS_FAILED,
}

/**
 * Action outcomes of one rule for one [ActionType] in the period. [ruleId] is null when the rule
 * was deleted; [ruleName] then falls back to the execution-time snapshot.
 */
@Immutable
data class ActionBreakdownRow(
    val type: ActionType,
    val ruleId: String?,
    val ruleName: String,
    val counts: OutcomeCounts,
)

/** Per-rule run count (non-dry-run executions) within the period. */
@Immutable
data class RuleActivity(val ruleId: String?, val ruleName: String, val runCount: Int)

/** Source app with its captured-notification count; [packageName] lets the UI open the app's notifications. */
@Immutable
data class AppActivity(val packageName: String, val appName: String, val count: Int)

/** Kinds of per-rule warnings in the Insights "Needs attention" list; each can be muted per rule. */
enum class WarningType {
    /** Enabled rule with no real run since it was last saved. */
    QUIET_RULE,

    /** Include-mode rule that targets an app that is no longer monitored. */
    UNMONITORED_APP,

    /** Rule left in dry run for a long time. */
    LONG_DRY_RUN,

    /** Rule that matches a large share of all notifications. */
    TOO_BROAD,

    /** Rule whose actions keep failing. */
    FAILING_ACTIONS,
}

/** How long a warning stays muted. */
enum class MuteDuration { THIRTY_DAYS, FOREVER }

/**
 * A per-rule warning. [type] and [ruleId] identify it (the key mutes use); the variant carries the
 * numbers its reason line shows.
 */
sealed interface AttentionItem {
    val type: WarningType
    val ruleId: String
    val ruleName: String

    /** Enabled rule with no real run since it was last saved; [quietDays] is the days since then, capped at the 30-day window. */
    @Immutable
    data class QuietRule(override val ruleId: String, override val ruleName: String, val quietDays: Int) : AttentionItem {
        override val type: WarningType get() = WarningType.QUIET_RULE
    }

    /** Include-mode rule targeting apps that are not monitored (not selected, or disabled); [apps] are their display names. */
    @Immutable
    data class UnmonitoredApp(override val ruleId: String, override val ruleName: String, val apps: ImmutableList<String>) : AttentionItem {
        override val type: WarningType get() = WarningType.UNMONITORED_APP
    }

    /** Rule in dry run for [days] days (counted from its last save, since dry run has no timestamp of its own). */
    @Immutable
    data class LongDryRun(override val ruleId: String, override val ruleName: String, val days: Int) : AttentionItem {
        override val type: WarningType get() = WarningType.LONG_DRY_RUN
    }

    /** Rule that matched [matched] of [total] notifications in the last 30 days ([percent] rounded). */
    @Immutable
    data class TooBroad(
        override val ruleId: String,
        override val ruleName: String,
        val matched: Int,
        val total: Int,
        val percent: Int,
    ) : AttentionItem {
        override val type: WarningType get() = WarningType.TOO_BROAD
    }

    /** Rule with [failures] failed action executions in the last 7 days. */
    @Immutable
    data class FailingActions(override val ruleId: String, override val ruleName: String, val failures: Int) : AttentionItem {
        override val type: WarningType get() = WarningType.FAILING_ACTIONS
    }
}

/** Lightweight rule reference (id + display name). */
@Immutable
data class RuleRef(val ruleId: String, val ruleName: String)

/**
 * Sum and count of one numeric/currency extraction field in one [unit]. Sums are per (field, unit),
 * so currencies and units are never mixed.
 */
@Immutable
data class FieldTotal(
    val ruleId: String?,
    val ruleName: String,
    val fieldId: String?,
    val fieldName: String,
    val fieldType: RuleField.FieldType,
    val sum: Double,
    val count: Int,
    val unit: String? = null,
)

/** At-a-glance health of one webhook: last delivery status/time and queued failed deliveries. */
@Immutable
data class WebhookHealth(
    val webhookId: String,
    val name: String,
    val lastStatus: WebhookDeliveryStatus,
    val lastDeliveryAt: Long?,
    val pendingRetries: Int,
)

/**
 * Aggregated dashboard data for one [InsightsPeriod]. Dry runs are always excluded.
 *
 * @property period The period this snapshot was computed for; the UI renders labels and the chart from it, not from the selected toggle
 * @property windowStart Inclusive epoch-millis start of the period (first local midnight); every count uses it
 * @property windowEnd Exclusive epoch-millis end of the period (local midnight after the last day); every count uses it
 * @property handledCount Notifications processed by at least one rule (the Inbox "Processed" list) in the period
 * @property trends Daily counts per [TrendMetric] for every local day of the period, oldest first, zero-filled;
 *   each series sums to the matching count above (rule runs match no tile)
 * @property topRules At most 5 rules by match count within the period
 * @property attentionItems Per-rule warnings that are not muted (quiet, unmonitored app, long dry run, too broad, failing actions); independent of the period
 * @property mutedItems Warnings that currently apply but are muted, so the user can review and unmute them
 * @property topApps At most 5 source apps by captured notifications within the period
 * @property hasAnyRules False when no rule exists at all (drives the global empty state)
 */
@Immutable
data class InsightsSummary(
    val period: InsightsPeriod,
    val windowStart: Long,
    val windowEnd: Long,
    val capturedCount: Int,
    val handledCount: Int,
    val actionsRunCount: Int,
    val actionsFailedCount: Int,
    val valuesExtractedCount: Int,
    val trends: ImmutableMap<TrendMetric, ImmutableList<TrendPoint>>,
    val fieldTotals: ImmutableList<FieldTotal>,
    val topRules: ImmutableList<RuleActivity>,
    val attentionItems: ImmutableList<AttentionItem>,
    val mutedItems: ImmutableList<AttentionItem>,
    val actionOutcomes: ImmutableMap<ActionType, OutcomeCounts>,
    val webhooks: ImmutableList<WebhookHealth>,
    val topApps: ImmutableList<AppActivity>,
    val hasAnyRules: Boolean,
)
