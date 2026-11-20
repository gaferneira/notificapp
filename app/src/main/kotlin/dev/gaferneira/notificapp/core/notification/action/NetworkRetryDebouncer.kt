package dev.gaferneira.notificapp.core.notification.action

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns "a network became available" signals into at most one [WebhookRetryTrigger.retryAutomatically]
 * per [MIN_INTERVAL_MS]; connectivity callbacks can fire in bursts (Wi-Fi/cellular handover,
 * flapping). Also fronts the app-start sweep so it and the listener's initial network callback
 * collapse into one.
 */
@Singleton
class NetworkRetryDebouncer @Inject constructor(
    private val retryTrigger: WebhookRetryTrigger,
    private val timeProvider: CurrentTimeProvider,
) {
    private var lastTriggerAt: Long? = null

    @Synchronized
    fun requestAutomaticRetry() {
        val now = timeProvider.nowEpochMillis()
        val last = lastTriggerAt
        if (last != null && now - last < MIN_INTERVAL_MS) return
        lastTriggerAt = now
        retryTrigger.retryAutomatically()
    }

    companion object {
        const val MIN_INTERVAL_MS = 30_000L
    }
}
