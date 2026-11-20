package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.Webhook

/**
 * Result of decoding one imported rule: the mapped [Rule], plus the wire names of any actions this
 * app version didn't recognize and therefore dropped, and the names of extraction fields dropped
 * because their method is unsupported (the rest of the rule still imports). [needsSetupActions]
 * are the wire names of imported actions that were switched off because they need a device-local
 * target the file cannot carry (a `send_webhook` action with no webhook).
 */
data class RuleImportResult(
    val rule: Rule,
    val skippedActions: List<String>,
    val skippedFields: List<String> = emptyList(),
    val needsSetupActions: List<String> = emptyList(),
)

/**
 * A webhook the imported file requires: [webhook] is a redacted, `needsSetup` webhook with a fresh
 * id, and [ref] is the file-local reference the rules' `send_webhook` actions carry in their
 * `webhook_ref` config entry (see `RuleImportResolver`, which maps it onto a local webhook).
 */
data class WebhookRequirement(
    val ref: String,
    val webhook: Webhook,
)

/** Result of decoding a whole rules file: N rules plus the webhooks they need. */
data class RuleFileImport(
    val rules: List<RuleImportResult>,
    val webhooks: List<WebhookRequirement>,
) {
    /** The only rule of a single-rule file (templates, drafts); throws if the file has several. */
    fun single(): RuleImportResult = rules.single()
}
