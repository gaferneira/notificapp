package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.domain.model.ALARM_BACKGROUND_IMAGE_URI_KEY
import dev.gaferneira.notificapp.domain.model.ALARM_BACKGROUND_TYPE_KEY
import dev.gaferneira.notificapp.domain.model.ALARM_SOUND_URI_KEY
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.AlarmBackgroundType
import dev.gaferneira.notificapp.domain.model.WEBHOOK_ID_KEY

/**
 * The single list of action config keys that only mean something on the device that wrote them
 * (local database ids, `content://` URIs the importer cannot read) and therefore never travel in a
 * shared rules file. Every other config key is portable and exported verbatim.
 *
 * Importing without them is safe: an alarm falls back to the default sound/background
 * (`AlarmBackgroundType.fromName` and a null sound URI), while a webhook action with no target is
 * imported disabled and reported as needing setup (see `RuleDto.toDomain`).
 * Add any new device-local key here, not at the call sites.
 */
internal object DeviceLocalActionConfig {

    private val keysByType: Map<ActionType, Set<String>> = mapOf(
        // The wire format points at the webhook with a file-local `webhook_ref` instead (see exportDto).
        ActionType.SEND_WEBHOOK to setOf(WEBHOOK_ID_KEY),
        ActionType.CREATE_ALARM to setOf(ALARM_SOUND_URI_KEY, ALARM_BACKGROUND_IMAGE_URI_KEY),
    )

    fun allKeys(): Set<String> = keysByType.values.flatten().toSet()

    /** [config] without the device-local keys of [type]. */
    fun strip(type: ActionType, config: Map<String, String>): Map<String, String> {
        val keys = keysByType[type] ?: return config
        val stripped = config - keys
        // A custom-image background without its image would be a dangling type; use the default instead.
        val danglingImage = type == ActionType.CREATE_ALARM && config[ALARM_BACKGROUND_TYPE_KEY] == AlarmBackgroundType.IMAGE.name
        return if (danglingImage) stripped - ALARM_BACKGROUND_TYPE_KEY else stripped
    }
}
