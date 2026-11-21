package dev.gaferneira.notificapp.core.rulesharing.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Magic string identifying a Notificapp rules file. Lets importers sniff the content (file
 * pickers and share targets can't rely on a file extension or MIME type) and reject anything else.
 */
const val RULE_EXPORT_FORMAT = "notificapp-rules"

/**
 * Current version of the rule export wire format. Bump this and keep decoding earlier versions in
 * `RuleWireMapper`/`RuleJsonCodec.decode` if the shape of [RuleDto] ever needs a breaking change.
 */
const val RULE_EXPORT_SCHEMA_VERSION = 1

/**
 * Versioned envelope for sharing one or more rules as JSON (export/import, community rule
 * gallery). This DTO layer - not the domain model - is the canonical definition of the wire
 * format: every field is pinned with an explicit [SerialName], so renaming a Kotlin property on
 * the domain side never changes exported JSON. See `docs/rule-format.md`.
 *
 * [webhooks] are the (redacted) webhooks the [rules]' `send_webhook` actions point at, matched by
 * their file-local [WebhookDto.ref].
 */
@Serializable
data class RuleExportDto(
    @SerialName("format") val format: String = RULE_EXPORT_FORMAT,
    @SerialName("schemaVersion") val schemaVersion: Int = RULE_EXPORT_SCHEMA_VERSION,
    @SerialName("webhooks") val webhooks: List<WebhookDto> = emptyList(),
    @SerialName("rules") val rules: List<RuleDto>,
)

/**
 * Wire representation of the `Rule` domain model.
 */
@Serializable
data class RuleDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String? = null,
    @SerialName("category") val category: String? = null,
    @SerialName("isActive") val isActive: Boolean = true,
    @SerialName("isDryRun") val isDryRun: Boolean = false,
    @SerialName("deleteRawContentAfterExtraction") val deleteRawContentAfterExtraction: Boolean = false,
    @SerialName("targetApps") val targetApps: List<AppInfoDto>? = null,
    @SerialName("isIncludeMode") val isIncludeMode: Boolean = true,
    @SerialName("conditionLogic") val conditionLogic: String = "ALL",
    @SerialName("conditions") val conditions: List<ConditionDto> = emptyList(),
    @SerialName("actions") val actions: List<ActionDto> = emptyList(),
    @SerialName("createdAt") val createdAt: Long = 0L,
    @SerialName("updatedAt") val updatedAt: Long = 0L,
)
