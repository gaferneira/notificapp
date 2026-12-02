package dev.gaferneira.notificapp.features.ruletrace.viewmodel

import app.cash.turbine.test
import dev.gaferneira.notificapp.core.common.Failure
import dev.gaferneira.notificapp.core.extraction.ConditionTrace
import dev.gaferneira.notificapp.core.extraction.ConditionsTrace
import dev.gaferneira.notificapp.core.extraction.Observed
import dev.gaferneira.notificapp.core.extraction.TraceOutcome
import dev.gaferneira.notificapp.core.ui.navigation.NavigationHandler
import dev.gaferneira.notificapp.core.ui.navigation.Routes
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleSummary
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.ConditionNodeUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.LoadStatus
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.SeenValue
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.TraceStepUi
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiEffect
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.UiEvent
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.Verdict
import dev.gaferneira.notificapp.features.ruletrace.domain.ActionsBasis
import dev.gaferneira.notificapp.features.ruletrace.domain.RuleTraceFailure
import dev.gaferneira.notificapp.features.ruletrace.domain.RuleTraceReport
import dev.gaferneira.notificapp.features.ruletrace.domain.StepOutcome
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceRuleUseCase
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStep
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStepKind
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import dev.gaferneira.notificapp.testutil.fakes.FakeNotificationRepository
import dev.gaferneira.notificapp.testutil.fakes.FakeRuleRepository
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RuleTraceViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val traceRule = mockk<TraceRuleUseCase>()
    private val navigationHandler = mockk<NavigationHandler>()
    private val rule = createTestRule(id = "r1", name = "Bank payments")
    private val notification = createTestNotification(id = "n1", packageName = "com.bank", appName = "Bank", title = "Pago recibido")
    private val titleCondition = createTestCondition(id = "c1", condition = MatchingCondition.TITLE, operator = MatchingOperator.CONTAINS, value = "Payment")
    private val bodyCondition = createTestCondition(id = "c2", condition = MatchingCondition.TEXT_CONTENT, operator = MatchingOperator.CONTAINS, value = "EUR")

    private lateinit var viewModel: RuleTraceViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { navigationHandler.goBack() } returns Unit
        coEvery { navigationHandler.navigate(any()) } returns Unit
        viewModel = viewModel(FakeRuleRepository(listOf(rule)), FakeNotificationRepository(listOf(notification)))
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(rules: FakeRuleRepository, notifications: FakeNotificationRepository) = RuleTraceViewModel(traceRule, rules, notifications, navigationHandler)

    private fun conditionsTrace(outcome: TraceOutcome = TraceOutcome.FAILED) = ConditionsTrace(
        combinator = ConditionCombinator.ALL,
        children = listOf(
            ConditionTrace.Leaf(titleCondition, TraceOutcome.FAILED, Observed.Text(MatchingCondition.TITLE, "Pago recibido")),
            ConditionTrace.Leaf(bodyCondition, TraceOutcome.NOT_EVALUATED, null),
        ),
        outcome = outcome,
    )

    private fun report(
        isActive: Boolean = true,
        dryRun: Boolean = false,
        included: Boolean = true,
        conditionsPassed: Boolean = false,
        steps: List<TraceStep>? = null,
    ): RuleTraceReport {
        val blockedBy = when {
            !isActive -> TraceStepKind.RULE_STATE
            !included -> TraceStepKind.APP_SCOPE
            else -> null
        }
        val conditions = if (conditionsPassed) {
            TraceStep.Conditions(
                ConditionsTrace(ConditionCombinator.ALL, listOf(ConditionTrace.Leaf(titleCondition, TraceOutcome.PASSED, Observed.Text(MatchingCondition.TITLE, "Payment"))), TraceOutcome.PASSED),
                emptySet(),
                StepOutcome.PASSED,
                blockedBy,
            )
        } else {
            TraceStep.Conditions(conditionsTrace(), emptySet(), StepOutcome.FAILED, blockedBy)
        }
        return RuleTraceReport(
            ruleId = "r1",
            notificationId = "n1",
            steps = steps ?: listOf(
                TraceStep.Captured(appMonitored = true, monitoringPaused = false),
                TraceStep.RuleState(isActive, dryRun),
                TraceStep.AppScope(RuleSummary.AppScope.Only(listOf(AppInfo("com.bank", "Bank"))), "com.bank", included),
                TraceStep.Extraction(null, contentRedacted = false, outcome = StepOutcome.NOT_EVALUATED, blockedBy = blockedBy),
                conditions,
                TraceStep.Actions(ActionsBasis.NOT_MATCHED, emptyList(), StepOutcome.NOT_EVALUATED, blockedBy),
            ),
            matched = conditionsPassed,
            contentRedacted = false,
            ruleChangedSinceNotification = false,
        )
    }

    private fun load(report: RuleTraceReport = report()) {
        coEvery { traceRule("r1", "n1") } returns Result.success(report)
        viewModel.setArguments("r1", "n1")
        dispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun `given a failing condition when loaded then the verdict names the first failed condition and its step is open`() = runTest(dispatcher) {
        load()

        val state = viewModel.uiState.value
        state.loadStatus shouldBe LoadStatus.LOADED
        state.ruleName shouldBe "Bank payments"
        state.verdict shouldBe Verdict.ConditionsFailed(titleCondition, noneMatched = false)
        state.expanded shouldBe setOf(TraceStepKind.CONDITIONS)
        state.source?.appName shouldBe "Bank"
        state.steps.map { it.kind } shouldContainExactly TraceStepKind.entries
    }

    @Test
    fun `given a failing condition when loaded then the tree has the group header and what each leaf saw`() = runTest(dispatcher) {
        load()

        val nodes = viewModel.uiState.value.steps.filterIsInstance<TraceStepUi.Conditions>().single().nodes
        nodes.size shouldBe 3
        nodes[0].shouldBeInstanceOf<ConditionNodeUi.Group>().combinator shouldBe ConditionCombinator.ALL
        val failed = nodes[1].shouldBeInstanceOf<ConditionNodeUi.Leaf>()
        failed.depth shouldBe 1
        failed.outcome shouldBe StepOutcome.FAILED
        failed.seen shouldBe SeenValue.Text(MatchingCondition.TITLE, "Pago recibido")
        val skipped = nodes[2].shouldBeInstanceOf<ConditionNodeUi.Leaf>()
        skipped.outcome shouldBe StepOutcome.NOT_EVALUATED
        skipped.seen.shouldBeNull()
    }

    @Test
    fun `given the rule is off when loaded then the verdict is rule off`() = runTest(dispatcher) {
        load(report(isActive = false))

        viewModel.uiState.value.verdict shouldBe Verdict.RuleOff
    }

    @Test
    fun `given the app is excluded when loaded then the verdict is app excluded`() = runTest(dispatcher) {
        load(report(included = false))

        viewModel.uiState.value.verdict shouldBe Verdict.AppExcluded
    }

    @Test
    fun `given a match in dry run when loaded then the verdict is dry run`() = runTest(dispatcher) {
        load(report(dryRun = true, conditionsPassed = true))

        viewModel.uiState.value.verdict shouldBe Verdict.DryRun
    }

    @Test
    fun `given a match on an active rule when loaded then the verdict is ran and nothing is open`() = runTest(dispatcher) {
        load(report(conditionsPassed = true))

        val state = viewModel.uiState.value
        state.verdict shouldBe Verdict.Ran
        state.expanded shouldBe emptySet()
    }

    @Test
    fun `given the rule is missing when loaded then the state is rule not found`() = runTest(dispatcher) {
        coEvery { traceRule("r1", "n1") } returns Result.failure(RuleTraceFailure.RuleNotFound("r1"))

        viewModel.setArguments("r1", "n1")
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.loadStatus shouldBe LoadStatus.RULE_NOT_FOUND
    }

    @Test
    fun `given the notification is missing when loaded then the state is notification not found`() = runTest(dispatcher) {
        coEvery { traceRule("r1", "n1") } returns Result.failure(RuleTraceFailure.NotificationNotFound("n1"))

        viewModel.setArguments("r1", "n1")
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.loadStatus shouldBe LoadStatus.NOTIFICATION_NOT_FOUND
    }

    @Test
    fun `given a storage failure when loaded then the state is error and retry loads again`() = runTest(dispatcher) {
        coEvery { traceRule("r1", "n1") } returns Result.failure(Failure.analyzeCause(IllegalStateException("db")))
        viewModel.setArguments("r1", "n1")
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.uiState.value.loadStatus shouldBe LoadStatus.ERROR

        coEvery { traceRule("r1", "n1") } returns Result.success(report())
        viewModel.onEvent(UiEvent.OnRetryClicked)
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.loadStatus shouldBe LoadStatus.LOADED
    }

    @Test
    fun `given a loaded trace when a step is toggled then it opens and closes`() = runTest(dispatcher) {
        load()

        viewModel.onEvent(UiEvent.OnStepToggled(TraceStepKind.ACTIONS))
        viewModel.uiState.value.expanded shouldBe setOf(TraceStepKind.CONDITIONS, TraceStepKind.ACTIONS)

        viewModel.onEvent(UiEvent.OnStepToggled(TraceStepKind.CONDITIONS))
        viewModel.uiState.value.expanded shouldBe setOf(TraceStepKind.ACTIONS)
    }

    @Test
    fun `given a loaded trace when share is clicked then the text is sent as a share effect`() = runTest(dispatcher) {
        load()

        viewModel.effect.test {
            viewModel.onEvent(UiEvent.OnShareClicked("trace text"))
            dispatcher.scheduler.advanceUntilIdle()
            awaitItem() shouldBe UiEffect.ShareText("trace text")
        }
    }

    @Test
    fun `given nothing loaded when share is clicked then no effect is sent`() = runTest(dispatcher) {
        viewModel.effect.test {
            viewModel.onEvent(UiEvent.OnShareClicked("trace text"))
            dispatcher.scheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `given a loaded trace when edit is clicked then it opens the rule editor for the rule`() = runTest(dispatcher) {
        load()

        viewModel.onEvent(UiEvent.OnEditRuleClicked)
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { navigationHandler.navigate(Routes.ruleEditor(ruleId = "r1")) }
    }

    @Test
    fun `when back is clicked then it goes back`() = runTest(dispatcher) {
        viewModel.onEvent(UiEvent.OnBackClicked)
        dispatcher.scheduler.advanceUntilIdle()

        coVerify { navigationHandler.goBack() }
    }
}
