package dev.gaferneira.notificapp.core.network

import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.domain.model.HttpMethod
import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.domain.model.WebhookAuth
import dev.gaferneira.notificapp.domain.network.LocalNetworkAccess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

private val JSON_MEDIA_TYPE = "application/json".toMediaType()
private const val AUTHORIZATION_HEADER = "Authorization"

/** Config error building the request (bad URL or a disallowed header value) - not an HTTP response. */
private const val CONFIG_ERROR_HTTP_CODE = 0

private const val HTTP_REQUEST_TIMEOUT = 408
private const val HTTP_TOO_MANY_REQUESTS = 429

/**
 * Sends a real `SEND_WEBHOOK` delivery [post] to a user-configured [Webhook], classifying the
 * outcome into a [DeliveryResult] for `WebhookDeliveryWorker`'s retry decision (design.md's Data
 * Flow table). Shares the [NetworkModule][dev.gaferneira.notificapp.core.di.NetworkModule]
 * `OkHttpClient` with `WebhookTestClient` - distinct because delivery sends a custom [body] and
 * needs 3-way classification, while the test flow sends a fixed sample body.
 *
 * Failures are classified by connection phase (see [ConnectionPhaseListener]): anything before a
 * connection is established is [DeliveryResult.NetworkError]; after it, a socket timeout is a
 * [DeliveryResult.ServerError]. This relies on the injected [OkHttpClient] being built with
 * [ConnectionPhaseListener.FACTORY] (done in `NetworkModule`).
 *
 * Never throws, never logs URL/headers/body/exception message (only `webhook.id`) - see
 * design.md's no-log guarantee.
 */
internal class WebhookDeliveryClient @Inject constructor(
    private val client: OkHttpClient,
    private val localNetworkAccess: LocalNetworkAccess,
    @Dispatcher(DispatcherType.IO) private val io: CoroutineDispatcher,
) {

    suspend fun post(webhook: Webhook, body: String): DeliveryResult = withContext(io) {
        if (localNetworkAccess.isBlocked(webhook.url)) {
            Timber.w("Local network access denied for webhook %s", webhook.id)
            return@withContext DeliveryResult.LocalNetworkDenied
        }
        val connection = ConnectionState()
        try {
            val request = buildRequest(webhook, body, connection)
            client.newCall(request).execute().use { response ->
                classify(response.code)
            }
        } catch (e: IllegalArgumentException) {
            // Request.Builder.url() rejected webhook.url, or Headers.Builder.add() rejected a
            // disallowed header value. Never log the raw exception message/cause.
            Timber.e("Invalid request config for webhook %s", webhook.id)
            DeliveryResult.ClientError(CONFIG_ERROR_HTTP_CODE)
        } catch (e: SSLHandshakeException) {
            // TLS failures (untrusted/expired/mismatched certificate) never fix themselves: a
            // config error, not a network blip. Must precede IOException. Log only the webhook id.
            Timber.e("TLS handshake failed for webhook %s", webhook.id)
            DeliveryResult.ClientError(CONFIG_ERROR_HTTP_CODE)
        } catch (e: SSLPeerUnverifiedException) {
            Timber.e("TLS peer verification failed for webhook %s", webhook.id)
            DeliveryResult.ClientError(CONFIG_ERROR_HTTP_CODE)
        } catch (e: SocketTimeoutException) {
            // Must be caught before IOException (its parent). A timeout AFTER connecting means the
            // endpoint did not answer in time: a server failure (spec: "Timeout retried as server
            // failure"), reported as 408 since no HTTP response was received. A timeout BEFORE
            // connecting (connect timeout to an unreachable/private IP) means the target is not
            // reachable from here: a network failure.
            if (connection.established) {
                Timber.e("Timeout delivering webhook %s", webhook.id)
                DeliveryResult.ServerError(HTTP_REQUEST_TIMEOUT)
            } else {
                Timber.e("Connect timeout delivering webhook %s", webhook.id)
                DeliveryResult.NetworkError
            }
        } catch (e: IOException) {
            Timber.e("Network error delivering webhook %s", webhook.id)
            DeliveryResult.NetworkError
        }
    }

    private fun classify(httpCode: Int): DeliveryResult = when {
        httpCode in HTTP_SUCCESS_RANGE -> DeliveryResult.Delivered(httpCode)
        httpCode in HTTP_SERVER_ERROR_RANGE || httpCode == HTTP_REQUEST_TIMEOUT || httpCode == HTTP_TOO_MANY_REQUESTS -> DeliveryResult.ServerError(httpCode)
        else -> DeliveryResult.ClientError(httpCode)
    }

    private fun buildRequest(webhook: Webhook, body: String, connection: ConnectionState): Request {
        val headersBuilder = Headers.Builder()
        webhook.headers.forEach { (name, value) -> headersBuilder.add(name, value) }
        when (val auth = webhook.auth) {
            is WebhookAuth.None -> Unit
            is WebhookAuth.ApiKeyHeader -> headersBuilder.add(auth.headerName, auth.value)
            is WebhookAuth.BearerToken -> headersBuilder.add(AUTHORIZATION_HEADER, "Bearer ${auth.value}")
        }

        val httpUrl = webhook.url.toHttpUrlOrNull()?.newBuilder()?.apply {
            webhook.queryParams.forEach { (key, value) -> addQueryParameter(key, value) }
        }?.build() ?: throw IllegalArgumentException("Invalid URL")

        val requestBody = if (webhook.method == HttpMethod.GET) null else body.toRequestBody(JSON_MEDIA_TYPE)

        return Request.Builder()
            .url(httpUrl)
            .headers(headersBuilder.build())
            .method(webhook.method.name, requestBody)
            .tag(ConnectionState::class.java, connection)
            .build()
    }

    private companion object {
        val HTTP_SUCCESS_RANGE = 200..299
        val HTTP_SERVER_ERROR_RANGE = 500..599
    }
}
