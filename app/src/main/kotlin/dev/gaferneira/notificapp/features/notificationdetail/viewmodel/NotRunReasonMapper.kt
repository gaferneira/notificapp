package dev.gaferneira.notificapp.features.notificationdetail.viewmodel

import dev.gaferneira.notificapp.domain.model.saveDataFields
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunReason
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunRuleUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.Verdict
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
