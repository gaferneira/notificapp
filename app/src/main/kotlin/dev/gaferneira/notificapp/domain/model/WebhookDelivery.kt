package dev.gaferneira.notificapp.domain.model

import java.util.UUID

/**
 * A queued `SEND_WEBHOOK` delivery job: the JSON [payload] to POST to [webhookId], plus enough
 * retry bookkeeping for [dev.gaferneira.notificapp.domain.repository.WebhookDeliveryRepository]
 * and the WorkManager worker (Phase 4 PR2) to classify and re-enqueue it. One row exists per
 * unresolved delivery; success deletes the row (see [dev.gaferneira.notificapp.domain.repository.WebhookDeliveryRepository.markDelivered]),
 * so the underlying table naturally drains.
 */
data class WebhookDelivery(
    val id: String = UUID.randomUUID().toString(),
    val webhookId: String,
    val payload: String,
    /** One of [WebhookFailureType], or null while still `PENDING` (no terminal failure yet). */
    val failureType: String? = null,
    val attemptCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAttemptAt: Long? = null,
) {
    /**
     * Redacts [payload] (may carry extracted-field secrets) so a future maintainer logging this
     * value never leaks plaintext via the default data-class `toString()` - see design.md's
     * no-log guarantee.
     */
    override fun toString(): String = "WebhookDelivery(id=$id, webhookId=$webhookId, payload=REDACTED, " +
        "failureType=$failureType, attemptCount=$attemptCount, createdAt=$createdAt, " +
        "lastAttemptAt=$lastAttemptAt)"
}

/** Persisted values of [WebhookDelivery.failureType]. */
object WebhookFailureType {
    /** Target unreachable from here; waiting on a fixed cadence. */
    const val NETWORK = "NETWORK"

    /** 5xx/408/429 or post-connect timeout; retried on a schedule, terminal once exhausted. */
    const val SERVER = "SERVER"

    /** Other 4xx or a config error (bad URL, header, TLS); only manual retry re-sends it. */
    const val CLIENT = "CLIENT"

    /** Android 17 local-network permission missing; retried automatically (the user may grant it). */
    const val LOCAL_NETWORK = "LOCAL_NETWORK"
}
