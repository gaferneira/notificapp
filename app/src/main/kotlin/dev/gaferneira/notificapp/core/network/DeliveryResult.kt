package dev.gaferneira.notificapp.core.network

/**
 * Classified outcome of a real `SEND_WEBHOOK` delivery attempt (Phase 4 PR2), returned by
 * [WebhookDeliveryClient.post]. Distinct from `WebhookTestResult` (PR1's one-shot test payload
 * flow): this classification drives `WebhookDeliveryWorker`'s retry/backoff decision, per
 * design.md's Data Flow table.
 */
sealed interface DeliveryResult {
    /** 2xx response. */
    data class Delivered(val httpCode: Int) : DeliveryResult

    /**
     * The target could not be reached from here: any failure before a connection was established
     * (DNS failure, no route, connection refused, connect timeout), or a non-timeout
     * [java.io.IOException] after connecting. No HTTP response at all.
     */
    data object NetworkError : DeliveryResult

    /** 5xx, 408 (Request Timeout), 429 (Too Many Requests), or a socket timeout after the connection was established (reported as 408) - retriable. */
    data class ServerError(val httpCode: Int) : DeliveryResult

    /** Any other 4xx (bad URL/auth/payload) - not retriable, fail fast. */
    data class ClientError(val httpCode: Int) : DeliveryResult

    /**
     * Android 17 blocked a LAN target because the local-network permission is not granted; nothing
     * was sent. Not retriable until the user grants the permission.
     */
    data object LocalNetworkDenied : DeliveryResult
}
