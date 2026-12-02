package dev.gaferneira.notificapp.features.webhook.ui

import android.content.Context
import android.text.format.DateUtils
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.domain.model.WebhookTestResult
import java.net.URI

/** Relative "x minutes/hours/days ago" rendering for a delivery timestamp. */
internal fun Long.toRelativeTimeString(): String = DateUtils.getRelativeTimeSpanString(
    this,
    System.currentTimeMillis(),
    DateUtils.MINUTE_IN_MILLIS,
).toString()

/**
 * The `host[:port]` of [url], so a list row never prints a path or query that may carry a token.
 * Falls back to [url] itself when it does not parse.
 */
internal fun webhookHost(url: String): String {
    val uri = runCatching { URI(url) }.getOrNull()
    val host = uri?.host ?: return url
    return if (uri.port != -1) "$host:${uri.port}" else host
}

/** User-facing summary of a test request. The auth value is never part of it: only the variant and HTTP code. */
internal fun WebhookTestResult.message(context: Context): String = when (this) {
    is WebhookTestResult.Success -> context.getString(R.string.webhook_test_success, httpCode)
    is WebhookTestResult.MalformedBody -> context.getString(R.string.webhook_test_malformed_body)
    is WebhookTestResult.ServerError -> context.getString(R.string.webhook_test_server_error, httpCode)
    is WebhookTestResult.NetworkError -> context.getString(R.string.webhook_test_network_error)
    is WebhookTestResult.InvalidHeaderValue -> context.getString(R.string.webhook_test_invalid_header)
    is WebhookTestResult.InvalidUrl -> context.getString(R.string.webhook_test_invalid_url)
    is WebhookTestResult.LocalNetworkDenied -> context.getString(R.string.webhook_test_local_network_denied)
    is WebhookTestResult.TlsError -> context.getString(R.string.webhook_test_tls_error)
}
