package dev.gaferneira.notificapp.features.ruletrace.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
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
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiEvent
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiState
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.Verdict
import dev.gaferneira.notificapp.features.ruletrace.domain.ActionsBasis
import dev.gaferneira.notificapp.features.ruletrace.domain.StepOutcome
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStepKind
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Rule
import org.junit.Test

/**
 * Stateless rule trace screen driven by fake [UiState]. Strings come from resources so the tests are
 * locale-independent; trace assembly and the ViewModel have their own unit tests.
 */
class RuleTraceScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    private val events = mutableListOf<UiEvent>()

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private fun setContent(uiState: UiState) {
        composeRule.setContent {
            NotificappTheme {
                RuleTraceScreenContent(uiState = uiState, onEvent = { events += it })
            }
        }
    }

    // region Builders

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

    private val paymentLeaf = leaf("c1", "Payment", SeenValue.Text(MatchingCondition.TITLE, "Pago recibido"), StepOutcome.FAILED)
    private val eurLeaf = leaf("c2", "EUR", null, StepOutcome.NOT_EVALUATED)
    private val failingNodes = listOf(ConditionNodeUi.Group(null, ConditionCombinator.ALL, 0, StepOutcome.FAILED), paymentLeaf, eurLeaf)
    private val passingNodes = listOf(leaf("c1", "Pago", SeenValue.Text(MatchingCondition.TITLE, "Pago recibido"), StepOutcome.PASSED, depth = 0))

    private val source = SourceNotification("com.example.bank", "Bank", "Pago recibido", 1_700_000_000_000L)

    private fun steps(
        ruleState: TraceStepUi.RuleState = TraceStepUi.RuleState(isActive = true, dryRun = false),
        scope: TraceStepUi.AppScope = TraceStepUi.AppScope(RuleSummary.AppScope.AllApps, "Bank", included = true),
        extraction: TraceStepUi.Extraction = TraceStepUi.Extraction(null, contentRedacted = false, outcome = StepOutcome.NOT_EVALUATED, blockedBy = null),
        conditions: TraceStepUi.Conditions = TraceStepUi.Conditions(passingNodes, StepOutcome.PASSED, blockedBy = null),
        actions: TraceStepUi.Actions = TraceStepUi.Actions(ActionsBasis.PLANNED, emptyList(), StepOutcome.PASSED, blockedBy = null),
    ) = listOf(TraceStepUi.Captured("Bank", appMonitored = true, monitoringPaused = false), ruleState, scope, extraction, conditions, actions)

    private fun loaded(
        verdict: Verdict,
        steps: List<TraceStepUi> = steps(),
        expanded: Set<TraceStepKind> = emptySet(),
        redacted: Boolean = false,
        ruleChanged: Boolean = false,
    ) = UiState(
        loadStatus = LoadStatus.LOADED,
        ruleName = "Bank payments",
        verdict = verdict,
        contentRedacted = redacted,
        ruleChangedSinceNotification = ruleChanged,
        steps = steps,
        source = source,
        expanded = expanded,
    )

    private val conditionFailed = loaded(
        verdict = Verdict.ConditionsFailed(condition = paymentLeaf.condition, noneMatched = false),
        steps = steps(
            conditions = TraceStepUi.Conditions(failingNodes, StepOutcome.FAILED, blockedBy = null),
            actions = TraceStepUi.Actions(ActionsBasis.NOT_MATCHED, emptyList(), StepOutcome.NOT_EVALUATED, blockedBy = null),
        ),
        expanded = setOf(TraceStepKind.CONDITIONS),
    )

    private fun verdictNode(text: String, substring: Boolean = false) = composeRule.onNode(hasText(text, substring = substring) and hasAnyAncestor(hasTestTag(RuleTraceTestTags.VERDICT)), useUnmergedTree = true)

    /** The first match: a summary and a detail line can share the same wording. */
    private fun inStep(kind: TraceStepKind, text: String, substring: Boolean = false) = composeRule.onAllNodes(
        hasText(text, substring = substring) and hasAnyAncestor(hasTestTag(RuleTraceTestTags.step(kind))),
        useUnmergedTree = true,
    ).onFirst()

    private fun outcomeBadge(kind: TraceStepKind, outcomeLabelRes: Int) = composeRule.onAllNodes(
        hasContentDescription(str(outcomeLabelRes)) and hasAnyAncestor(hasTestTag(RuleTraceTestTags.step(kind))),
        useUnmergedTree = true,
    ).onFirst()

    private fun SemanticsNodeInteraction.clickAndExpect(event: UiEvent) {
        performClick()
        events shouldContainExactly listOf(event)
    }

    // endregion

    // region Verdict

    @Test
    fun verdictRuleOff() {
        setContent(loaded(Verdict.RuleOff))

        verdictNode(str(R.string.rule_trace_verdict_rule_off)).assertIsDisplayed()
    }

    @Test
    fun verdictAppExcluded() {
        setContent(loaded(Verdict.AppExcluded))

        verdictNode(str(R.string.rule_trace_verdict_app_excluded)).assertIsDisplayed()
    }

    @Test
    fun verdictConditionsFailedNamesTheFailingCondition() {
        setContent(conditionFailed)

        val prefix = str(R.string.rule_trace_verdict_condition_unknown).substringBefore(":")
        verdictNode("$prefix:", substring = true).assertIsDisplayed()
        verdictNode("Payment", substring = true).assertIsDisplayed()
    }

    @Test
    fun verdictConditionsFailedWithoutAKnownConditionIsGeneric() {
        setContent(loaded(Verdict.ConditionsFailed(condition = null, noneMatched = false)))

        verdictNode(str(R.string.rule_trace_verdict_condition_unknown)).assertIsDisplayed()
    }

    @Test
    fun verdictNoneMatchedForAnyLogic() {
        setContent(loaded(Verdict.ConditionsFailed(condition = null, noneMatched = true)))

        verdictNode(str(R.string.rule_trace_verdict_none_matched)).assertIsDisplayed()
    }

    @Test
    fun verdictMatchedAndRan() {
        setContent(loaded(Verdict.Ran))

        verdictNode(str(R.string.rule_trace_verdict_ran)).assertIsDisplayed()
    }

    @Test
    fun verdictDryRun() {
        setContent(loaded(Verdict.DryRun))

        verdictNode(str(R.string.rule_trace_verdict_dry_run)).assertIsDisplayed()
    }

    @Test
    fun verdictActionFailed() {
        setContent(loaded(Verdict.ActionFailed))

        verdictNode(str(R.string.rule_trace_verdict_action_failed)).assertIsDisplayed()
    }

    @Test
    fun verdictInconclusiveWhenTheTextWasRemoved() {
        setContent(loaded(Verdict.Inconclusive, redacted = true))

        verdictNode(str(R.string.rule_trace_verdict_inconclusive)).assertIsDisplayed()
    }

    @Test
    fun verdictSubtitleSeparatesRuleAndAppWithSpaces() {
        setContent(loaded(Verdict.Ran))

        verdictNode("Bank payments · Bank").assertIsDisplayed()
    }

    // endregion

    // region Banners

    @Test
    fun redactedBannerShowsOnlyWhenContentWasRemoved() {
        setContent(loaded(Verdict.Inconclusive, redacted = true))

        composeRule.onNodeWithText(str(R.string.rule_trace_notice_redacted)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.rule_trace_notice_rule_changed)).assertCountEquals(0)
    }

    @Test
    fun ruleChangedBannerShowsOnlyWhenTheRuleWasEdited() {
        setContent(loaded(Verdict.Ran, ruleChanged = true))

        composeRule.onNodeWithText(str(R.string.rule_trace_notice_rule_changed)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.rule_trace_notice_redacted)).assertCountEquals(0)
    }

    @Test
    fun noBannersForAnUntouchedRule() {
        setContent(loaded(Verdict.Ran))

        composeRule.onAllNodesWithText(str(R.string.rule_trace_notice_redacted)).assertCountEquals(0)
        composeRule.onAllNodesWithText(str(R.string.rule_trace_notice_rule_changed)).assertCountEquals(0)
    }

    // endregion

    // region Timeline

    @Test
    fun timelineShowsTheSixStepsInOrderWithTheirSummaries() {
        setContent(conditionFailed)

        TraceStepKind.entries.forEach { composeRule.onNodeWithTag(RuleTraceTestTags.step(it)).assertExists() }
        inStep(TraceStepKind.CAPTURED, str(R.string.rule_trace_summary_captured, "Bank")).assertExists()
        inStep(TraceStepKind.RULE_STATE, str(R.string.rule_trace_summary_rule_on)).assertExists()
        inStep(TraceStepKind.APP_SCOPE, str(R.string.rule_trace_summary_app_included, "Bank")).assertExists()
        inStep(TraceStepKind.EXTRACTION, str(R.string.rule_trace_summary_not_checked)).assertExists()
        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_summary_conditions_failed)).assertExists()
        inStep(TraceStepKind.ACTIONS, str(R.string.rule_trace_summary_not_checked)).assertExists()
    }

    @Test
    fun stepBadgesAnnounceTheirOutcome() {
        setContent(conditionFailed)

        outcomeBadge(TraceStepKind.RULE_STATE, R.string.rule_trace_outcome_passed).assertExists()
        outcomeBadge(TraceStepKind.CONDITIONS, R.string.rule_trace_outcome_failed).assertExists()
        outcomeBadge(TraceStepKind.EXTRACTION, R.string.rule_trace_outcome_not_evaluated).assertExists()
        outcomeBadge(TraceStepKind.ACTIONS, R.string.rule_trace_outcome_not_evaluated).assertExists()
    }

    @Test
    fun ruleOffStepFailsAndLaterStepsAreMarkedAsNotRunning() {
        val off = steps(
            ruleState = TraceStepUi.RuleState(isActive = false, dryRun = false),
            extraction = TraceStepUi.Extraction(null, contentRedacted = false, outcome = StepOutcome.NOT_EVALUATED, blockedBy = TraceStepKind.RULE_STATE),
            conditions = TraceStepUi.Conditions(passingNodes, StepOutcome.PASSED, blockedBy = TraceStepKind.RULE_STATE),
            actions = TraceStepUi.Actions(ActionsBasis.PLANNED, emptyList(), StepOutcome.NOT_EVALUATED, blockedBy = TraceStepKind.RULE_STATE),
        )
        setContent(loaded(Verdict.RuleOff, steps = off))

        outcomeBadge(TraceStepKind.RULE_STATE, R.string.rule_trace_outcome_failed).assertExists()
        inStep(TraceStepKind.RULE_STATE, str(R.string.rule_trace_summary_rule_off)).assertExists()
        val blocked = str(R.string.rule_trace_blocked, str(R.string.rule_trace_gate_rule_state))
        inStep(TraceStepKind.CONDITIONS, blocked).assertExists()
        inStep(TraceStepKind.ACTIONS, blocked).assertExists()
        inStep(TraceStepKind.EXTRACTION, blocked).assertExists()
    }

    @Test
    fun excludedAppShowsTheScopeGateOnLaterSteps() {
        val excluded = steps(
            scope = TraceStepUi.AppScope(RuleSummary.AppScope.AllApps, "Bank", included = false),
            conditions = TraceStepUi.Conditions(passingNodes, StepOutcome.PASSED, blockedBy = TraceStepKind.APP_SCOPE),
        )
        setContent(loaded(Verdict.AppExcluded, steps = excluded))

        inStep(TraceStepKind.APP_SCOPE, str(R.string.rule_trace_summary_app_excluded, "Bank")).assertExists()
        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_blocked, str(R.string.rule_trace_gate_app_scope))).assertExists()
    }

    @Test
    fun dryRunStepSummaryAndRecordOnlyActions() {
        val dry = steps(
            ruleState = TraceStepUi.RuleState(isActive = true, dryRun = true),
            actions = TraceStepUi.Actions(ActionsBasis.RECORD_ONLY, emptyList(), StepOutcome.PASSED, blockedBy = null),
        )
        setContent(loaded(Verdict.DryRun, steps = dry))

        inStep(TraceStepKind.RULE_STATE, str(R.string.rule_trace_summary_rule_dry_run)).assertExists()
        inStep(TraceStepKind.ACTIONS, str(R.string.rule_trace_summary_actions_record_only)).assertExists()
    }

    @Test
    fun detailsAreHiddenUntilAStepIsExpanded() {
        setContent(conditionFailed.copy(expanded = emptySet()))

        composeRule.onAllNodesWithText(str(R.string.rule_trace_seen_text, "Pago recibido")).assertCountEquals(0)
    }

    @Test
    fun clickingAStepHeaderTogglesIt() {
        setContent(conditionFailed.copy(expanded = emptySet()))

        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_step_conditions)).clickAndExpect(UiEvent.OnStepToggled(TraceStepKind.CONDITIONS))
    }

    // endregion

    // region Step details

    @Test
    fun failingConditionStepIsExpandedWithWhatTheNotificationHad() {
        setContent(conditionFailed)

        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_group_all)).assertExists()
        inStep(TraceStepKind.CONDITIONS, "Payment", substring = true).assertExists()
        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_seen_text, "Pago recibido")).assertExists()
    }

    @Test
    fun conditionsAfterTheFailureAreNotEvaluated() {
        setContent(conditionFailed)

        inStep(TraceStepKind.CONDITIONS, "EUR", substring = true).assertExists()
        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_seen_not_checked)).assertExists()
        outcomeBadge(TraceStepKind.CONDITIONS, R.string.rule_trace_outcome_not_evaluated).assertExists()
    }

    @Test
    fun conditionWithRemovedTextIsUnavailableNotFailed() {
        val unavailable = leaf("c1", "Payment", SeenValue.Unavailable, StepOutcome.INFO, depth = 0)
        val state = loaded(
            Verdict.Inconclusive,
            steps = steps(conditions = TraceStepUi.Conditions(listOf(unavailable), StepOutcome.INFO, blockedBy = null)),
            expanded = setOf(TraceStepKind.CONDITIONS),
            redacted = true,
        )
        setContent(state)

        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_seen_unavailable)).assertExists()
        inStep(TraceStepKind.CONDITIONS, str(R.string.rule_trace_summary_conditions_unavailable)).assertExists()
    }

    @Test
    fun extractionWarningShowsTheReasonAndTheValueThatWorked() {
        val fields = listOf(
            ExtractedFieldUi("f1", "Amount", "12,50 EUR", failure = null, failureMessage = null),
            ExtractedFieldUi("f2", "Merchant", null, UiText.DynamicString("Start anchor \"from\" not found"), "Start anchor not found"),
        )
        val state = loaded(
            Verdict.Ran,
            steps = steps(extraction = TraceStepUi.Extraction(fields, contentRedacted = false, outcome = StepOutcome.WARNING, blockedBy = null)),
            expanded = setOf(TraceStepKind.EXTRACTION),
        )
        setContent(state)

        outcomeBadge(TraceStepKind.EXTRACTION, R.string.rule_trace_outcome_warning).assertExists()
        inStep(TraceStepKind.EXTRACTION, str(R.string.rule_trace_summary_extraction_count, 1, 2)).assertExists()
        inStep(TraceStepKind.EXTRACTION, "Amount").assertExists()
        inStep(TraceStepKind.EXTRACTION, "12,50 EUR").assertExists()
        inStep(TraceStepKind.EXTRACTION, "Merchant").assertExists()
        inStep(TraceStepKind.EXTRACTION, "Start anchor \"from\" not found").assertExists()
    }

    @Test
    fun extractionThatDidNotRunSaysSo() {
        setContent(conditionFailed.copy(expanded = setOf(TraceStepKind.EXTRACTION)))

        inStep(TraceStepKind.EXTRACTION, str(R.string.rule_trace_extraction_not_run)).assertExists()
    }

    @Test
    fun recordedActionsShowTheirOutcomes() {
        val actions = TraceStepUi.Actions(
            ActionsBasis.RECORDED,
            listOf(
                ActionLineUi(ActionType.SAVE_DATA, ActionOutcome.SUCCESS, null),
                ActionLineUi(ActionType.DISMISS_NOTIFICATION, ActionOutcome.FAILED, null),
            ),
            StepOutcome.PASSED,
            blockedBy = null,
        )
        setContent(loaded(Verdict.ActionFailed, steps = steps(actions = actions), expanded = setOf(TraceStepKind.ACTIONS)))

        inStep(TraceStepKind.ACTIONS, str(R.string.rule_trace_summary_actions_recorded)).assertExists()
        inStep(TraceStepKind.ACTIONS, str(R.string.rule_trace_action_success)).assertExists()
        inStep(TraceStepKind.ACTIONS, str(R.string.rule_trace_action_failed)).assertExists()
    }

    @Test
    fun plannedActionsWouldRun() {
        val actions = TraceStepUi.Actions(
            ActionsBasis.PLANNED,
            listOf(ActionLineUi(ActionType.DISMISS_NOTIFICATION, null, null)),
            StepOutcome.PASSED,
            blockedBy = null,
        )
        setContent(loaded(Verdict.Ran, steps = steps(actions = actions), expanded = setOf(TraceStepKind.ACTIONS)))

        // "Would run" is both the step summary and the action line's outcome
        composeRule.onAllNodes(
            hasText(str(R.string.rule_trace_action_would_run)) and hasAnyAncestor(hasTestTag(RuleTraceTestTags.step(TraceStepKind.ACTIONS))),
            useUnmergedTree = true,
        ).assertCountEquals(2)
    }

    @Test
    fun sourceCardShowsTheCheckedNotification() {
        setContent(conditionFailed)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(RuleTraceTestTags.SOURCE))
        composeRule.onNodeWithTag(RuleTraceTestTags.SOURCE).assertIsDisplayed()
        composeRule.onNode(hasText(str(R.string.rule_trace_section_source).uppercase())).assertExists()
        composeRule.onNode(hasText("Bank") and hasAnyAncestor(hasTestTag(RuleTraceTestTags.SOURCE)), useUnmergedTree = true).assertExists()
        composeRule.onNode(hasText("Pago recibido") and hasAnyAncestor(hasTestTag(RuleTraceTestTags.SOURCE)), useUnmergedTree = true).assertExists()
    }

    // endregion

    // region Actions and states

    @Test
    fun shareSendsTheTraceTextWithoutNotificationContent() {
        setContent(conditionFailed)

        composeRule.onNodeWithTag(RuleTraceTestTags.SHARE).performClick()

        events.size shouldBe 1
        val share = events.single().shouldBeInstanceOf<UiEvent.OnShareClicked>()
        share.text shouldStartWith "Notificapp rule check"
        (share.text.contains("Pago recibido")) shouldBe false
    }

    @Test
    fun editRuleSendsEditEvent() {
        setContent(conditionFailed)

        composeRule.onNodeWithTag(RuleTraceTestTags.EDIT).clickAndExpect(UiEvent.OnEditRuleClicked)
    }

    @Test
    fun backSendsBackEvent() {
        setContent(conditionFailed)

        composeRule.onNode(hasContentDescription(str(R.string.rule_trace_back))).clickAndExpect(UiEvent.OnBackClicked)
    }

    @Test
    fun loadingShowsNoTraceNorActions() {
        setContent(UiState(loadStatus = LoadStatus.LOADING))

        composeRule.onNodeWithTag(RuleTraceTestTags.SKELETON).assertIsDisplayed()
        composeRule.onNode(hasContentDescription(str(R.string.rule_trace_loading_cd))).assertExists()
        composeRule.onAllNodesWithTag(RuleTraceTestTags.VERDICT).assertCountEquals(0)
        composeRule.onAllNodesWithTag(RuleTraceTestTags.SHARE).assertCountEquals(0)
        composeRule.onAllNodesWithTag(RuleTraceTestTags.EDIT).assertCountEquals(0)
    }

    @Test
    fun errorShowsMessageAndRetrySendsRetry() {
        setContent(UiState(loadStatus = LoadStatus.ERROR))

        composeRule.onNodeWithTag(RuleTraceTestTags.LOAD_ERROR).assertIsDisplayed()
        composeRule.onAllNodesWithTag(RuleTraceTestTags.NOT_FOUND).assertCountEquals(0)
        composeRule.onNodeWithText(str(R.string.rule_trace_error_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.rule_trace_error_message)).assertIsDisplayed()
        composeRule.onAllNodesWithTag(RuleTraceTestTags.SHARE).assertCountEquals(0)
        composeRule.onNodeWithText(str(R.string.rule_trace_retry)).clickAndExpect(UiEvent.OnRetryClicked)
    }

    @Test
    fun missingRuleShowsNotFoundAndGoBackSendsBack() {
        setContent(UiState(loadStatus = LoadStatus.RULE_NOT_FOUND))

        composeRule.onNodeWithTag(RuleTraceTestTags.NOT_FOUND).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.rule_trace_retry)).assertCountEquals(0)
        composeRule.onNodeWithText(str(R.string.rule_trace_rule_missing_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.rule_trace_go_back)).clickAndExpect(UiEvent.OnBackClicked)
    }

    @Test
    fun missingNotificationShowsNotFound() {
        setContent(UiState(loadStatus = LoadStatus.NOTIFICATION_NOT_FOUND))

        composeRule.onNodeWithTag(RuleTraceTestTags.NOT_FOUND).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.rule_trace_notification_missing_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.rule_trace_notification_missing_message)).assertIsDisplayed()
    }

    // endregion
}
