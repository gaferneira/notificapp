@file:Suppress("UnusedPrivateMember") // previews use a multi-preview annotation detekt cannot see through

package dev.gaferneira.notificapp.features.ruletrace.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleSummary
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.ActionLineUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.ConditionNodeUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.ExtractedFieldUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.LoadStatus
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.SeenValue
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.SourceNotification
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.TraceStepUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiState
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.Verdict
import dev.gaferneira.notificapp.features.ruletrace.domain.ActionsBasis
import dev.gaferneira.notificapp.features.ruletrace.domain.StepOutcome
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStepKind

/** Light, dark and 2x font scale. */
@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Font 2x", showBackground = true, fontScale = 2f)
private annotation class RuleTraceThemes

private fun leaf(id: String, value: String, seen: SeenValue?, outcome: StepOutcome, depth: Int = 1) = ConditionNodeUi.Leaf(
    condition = RuleCondition.ContentMatchCondition(
        id = id,
        condition = MatchingCondition.TITLE,
        operator = MatchingOperator.CONTAINS,
        values = listOf(value),
    ),
    seen = seen,
    depth = depth,
    outcome = outcome,
)

private val source = SourceNotification("com.example.bank", "Bank", "Pago recibido", 1_700_000_000_000L)

private fun failingConditions() = listOf(
    ConditionNodeUi.Group(null, ConditionCombinator.ALL, 0, StepOutcome.FAILED),
    leaf("c1", "Payment", SeenValue.Text(MatchingCondition.TITLE, "Pago recibido"), StepOutcome.FAILED),
    leaf("c2", "EUR", null, StepOutcome.NOT_EVALUATED),
)

private fun stateWith(verdict: Verdict, steps: List<TraceStepUi>, expanded: Set<TraceStepKind>, redacted: Boolean = false) = UiState(
    loadStatus = LoadStatus.LOADED,
    ruleName = "Bank payments",
    verdict = verdict,
    contentRedacted = redacted,
    ruleChangedSinceNotification = true,
    steps = steps,
    source = source,
    expanded = expanded,
)

private fun conditionFailedState() = stateWith(
    verdict = Verdict.ConditionsFailed(condition = (failingConditions()[1] as ConditionNodeUi.Leaf).condition, noneMatched = false),
    steps = listOf(
        TraceStepUi.Captured("Bank", appMonitored = true, monitoringPaused = false),
        TraceStepUi.RuleState(isActive = true, dryRun = false),
        TraceStepUi.AppScope(RuleSummary.AppScope.AllApps, "Bank", included = true),
        TraceStepUi.Extraction(null, contentRedacted = false, outcome = StepOutcome.NOT_EVALUATED, blockedBy = null),
        TraceStepUi.Conditions(failingConditions(), StepOutcome.FAILED, blockedBy = null),
        TraceStepUi.Actions(ActionsBasis.NOT_MATCHED, emptyList(), StepOutcome.NOT_EVALUATED, blockedBy = null),
    ),
    expanded = setOf(TraceStepKind.CONDITIONS),
)

private fun ranState() = stateWith(
    verdict = Verdict.Ran,
    steps = listOf(
        TraceStepUi.Captured("Bank", appMonitored = true, monitoringPaused = false),
        TraceStepUi.RuleState(isActive = true, dryRun = false),
        TraceStepUi.AppScope(RuleSummary.AppScope.AllApps, "Bank", included = true),
        TraceStepUi.Extraction(
            listOf(
                ExtractedFieldUi("f1", "Amount", "12,50 EUR", failure = null, failureMessage = null),
                ExtractedFieldUi("f2", "Merchant", null, UiText.DynamicString("Start anchor \"from\" not found"), "Start anchor not found"),
            ),
            contentRedacted = false,
            outcome = StepOutcome.WARNING,
            blockedBy = null,
        ),
        TraceStepUi.Conditions(
            listOf(leaf("c1", "Pago", SeenValue.Text(MatchingCondition.TITLE, "Pago recibido"), StepOutcome.PASSED, depth = 0)),
            StepOutcome.PASSED,
            blockedBy = null,
        ),
        TraceStepUi.Actions(
            ActionsBasis.RECORDED,
            listOf(ActionLineUi(ActionType.SAVE_DATA, ActionOutcome.SUCCESS, null), ActionLineUi(ActionType.DISMISS_NOTIFICATION, ActionOutcome.SUPPRESSED, null)),
            StepOutcome.PASSED,
            blockedBy = null,
        ),
    ),
    expanded = setOf(TraceStepKind.EXTRACTION, TraceStepKind.ACTIONS),
)

private fun ruleOffState() = stateWith(
    verdict = Verdict.RuleOff,
    steps = listOf(
        TraceStepUi.Captured("Bank", appMonitored = true, monitoringPaused = false),
        TraceStepUi.RuleState(isActive = false, dryRun = false),
        TraceStepUi.AppScope(RuleSummary.AppScope.AllApps, "Bank", included = true),
        TraceStepUi.Extraction(null, contentRedacted = false, outcome = StepOutcome.NOT_EVALUATED, blockedBy = TraceStepKind.RULE_STATE),
        TraceStepUi.Conditions(
            listOf(leaf("c1", "Pago", SeenValue.Text(MatchingCondition.TITLE, "Pago recibido"), StepOutcome.PASSED, depth = 0)),
            StepOutcome.PASSED,
            blockedBy = TraceStepKind.RULE_STATE,
        ),
        TraceStepUi.Actions(
            ActionsBasis.PLANNED,
            listOf(ActionLineUi(ActionType.DISMISS_NOTIFICATION, null, null)),
            StepOutcome.NOT_EVALUATED,
            blockedBy = TraceStepKind.RULE_STATE,
        ),
    ),
    expanded = setOf(TraceStepKind.RULE_STATE),
    redacted = true,
)

@Composable
private fun Host(state: UiState) {
    NotificappTheme { RuleTraceScreenContent(uiState = state, onEvent = {}) }
}

@RuleTraceThemes
@Composable
private fun ConditionFailedPreview() = Host(conditionFailedState())

@RuleTraceThemes
@Composable
private fun RanPreview() = Host(ranState())

@RuleTraceThemes
@Composable
private fun RuleOffPreview() = Host(ruleOffState())

@RuleTraceThemes
@Composable
private fun NotFoundPreview() = Host(UiState(loadStatus = LoadStatus.RULE_NOT_FOUND))

@RuleTraceThemes
@Composable
private fun ErrorPreview() = Host(UiState(loadStatus = LoadStatus.ERROR))

@RuleTraceThemes
@Composable
private fun LoadingPreview() = Host(UiState(loadStatus = LoadStatus.LOADING))
