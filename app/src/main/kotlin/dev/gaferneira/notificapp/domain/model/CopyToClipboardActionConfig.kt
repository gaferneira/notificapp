package dev.gaferneira.notificapp.domain.model

/**
 * Configuration key for the `COPY_TO_CLIPBOARD` action's text template. Uses the same
 * `{{token}}` placeholder convention as [READ_ALOUD_TEMPLATE_KEY] (see [WEBHOOK_TOKEN_REGEX] /
 * [WEBHOOK_FIELD_ID_PREFIX]).
 */
const val COPY_TO_CLIPBOARD_TEMPLATE_KEY = "copy_to_clipboard_template"

/**
 * Get the configured clipboard text template, or an empty string if unset.
 */
fun RuleAction.getCopyToClipboardTemplate(): String = config[COPY_TO_CLIPBOARD_TEMPLATE_KEY].orEmpty()
