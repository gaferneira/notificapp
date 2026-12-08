package dev.gaferneira.notificapp.features.notificationdetail.viewmodel

import dev.gaferneira.notificapp.core.extraction.ConditionTrace
import dev.gaferneira.notificapp.core.extraction.ConditionsTrace
import dev.gaferneira.notificapp.core.extraction.Observed
import dev.gaferneira.notificapp.core.extraction.TraceOutcome
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.RuleSummary
import dev.gaferneira.notificapp.features.ruletrace.domain.ActionsBasis
import dev.gaferneira.notificapp.features.ruletrace.domain.RuleTraceReport
import dev.gaferneira.notificapp.features.ruletrace.domain.StepOutcome
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStep
import dev.gaferneira.notificapp.features.ruletrace.domain.TracedRule
import dev.gaferneira.notificapp.testutil.createTestCondition
import dev.gaferneira.notificapp.testutil.createTestRule
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NotRunReasonMapperTest {

    private val scopedHere = RuleSummary.AppScope.Only(listOf(AppInfo("com.bank", "Bank")))

    private fun leaf(id: String, outcome: TraceOutcome) = ConditionTrace.Leaf(
        createTestCondition(id = id),
        outcome,
        if (outcome == TraceOutcome.NOT_EVALUATED) null else Observed.Text(MatchingCondition.TEXT_CONTENT, "x"),
    )

    /** A traced rule with one leaf per entry of [leaves] (all conditions failing the rule unless every one passed). */
    private fun traced(
        id: String,
        leaves: List<TraceOutcome>,
        isActive: Boolean = true,
        included: Boolean = true,
        scope: RuleSummary.AppScope = scopedHere,
    ): TracedRule {
        val children = leaves.mapIndexed { i, o -> leaf("$id-$i", o) }
        val matched = leaves.all { it == TraceOutcome.PASSED }
        val blockedBy = null
        val conditionsOutcome = if (matched) StepOutcome.PASSED else StepOutcome.FAILED
        val report = RuleTraceReport(
            ruleId = id,
            notificationId = "n1",
            steps = listOf(
                TraceStep.Captured(appMonitored = true, monitoringPaused = false),
                TraceStep.RuleState(isActive, dryRun = false),
                TraceStep.AppScope(scope, "com.bank", included),
                TraceStep.Extraction(null, contentRedacted = false, outcome = StepOutcome.NOT_EVALUATED, blockedBy = blockedBy),
                TraceStep.Conditions(
                    ConditionsTrace(ConditionCombinator.ALL, children, if (matched) TraceOutcome.PASSED else TraceOutcome.FAILED),
                    emptySet(),
                    conditionsOutcome,
                    blockedBy,
                ),
                TraceStep.Actions(ActionsBasis.NOT_MATCHED, emptyList(), StepOutcome.NOT_EVALUATED, blockedBy),
            ),
            matched = matched,
            contentRedacted = false,
            ruleChangedSinceNotification = false,
        )
        val rule = createTestRule(
            id = id,
            name = id,
            isActive = isActive,
            targetApps = (scope as? RuleSummary.AppScope.Only)?.apps,
            conditions = children.map { it.condition },
        )
        return TracedRule(rule, report)
    }

    private val passed = TraceOutcome.PASSED
    private val failed = TraceOutcome.FAILED
    private val skipped = TraceOutcome.NOT_EVALUATED

    @Test
    fun `match ratio is the fraction of leaf conditions that passed`() {
        traced("r", listOf(passed, failed, skipped, passed)).matchRatio() shouldBe 0.5
    }

    @Test
    fun `a rule that would match now counts as 100 percent`() {
        traced("r", listOf(passed, passed)).matchRatio() shouldBe 1.0
    }

    @Test
    fun `a rule without conditions counts as 100 percent`() {
        traced("r", emptyList()).matchRatio() shouldBe 1.0
    }

    @Test
    fun `an off rule is ranked by its conditions`() {
        traced("r", listOf(passed, failed), isActive = false).matchRatio() shouldBe 0.5
    }

    @Test
    fun `listed rows are ordered by match ratio highest first`() {
        val rules = listOf(
            traced("low", listOf(failed, failed, passed, failed)),
            traced("high", listOf(passed, passed, failed)),
            traced("full", listOf(passed)),
        )

        rules.splitForNotRun().listed.map { it.ruleId } shouldBe listOf("full", "high", "low")
    }

    @Test
    fun `equal ratios keep the original order`() {
        val rules = listOf(
            traced("b", listOf(passed, failed)),
            traced("a", listOf(failed, passed)),
            traced("c", listOf(passed, failed)),
        )

        rules.splitForNotRun().listed.map { it.ruleId } shouldBe listOf("b", "a", "c")
    }

    @Test
    fun `the quiet list is ordered by match ratio too`() {
        val all = RuleSummary.AppScope.AllApps
        val rules = listOf(
            traced("low", listOf(failed, failed, passed), scope = all),
            traced("high", listOf(passed, failed), scope = all),
        )

        rules.splitForNotRun().quiet.map { it.ruleId } shouldBe listOf("high", "low")
    }
}
