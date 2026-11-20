package dev.gaferneira.notificapp.core.data.local.mapper

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire shape of one entry of `rule_executions.action_results` (ADR 015 rule 5). The `@SerialName`s are
 * persisted: renaming one is a breaking change. [type] and [outcome] are enum names kept as plain strings
 * so an unknown value is decoded tolerantly by [RuleExecutionMapper] instead of failing the whole list.
 *
 * @property reason Optional stable snake_case code (see `ActionResultReason`); omitted when absent
 */
@Serializable
internal data class ActionResultDto(
    @SerialName("actionId") val actionId: String,
    @SerialName("type") val type: String,
    @SerialName("outcome") val outcome: String? = null,
    @SerialName("reason") val reason: String? = null,
)
