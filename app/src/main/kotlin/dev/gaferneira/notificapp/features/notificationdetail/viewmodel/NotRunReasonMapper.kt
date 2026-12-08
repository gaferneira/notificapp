package dev.gaferneira.notificapp.features.notificationdetail.viewmodel

import dev.gaferneira.notificapp.core.extraction.ConditionTrace
import dev.gaferneira.notificapp.core.extraction.TraceOutcome
import dev.gaferneira.notificapp.domain.model.RuleSummary
import dev.gaferneira.notificapp.domain.model.appScope
import dev.gaferneira.notificapp.domain.model.saveDataFields
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunReason
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunRuleUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.Verdict
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStep
import dev.gaferneira.notificapp.features.ruletrace.domain.TracedRule
import dev.gaferneira.notificapp.features.ruletrace.viewmodel.RuleTraceUiMapper

/**
 * Turns a rule's trace into the one-line reason shown on the notification detail. The verdict comes from the
 * rule debugger's own mapper, so this screen and the trace screen always tell the same story.
 */
internal fun TracedRule.toNotRunUi(): NotRunRuleUi = NotRunRuleUi(
    ruleId = rule.id,
    ruleName = rule.name,
    reason = if (isWrongApp) {
        NotRunReason.WrongApp
    } else {
        when (val verdict = RuleTraceUiMapper.verdictFor(report, rule)) {
            Verdict.RuleOff -> NotRunReason.Off
            Verdict.AppExcluded -> NotRunReason.ExcludedApp
            is Verdict.ConditionsFailed -> NotRunReason.ConditionFailed(
                condition = verdict.condition,
                noneMatched = verdict.noneMatched,
                fieldNames = rule.saveDataFields().associate { it.id to it.name },
                otherConditions = (rule.conditions.size - 1).coerceAtLeast(0),
            )
            // It would run today. Nothing recorded it then, which is explained best by an edit since.
            Verdict.Ran, Verdict.DryRun -> NotRunReason.WouldMatchNow(ruleChanged = report.ruleChangedSinceNotification)
            Verdict.Inconclusive -> NotRunReason.Inconclusive
            // A recorded action failed: impossible without an execution, which a "didn't run" rule never has.
            Verdict.ActionFailed -> NotRunReason.Other
        }
    },
)

/** The not-run rules split for display: [listed] individually, [quiet] collapsed into one "N other rules" line. */
internal data class NotRunSplit(val listed: List<NotRunRuleUi>, val quiet: List<NotRunRuleUi>)

/**
 * Keeps the actionable rows and quiets the noise: a rule that applies to every app and simply did not match is
 * expected for almost any notification, so it only counts toward "N other rules". Everything else (matches now,
 * wrong app, scoped to this app, off, excluded...) stays listed. Both lists are ordered by [matchRatio], highest
 * first; equal ratios keep their incoming order (the sort is stable).
 */
internal fun List<TracedRule>.splitForNotRun(): NotRunSplit {
    val (quiet, listed) = partition { it.isUnscopedMiss() }
    return NotRunSplit(
        listed = listed.sortedByDescending { it.matchRatio() }.map { it.toNotRunUi() },
        quiet = quiet.sortedByDescending { it.matchRatio() }.map { it.toNotRunUi() },
    )
}

/**
 * Internal "% of match" (0.0..1.0, never shown): the share of the rule's leaf conditions that passed for this
 * notification, independent of rule state and app scope. A rule whose conditions match (it would run now) or that
 * has no conditions is 1.0. Conditions skipped by a short-circuit count as not passed.
 */
internal fun TracedRule.matchRatio(): Double {
    val children = report.steps.filterIsInstance<TraceStep.Conditions>().firstOrNull()?.trace?.children
    val outcomes = children?.flatMap { it.leafOutcomes() }.orEmpty()
    return when {
        report.matched || (children != null && outcomes.isEmpty()) -> 1.0
        outcomes.isEmpty() -> 0.0
        else -> outcomes.count { it == TraceOutcome.PASSED }.toDouble() / outcomes.size
    }
}

private fun ConditionTrace.leafOutcomes(): List<TraceOutcome> = when (this) {
    is ConditionTrace.Leaf -> listOf(outcome)
    is ConditionTrace.Group -> children.flatMap { it.leafOutcomes() }
}

private fun TracedRule.isUnscopedMiss(): Boolean = !isWrongApp &&
    rule.appScope() is RuleSummary.AppScope.AllApps &&
    RuleTraceUiMapper.verdictFor(report, rule) is Verdict.ConditionsFailed
