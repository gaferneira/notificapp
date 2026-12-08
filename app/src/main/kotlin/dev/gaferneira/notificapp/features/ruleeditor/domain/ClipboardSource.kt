package dev.gaferneira.notificapp.features.ruleeditor.domain

import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.WEBHOOK_ALL_BUILTINS
import dev.gaferneira.notificapp.domain.model.WEBHOOK_FIELD_ID_PREFIX
import dev.gaferneira.notificapp.domain.model.WEBHOOK_TOKEN_REGEX

/**
 * What the Copy to clipboard action copies, as chosen in its sheet. Maps to and from the stored
 * `{{token}}` template without changing that format: a field or built-in is exactly one token,
 * [Custom] is any other template.
 */
sealed interface ClipboardSource {

    /** Template string persisted for this source. */
    fun toTemplate(): String

    /** An extraction field of the rule, stored as `{{field.<id>}}`. */
    data class Field(val fieldId: String) : ClipboardSource {
        override fun toTemplate(): String = "{{$WEBHOOK_FIELD_ID_PREFIX$fieldId}}"
    }

    /** A built-in notification token (title, content, ...), stored as `{{<name>}}`. */
    data class Builtin(val name: String) : ClipboardSource {
        override fun toTemplate(): String = "{{$name}}"
    }

    /** Free text with optional `{{token}}` placeholders. */
    data class Custom(val template: String) : ClipboardSource {
        override fun toTemplate(): String = template
    }

    companion object {
        /**
         * Opens [template] as a [Field]/[Builtin] only when it is exactly one known token; anything
         * else (including a lone token whose field no longer exists) is [Custom] with the raw text.
         * A blank template defaults to the first field, or an empty [Custom] when there are none.
         */
        fun fromTemplate(template: String, ruleFields: List<RuleField>): ClipboardSource {
            if (template.isBlank()) {
                return ruleFields.firstOrNull()?.let { Field(it.id) } ?: Custom("")
            }
            val token = WEBHOOK_TOKEN_REGEX.matchEntire(template)?.groupValues?.get(1)
            return when {
                token == null -> Custom(template)
                token in WEBHOOK_ALL_BUILTINS -> Builtin(token)
                token.startsWith(WEBHOOK_FIELD_ID_PREFIX) -> {
                    val id = token.removePrefix(WEBHOOK_FIELD_ID_PREFIX)
                    if (ruleFields.any { it.id == id }) Field(id) else Custom(template)
                }
                else -> Custom(template)
            }
        }
    }
}
