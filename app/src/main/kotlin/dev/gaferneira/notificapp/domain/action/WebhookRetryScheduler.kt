package dev.gaferneira.notificapp.domain.action

/**
 * Port for "retry unresolved webhook deliveries now", so features can trigger a retry without
 * depending on the Android-facing scheduling implementation.
 */
interface WebhookRetryScheduler {

    /**
     * Manual retry: re-sends every unresolved delivery (including permanently failed ones), or only
     * those of [webhookId] when given.
     */
    fun retryNow(webhookId: String? = null)
}
