package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.model.ExtractedFields
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.WEBHOOK_BUILTIN_APP_NAME
import dev.gaferneira.notificapp.domain.model.WEBHOOK_BUILTIN_CONTENT
import dev.gaferneira.notificapp.domain.model.WEBHOOK_BUILTIN_PACKAGE_NAME
import dev.gaferneira.notificapp.domain.model.WEBHOOK_BUILTIN_RAW_CONTENT
import dev.gaferneira.notificapp.domain.model.WEBHOOK_BUILTIN_TIMESTAMP
import dev.gaferneira.notificapp.domain.model.WEBHOOK_BUILTIN_TITLE
import dev.gaferneira.notificapp.domain.model.WEBHOOK_FIELD_ID_PREFIX
import dev.gaferneira.notificapp.domain.model.WEBHOOK_TOKEN_REGEX
import dev.gaferneira.notificapp.domain.model.WebhookPayloadMode
import dev.gaferneira.notificapp.domain.model.getWebhookPayloadMode
import dev.gaferneira.notificapp.domain.model.getWebhookSelectedFields
import dev.gaferneira.notificapp.domain.model.getWebhookTemplate
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import javax.inject.Inject

/**
 * Builds the outgoing JSON payload for a `SEND_WEBHOOK` action, pure Kotlin (no I/O), per
 * design.md's Payload Builder section.
 *
 * [extractedFields] carries id, name and value per extracted field. `field.<fieldId>` tokens and
 * FIELDS-mode selections resolve by **id** (stable across renames); the FIELDS payload is keyed
 * by the field's current **name**.
 */
class WebhookPayloadBuilder @Inject constructor() {

    fun build(notification: Notification, action: RuleAction, extractedFields: ExtractedFields): String = when (action.getWebhookPayloadMode()) {
        WebhookPayloadMode.FIELDS -> buildFieldsPayload(notification, action, extractedFields)
        WebhookPayloadMode.TEMPLATE -> buildTemplatePayload(notification, action, extractedFields)
    }

    private fun buildFieldsPayload(notification: Notification, action: RuleAction, extractedFields: ExtractedFields): String {
        val selected = action.getWebhookSelectedFields()
        val selectedFieldIds = selected
            .filter { it.startsWith(WEBHOOK_FIELD_ID_PREFIX) }
            .map { it.removePrefix(WEBHOOK_FIELD_ID_PREFIX) }

        return buildJsonObject {
            if (WEBHOOK_BUILTIN_TITLE in selected) put(WEBHOOK_BUILTIN_TITLE, notification.title.orEmpty())
            if (WEBHOOK_BUILTIN_CONTENT in selected) put(WEBHOOK_BUILTIN_CONTENT, notification.content.orEmpty())
            if (WEBHOOK_BUILTIN_APP_NAME in selected) put(WEBHOOK_BUILTIN_APP_NAME, notification.appName)
            if (WEBHOOK_BUILTIN_PACKAGE_NAME in selected) put(WEBHOOK_BUILTIN_PACKAGE_NAME, notification.packageName)
            if (WEBHOOK_BUILTIN_TIMESTAMP in selected) put(WEBHOOK_BUILTIN_TIMESTAMP, notification.timestamp)
            if (WEBHOOK_BUILTIN_RAW_CONTENT in selected) put(WEBHOOK_BUILTIN_RAW_CONTENT, notification.rawContent)

            if (selectedFieldIds.isNotEmpty()) {
                putJsonObject("fields") {
                    // Drops any selected id absent from extractedFields - either the field no
                    // longer exists on the rule, or extraction produced no value for this notification.
                    // Keyed by the field's current user-facing name.
                    selectedFieldIds.forEach { id -> extractedFields.findById(id)?.let { put(it.name, it.value) } }
                }
            }
        }.toString()
    }

    private fun buildTemplatePayload(notification: Notification, action: RuleAction, extractedFields: ExtractedFields): String {
        val builtins = builtinTokenValues(notification)
        val template = action.getWebhookTemplate()
        return WEBHOOK_TOKEN_REGEX.replace(template) { match ->
            val rawValue = resolveTemplateToken(match.groupValues[1], builtins, extractedFields)
            escapeJsonStringValue(rawValue)
        }
    }

    /**
     * JSON-string-escapes [value] then strips the outer quotes added by
     * [kotlinx.serialization.json.Json.encodeToString], so it can be injected inside the author's
     * existing `"..."` in the template - guarantees a value containing `"`/`\`/newline can't break
     * the document (design.md's JSON-safety note).
     */
    private fun escapeJsonStringValue(value: String): String {
        val quoted = Json.encodeToString(String.serializer(), value)
        return quoted.substring(1, quoted.length - 1)
    }
}
