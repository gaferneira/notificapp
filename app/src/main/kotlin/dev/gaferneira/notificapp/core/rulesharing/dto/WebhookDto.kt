package dev.gaferneira.notificapp.core.rulesharing.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Placeholder written in place of every secret-bearing value (header, query parameter) of an exported webhook. */
const val WEBHOOK_REDACTED_PLACEHOLDER = "<REDACTED>"

/**
 * Wire representation of a `Webhook`, REDACTED for sharing: the auth value is never present and
 * header/query values are replaced by [WEBHOOK_REDACTED_PLACEHOLDER] (names are kept so the
 * importer knows which ones to fill in). [ref] is a file-local identifier that `send_webhook`
 * actions reference through their `webhook_ref` config entry; it is unrelated to the database id.
 */
@Serializable
data class WebhookDto(
    @SerialName("ref") val ref: String,
    @SerialName("name") val name: String,
    @SerialName("url") val url: String,
    @SerialName("method") val method: String = "POST",
    @SerialName("headers") val headers: Map<String, String> = emptyMap(),
    @SerialName("queryParams") val queryParams: Map<String, String> = emptyMap(),
    /** "none" | "api_key" | "bearer" - which auth the webhook needs; the credential itself is not shared. */
    @SerialName("authType") val authType: String = AUTH_NONE,
    @SerialName("authHeaderName") val authHeaderName: String? = null,
) {
    companion object {
        const val AUTH_NONE = "none"
        const val AUTH_API_KEY = "api_key"
        const val AUTH_BEARER = "bearer"
    }
}
