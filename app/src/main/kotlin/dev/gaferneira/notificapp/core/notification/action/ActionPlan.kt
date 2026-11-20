package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.isTerminal

/**
 * Pure plan for executing the actions of every rule that matched one notification.
 *
 * - **Phase one** ([phaseOne]): each rule's enabled non-terminal actions, in list order.
 * - **Phase two** ([terminal]): at most one terminal action ([ActionType.isTerminal]). The first
 *   enabled dismiss in match order wins; without any dismiss, the first enabled snooze wins.
 * - Every other enabled terminal action is listed in [suppressed] and must be recorded as
 *   `ActionOutcome.SUPPRESSED` without being executed.
 *
 * All lists are indexed like the input: index `i` is the `i`-th matched rule. Pass an empty list for
 * a rule that must not act (dry-run).
 */
class ActionPlan private constructor(
    val phaseOne: List<List<RuleAction>>,
    val terminal: Terminal?,
    val suppressed: List<List<RuleAction>>,
) {
    /** The terminal [action] that actually executes, owned by the rule at [ruleIndex]. */
    data class Terminal(val ruleIndex: Int, val action: RuleAction)

    companion object {
        fun of(actionsPerRule: List<List<RuleAction>>): ActionPlan {
            val enabled = actionsPerRule.map { actions -> actions.filter { it.isEnabled } }
            val phaseOne = enabled.map { actions -> actions.filterNot { it.type.isTerminal } }
            val terminals = enabled.flatMapIndexed { index, actions ->
                actions.filter { it.type.isTerminal }.map { Terminal(index, it) }
            }
            val winner = terminals.firstOrNull { it.action.type == ActionType.DISMISS_NOTIFICATION }
                ?: terminals.firstOrNull()
            val suppressed = enabled.indices.map { index ->
                terminals.filter { it.ruleIndex == index && it != winner }.map { it.action }
            }
            return ActionPlan(phaseOne, winner, suppressed)
        }
    }
}
