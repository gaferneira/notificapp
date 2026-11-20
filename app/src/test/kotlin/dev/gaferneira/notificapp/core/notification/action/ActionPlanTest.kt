package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.isTerminal
import dev.gaferneira.notificapp.testutil.createTestAction
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ActionPlanTest {

    private fun action(id: String, type: ActionType, enabled: Boolean = true) = createTestAction(id = id, type = type, isEnabled = enabled)

    @Test
    fun `only snooze and dismiss are terminal`() {
        // Given / When / Then
        ActionType.entries.filter { it.isTerminal }.toSet() shouldBe
            setOf(ActionType.SNOOZE_NOTIFICATION, ActionType.DISMISS_NOTIFICATION)
    }

    @Test
    fun `non-terminal actions keep their order and terminal ones move out of phase one`() {
        // Given: a rule listing dismiss before reply
        val dismiss = action("d", ActionType.DISMISS_NOTIFICATION)
        val reply = action("r", ActionType.SEND_REPLY)
        val save = action("s", ActionType.SAVE_DATA)

        // When: planning
        val plan = ActionPlan.of(listOf(listOf(dismiss, reply, save)))

        // Then: phase one holds reply then save; the dismiss is the terminal pick
        plan.phaseOne shouldBe listOf(listOf(reply, save))
        plan.terminal shouldBe ActionPlan.Terminal(ruleIndex = 0, action = dismiss)
        plan.suppressed shouldBe listOf(emptyList())
    }

    @Test
    fun `dismiss in one rule suppresses a snooze in another`() {
        // Given: rule A dismisses, rule B snoozes
        val dismiss = action("d", ActionType.DISMISS_NOTIFICATION)
        val snooze = action("z", ActionType.SNOOZE_NOTIFICATION)

        // When
        val plan = ActionPlan.of(listOf(listOf(dismiss), listOf(snooze)))

        // Then: only the dismiss executes, the snooze is suppressed on rule B
        plan.terminal shouldBe ActionPlan.Terminal(0, dismiss)
        plan.suppressed shouldBe listOf(emptyList(), listOf(snooze))
    }

    @Test
    fun `two dismisses execute only the first in match order`() {
        // Given
        val first = action("d1", ActionType.DISMISS_NOTIFICATION)
        val second = action("d2", ActionType.DISMISS_NOTIFICATION)

        // When
        val plan = ActionPlan.of(listOf(listOf(first), listOf(second)))

        // Then
        plan.terminal shouldBe ActionPlan.Terminal(0, first)
        plan.suppressed shouldBe listOf(emptyList(), listOf(second))
    }

    @Test
    fun `two snoozes execute only the first when no dismiss exists`() {
        // Given
        val first = action("z1", ActionType.SNOOZE_NOTIFICATION)
        val second = action("z2", ActionType.SNOOZE_NOTIFICATION)

        // When
        val plan = ActionPlan.of(listOf(listOf(first), listOf(second)))

        // Then
        plan.terminal shouldBe ActionPlan.Terminal(0, first)
        plan.suppressed shouldBe listOf(emptyList(), listOf(second))
    }

    @Test
    fun `a later dismiss wins over an earlier snooze`() {
        // Given: snooze in rule 0, dismiss in rule 1
        val snooze = action("z", ActionType.SNOOZE_NOTIFICATION)
        val dismiss = action("d", ActionType.DISMISS_NOTIFICATION)

        // When
        val plan = ActionPlan.of(listOf(listOf(snooze), listOf(dismiss)))

        // Then
        plan.terminal shouldBe ActionPlan.Terminal(1, dismiss)
        plan.suppressed shouldBe listOf(listOf(snooze), emptyList())
    }

    @Test
    fun `disabled actions and empty rule slots never participate`() {
        // Given: a disabled dismiss, and an empty slot standing for a dry-run rule
        val disabledDismiss = action("d", ActionType.DISMISS_NOTIFICATION, enabled = false)
        val snooze = action("z", ActionType.SNOOZE_NOTIFICATION)

        // When
        val plan = ActionPlan.of(listOf(listOf(disabledDismiss), emptyList(), listOf(snooze)))

        // Then: the snooze is the terminal pick and nothing is suppressed
        plan.terminal shouldBe ActionPlan.Terminal(2, snooze)
        plan.suppressed shouldBe listOf(emptyList(), emptyList(), emptyList())
    }
}
