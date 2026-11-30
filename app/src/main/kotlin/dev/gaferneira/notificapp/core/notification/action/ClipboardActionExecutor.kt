package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.action.ActionExecutor
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ExtractedFields
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.WEBHOOK_TOKEN_REGEX
import dev.gaferneira.notificapp.domain.model.getCopyToClipboardTemplate
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import javax.inject.Inject

/**
 * Executes [dev.gaferneira.notificapp.domain.model.ActionType.COPY_TO_CLIPBOARD] by resolving the
 * configured `{{token}}` template (see `TemplateSubstitution.kt`) and copying the result via
 * [ClipboardController]. A blank result is [ActionOutcome.SKIPPED] so an unresolved field never
 * overwrites the user's clipboard with nothing; a controller failure is [ActionOutcome.FAILED].
 */
class ClipboardActionExecutor @Inject constructor(
    private val clipboardController: ClipboardController,
) : ActionExecutor {

    override suspend fun execute(notification: Notification, action: RuleAction, extractedFields: ExtractedFields): ActionOutcome {
        val builtins = builtinTokenValues(notification)
        val text = WEBHOOK_TOKEN_REGEX.replace(action.getCopyToClipboardTemplate()) { match ->
            resolveTemplateToken(match.groupValues[1], builtins, extractedFields)
        }

        return if (text.isBlank()) {
            ActionOutcome.SKIPPED
        } else {
            runCatching { clipboardController.copy(text) }
                .fold(
                    onSuccess = { ActionOutcome.SUCCESS },
                    onFailure = { e ->
                        if (e is CancellationException) throw e
                        Timber.e(e, "Failed to copy text to clipboard for action ${action.id}")
                        ActionOutcome.FAILED
                    },
                )
        }
    }
}
