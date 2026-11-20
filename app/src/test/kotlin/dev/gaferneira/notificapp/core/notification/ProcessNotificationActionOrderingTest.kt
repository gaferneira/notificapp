package dev.gaferneira.notificapp.core.notification

import dev.gaferneira.notificapp.core.extraction.RuleEngine
import dev.gaferneira.notificapp.core.notification.action.ActionDispatcher
import dev.gaferneira.notificapp.core.notification.action.CurrentTimeProvider
import dev.gaferneira.notificapp.domain.action.ActionExecutor
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ExtractedFields
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.domain.repository.RuleExecutionRepository
import dev.gaferneira.notificapp.domain.repository.RuleRepository
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import dev.gaferneira.notificapp.testutil.fakes.FakeUserPreferencesRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.ZoneId
import javax.inject.Provider

/** Two-phase action execution across all matched rules (ADR 010 / action-execution spec). */
class ProcessNotificationActionOrderingTest {

    private val executed = mutableListOf<String>()
    private val outcomeByType = mutableMapOf<ActionType, ActionOutcome>()
    private val testDispatcher = StandardTestDispatcher()
    private val notification = createTestNotification(title = "ICA Kvantum")
    private lateinit var ruleRepository: RuleRepository
    private lateinit var useCase: ProcessNotificationUseCase

    private inner class Recording(private val type: ActionType) : ActionExecutor {
        override suspend fun execute(notification: Notification, action: RuleAction, extractedFields: ExtractedFields): ActionOutcome {
            executed += action.id
            return outcomeByType[type] ?: ActionOutcome.SUCCESS
        }
    }

    @BeforeEach
    fun setUp() {
        val executors = ActionType.entries.associateWith { type -> Provider<ActionExecutor> { Recording(type) } }
        ruleRepository = mockk()
        val notificationRepository = mockk<NotificationRepository>()
        val executionRepository = mockk<RuleExecutionRepository>()
        val deduplicator = mockk<NotificationDeduplicator>()
        val timeProvider = mockk<CurrentTimeProvider>()
        every { timeProvider.zone() } returns ZoneId.of("UTC")
        coEvery { deduplicator.isDuplicate(any()) } returns false
        coEvery { notificationRepository.saveNotification(any()) } returns Result.success(Unit)
        coEvery { executionRepository.saveExecution(any(), any(), any()) } returns Result.success(Unit)
        useCase = ProcessNotificationUseCase(
            deduplicator = deduplicator,
            notificationRepository = notificationRepository,
            ruleRepository = ruleRepository,
            ruleEngine = RuleEngine(),
            ruleExecutionRepository = executionRepository,
            actionDispatcher = ActionDispatcher(executors),
            timeProvider = timeProvider,
            userPreferencesRepository = FakeUserPreferencesRepository(),
            ioDispatcher = testDispatcher,
        )
    }

    private fun rule(id: String, vararg actions: RuleAction, dryRun: Boolean = false): Rule = createTestRule(
        id = id,
        isDryRun = dryRun,
        conditions = listOf(createTestCondition(condition = MatchingCondition.TITLE, operator = MatchingOperator.CONTAINS, value = "ICA")),
        actions = actions.toList(),
    )

    private fun act(id: String, type: ActionType) = createTestAction(id = id, type = type)

    private suspend fun run(vararg rules: Rule) = run {
        coEvery { ruleRepository.getRulesForApp(notification.packageName) } returns Result.success(rules.toList())
        useCase.invoke(notification).getOrThrow()
    }

    @Test
    fun `dismiss listed before reply in the same rule runs after the reply`() = runTest(testDispatcher) {
        // Given: a rule listing dismiss first, then reply
        val r = rule("a", act("dismiss", ActionType.DISMISS_NOTIFICATION), act("reply", ActionType.SEND_REPLY))

        // When
        val executions = run(r)

        // Then: reply ran before dismiss, both succeeded
        executed shouldBe listOf("reply", "dismiss")
        executions.single().actionOutcomes shouldBe mapOf("dismiss" to ActionOutcome.SUCCESS, "reply" to ActionOutcome.SUCCESS)
    }

    @Test
    fun `dismiss in rule A and snooze in rule B executes only the dismiss and records the snooze as suppressed on B`() = runTest(testDispatcher) {
        // Given
        val a = rule("a", act("dismiss", ActionType.DISMISS_NOTIFICATION))
        val b = rule("b", act("snooze", ActionType.SNOOZE_NOTIFICATION))

        // When
        val executions = run(a, b)

        // Then
        executed shouldBe listOf("dismiss")
        executions.first { it.ruleId == "a" }.actionOutcomes shouldBe mapOf("dismiss" to ActionOutcome.SUCCESS)
        executions.first { it.ruleId == "b" }.actionOutcomes shouldBe mapOf("snooze" to ActionOutcome.SUPPRESSED)
    }

    @Test
    fun `two dismisses execute exactly one`() = runTest(testDispatcher) {
        // Given
        val a = rule("a", act("d1", ActionType.DISMISS_NOTIFICATION))
        val b = rule("b", act("d2", ActionType.DISMISS_NOTIFICATION))

        // When
        val executions = run(a, b)

        // Then
        executed shouldBe listOf("d1")
        executions.first { it.ruleId == "b" }.actionOutcomes shouldBe mapOf("d2" to ActionOutcome.SUPPRESSED)
    }

    @Test
    fun `two snoozes execute the first only`() = runTest(testDispatcher) {
        // Given
        val a = rule("a", act("z1", ActionType.SNOOZE_NOTIFICATION))
        val b = rule("b", act("z2", ActionType.SNOOZE_NOTIFICATION))

        // When
        val executions = run(a, b)

        // Then
        executed shouldBe listOf("z1")
        executions.first { it.ruleId == "b" }.actionOutcomes shouldBe mapOf("z2" to ActionOutcome.SUPPRESSED)
    }

    @Test
    fun `dry-run rule's terminal action does not suppress anything`() = runTest(testDispatcher) {
        // Given: a dry-run dismiss followed by a real snooze
        val dry = rule("dry", act("d", ActionType.DISMISS_NOTIFICATION), dryRun = true)
        val real = rule("real", act("z", ActionType.SNOOZE_NOTIFICATION))

        // When
        val executions = run(dry, real)

        // Then: the snooze runs; the dry-run records no outcomes
        executed shouldBe listOf("z")
        executions.first { it.ruleId == "real" }.actionOutcomes shouldBe mapOf("z" to ActionOutcome.SUCCESS)
        executions.first { it.ruleId == "dry" }.actionOutcomes shouldBe emptyMap()
    }

    @Test
    fun `a phase one failure does not stop the terminal phase`() = runTest(testDispatcher) {
        // Given: a reply that fails and a dismiss
        outcomeByType[ActionType.SEND_REPLY] = ActionOutcome.FAILED
        val r = rule("a", act("reply", ActionType.SEND_REPLY), act("dismiss", ActionType.DISMISS_NOTIFICATION))

        // When
        val executions = run(r)

        // Then
        executed shouldBe listOf("reply", "dismiss")
        executions.single().actionOutcomes["dismiss"] shouldBe ActionOutcome.SUCCESS
        executions.single().actionOutcomes["reply"] shouldBe ActionOutcome.FAILED
    }

    @Test
    fun `non-terminal actions of every rule run before any terminal action`() = runTest(testDispatcher) {
        // Given: rule A dismisses, rule B has a reply
        val a = rule("a", act("dismiss", ActionType.DISMISS_NOTIFICATION))
        val b = rule("b", act("reply", ActionType.SEND_REPLY))

        // When
        run(a, b)

        // Then
        executed shouldBe listOf("reply", "dismiss")
    }
}
