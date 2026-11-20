package dev.gaferneira.notificapp.core.network

import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.testutil.fakes.FakeLocalNetworkAccess
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit

/**
 * Connection-phase classification against a real [MockWebServer] and a real [OkHttpClient] wired
 * with [ConnectionPhaseListener.FACTORY]: failures before connecting are network errors; a read
 * timeout after connecting is a server error.
 */
class WebhookDeliveryClientConnectionPhaseTest {

    private val server = MockWebServer()

    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.MILLISECONDS)
        .eventListenerFactory(ConnectionPhaseListener.FACTORY)
        .build()

    private val deliveryClient = WebhookDeliveryClient(client, FakeLocalNetworkAccess(), kotlinx.coroutines.Dispatchers.Unconfined)

    private fun webhook(url: String) = Webhook(id = "wh-1", name = "Local", url = url)

    @AfterEach
    fun tearDown() {
        runCatching { server.shutdown() }
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    @Test
    fun `connection refused before connecting is classified as NetworkError`() = runBlocking {
        server.start()
        val url = server.url("/hook").toString()
        server.shutdown()

        val result = deliveryClient.post(webhook(url), "{}")

        result shouldBe DeliveryResult.NetworkError
    }

    @Test
    fun `read timeout after connecting is classified as ServerError 408`() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        server.start()

        val result = deliveryClient.post(webhook(server.url("/hook").toString()), "{}")

        result shouldBe DeliveryResult.ServerError(408)
    }

    @Test
    fun `connection dropped after connecting is classified as NetworkError`() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.start()

        val result = deliveryClient.post(webhook(server.url("/hook").toString()), "{}")

        result shouldBe DeliveryResult.NetworkError
    }

    @Test
    fun `successful response is classified as Delivered`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200))
        server.start()

        val result = deliveryClient.post(webhook(server.url("/hook").toString()), "{}")

        result shouldBe DeliveryResult.Delivered(200)
    }
}
