package dev.gaferneira.notificapp.core.notification.action

/**
 * Narrow interface over the system clipboard, kept separate so [ClipboardActionExecutor] can be
 * unit tested without touching `android.content.ClipboardManager` - mirrors [TtsController].
 */
interface ClipboardController {
    /** Replace the primary clip with [text]. Throws if the clipboard is unavailable. */
    suspend fun copy(text: String)
}
