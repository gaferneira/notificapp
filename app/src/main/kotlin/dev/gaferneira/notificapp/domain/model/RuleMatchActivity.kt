package dev.gaferneira.notificapp.domain.model

/**
 * How active one rule has been, derived from its recorded executions (live and dry-run alike).
 *
 * @property ruleId The rule this activity belongs to.
 * @property matchesLast7Days Matches within the window requested from the repository (7 days for
 *   the Rules list).
 * @property lastMatchedAt When the rule last matched (epoch millis), or null if unknown.
 */
data class RuleMatchActivity(
    val ruleId: String,
    val matchesLast7Days: Int,
    val lastMatchedAt: Long?,
)
