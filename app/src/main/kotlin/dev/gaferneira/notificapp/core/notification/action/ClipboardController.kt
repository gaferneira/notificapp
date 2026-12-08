package dev.gaferneira.notificapp.core.notification.action

/**
 * Narrow interface over the system clipboard, kept separate so [ClipboardActionExecutor] can be
 * unit tested without touching `android.content.ClipboardManager` - mirrors [TtsController].
 */
interface ClipboardController {
    /**
     * Replace the primary clip with [text]. On Android 12 and below, which show no confirmation of
     * their own, a toast confirms it. Throws if the clipboard is unavailable (no toast then).
     */
    suspend fun copy(text: String)
}
