package dev.gaferneira.notificapp.core.data.local.mapper

import dev.gaferneira.notificapp.core.data.local.entity.RuleExecutionEntity
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ActionResult
import dev.gaferneira.notificapp.domain.model.ActionResultReason
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.RuleExecution
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** `rule_executions.action_results` is a DTO-backed JSON column decoded tolerantly (ADR 015 rules 5-6). */
class ActionResultsMappingTest {

    private fun entity(actionResults: String) = RuleExecutionEntity(
        id = "e1",
        notificationId = "n1",
        ruleId = null,
        ruleName = "r",
        actionResults = actionResults,
        createdAt = 1L,
    )

    @Test
    fun `action results round trip through the entity, reason included`() {
        val results = listOf(
            ActionResult("a1", ActionType.SEND_WEBHOOK, ActionOutcome.SUCCESS),
            ActionResult("a2", ActionType.SNOOZE_NOTIFICATION, ActionOutcome.SUPPRESSED, ActionResultReason.SUPERSEDED_BY_DISMISS),
            ActionResult("a3", ActionType.CREATE_ALARM, outcome = null),
        )
        val execution = RuleExecution(id = "e1", notificationId = "n1", ruleId = "r1", ruleName = "r", actionResults = results)

        val restored = RuleExecutionMapper.toDomain(RuleExecutionMapper.toEntity(execution))

        restored.actionResults shouldBe results
    }

    @Test
    fun `stored json uses stable names and omits absent outcome and reason`() {
        val execution = RuleExecution(
            id = "e1",
            notificationId = "n1",
            ruleId = "r1",
            ruleName = "r",
            actionResults = listOf(ActionResult("a1", ActionType.SEND_WEBHOOK, outcome = null)),
        )

        RuleExecutionMapper.toEntity(execution).actionResults shouldBe """[{"actionId":"a1","type":"SEND_WEBHOOK"}]"""
    }

    @Test
    fun `an entry with an unknown action type is skipped, the others load`() {
        val raw = """[{"actionId":"a1","type":"SEND_WEBHOOK","outcome":"SUCCESS"},""" +
            """{"actionId":"a2","type":"TELEPORT","outcome":"SUCCESS"},""" +
            """{"actionId":"a3","type":"DISMISS_NOTIFICATION","outcome":"FAILED"}]"""

        RuleExecutionMapper.toDomain(entity(raw)).actionResults shouldBe listOf(
            ActionResult("a1", ActionType.SEND_WEBHOOK, ActionOutcome.SUCCESS),
            ActionResult("a3", ActionType.DISMISS_NOTIFICATION, ActionOutcome.FAILED),
        )
    }

    @Test
    fun `an unknown outcome keeps the entry with no recorded outcome`() {
        val raw = """[{"actionId":"a1","type":"SEND_WEBHOOK","outcome":"EXPLODED","reason":"x"}]"""

        RuleExecutionMapper.toDomain(entity(raw)).actionResults shouldBe listOf(
            ActionResult("a1", ActionType.SEND_WEBHOOK, outcome = null, reason = "x"),
        )
    }

    @Test
    fun `unknown keys from a newer build are ignored and a malformed element is skipped`() {
        val raw = """[{"actionId":"a1","type":"SEND_WEBHOOK","outcome":"SUCCESS","latencyMs":5},{"nope":1}]"""

        RuleExecutionMapper.toDomain(entity(raw)).actionResults shouldBe listOf(
            ActionResult("a1", ActionType.SEND_WEBHOOK, ActionOutcome.SUCCESS),
        )
    }

    @Test
    fun `malformed json yields no results instead of failing the execution`() {
        RuleExecutionMapper.toDomain(entity("not json")).actionResults shouldBe emptyList()
    }
}
