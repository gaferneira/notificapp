package dev.gaferneira.notificapp.core.network

import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.testutil.fakes.FakeLocalNetworkAccess
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/**
 * Unit tests for [WebhookDeliveryClient]'s outcome classification per design.md's Testing
 * Strategy: 200/201 -> Delivered, 500/408/429 -> ServerError, 400/401/404 -> ClientError,
 * IOException -> NetworkError.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WebhookDeliveryClientTest {

    private val testDispatcher = StandardTestDispatcher()
    private val okHttpClient: OkHttpClient = mockk()
    private val localNetworkAccess = FakeLocalNetworkAccess()
    private val deliveryClient = WebhookDeliveryClient(okHttpClient, localNetworkAccess, testDispatcher)

    private fun webhook(url: String = "https://ha.local/api/hook") = Webhook(id = "wh-1", name = "Home Assistant", url = url)

    private fun mockResponse(code: Int): Response = mockk {
        every { this@mockk.code } returns code
        every { close() } returns Unit
    }

    private fun stubCallReturning(code: Int) {
        val call: Call = mockk()
        every { okHttpClient.newCall(any()) } returns call
        every { call.execute() } returns mockResponse(code)
    }

    @Test
    fun `blocked local network returns LocalNetworkDenied without calling OkHttp`() = runTest(testDispatcher) {
        localNetworkAccess.blocked = true

        val result = deliveryClient.post(webhook("http://192.168.1.50/hook"), "{}")

        result shouldBe DeliveryResult.LocalNetworkDenied
        verify(exactly = 0) { okHttpClient.newCall(any()) }
    }

    @Test
    fun `200 is classified as Delivered`() = runTest(testDispatcher) {
        stubCallReturning(200)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.Delivered(200)
    }

    @Test
    fun `201 is classified as Delivered`() = runTest(testDispatcher) {
        stubCallReturning(201)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.Delivered(201)
    }

    @Test
    fun `500 is classified as ServerError`() = runTest(testDispatcher) {
        stubCallReturning(500)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ServerError(500)
    }

    @Test
    fun `408 is classified as ServerError`() = runTest(testDispatcher) {
        stubCallReturning(408)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ServerError(408)
    }

    @Test
    fun `429 is classified as ServerError`() = runTest(testDispatcher) {
        stubCallReturning(429)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ServerError(429)
    }

    @Test
    fun `400 is classified as ClientError`() = runTest(testDispatcher) {
        stubCallReturning(400)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ClientError(400)
    }

    @Test
    fun `401 is classified as ClientError`() = runTest(testDispatcher) {
        stubCallReturning(401)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ClientError(401)
    }

    @Test
    fun `404 is classified as ClientError`() = runTest(testDispatcher) {
        stubCallReturning(404)

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ClientError(404)
    }

    @Test
    fun `IOException is classified as NetworkError`() = runTest(testDispatcher) {
        val call: Call = mockk()
        every { okHttpClient.newCall(any()) } returns call
        every { call.execute() } throws IOException("connection refused")

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.NetworkError
    }

    private fun stubCallThrowing(e: IOException) {
        val call: Call = mockk()
        every { okHttpClient.newCall(any()) } returns call
        every { call.execute() } throws e
    }

    @Test
    fun `SSLHandshakeException is classified as ClientError config error`() = runTest(testDispatcher) {
        stubCallThrowing(SSLHandshakeException("bad cert"))

        deliveryClient.post(webhook(), "{}") shouldBe DeliveryResult.ClientError(0)
    }

    @Test
    fun `SSLPeerUnverifiedException is classified as ClientError config error`() = runTest(testDispatcher) {
        stubCallThrowing(SSLPeerUnverifiedException("hostname mismatch"))

        deliveryClient.post(webhook(), "{}") shouldBe DeliveryResult.ClientError(0)
    }

    @Test
    fun `generic SSLException stays NetworkError`() = runTest(testDispatcher) {
        stubCallThrowing(SSLException("connection reset"))

        deliveryClient.post(webhook(), "{}") shouldBe DeliveryResult.NetworkError
    }

    @Test
    fun `timeout after connecting is classified as ServerError, not NetworkError`() = runTest(testDispatcher) {
        val call: Call = mockk()
        every { okHttpClient.newCall(any()) } answers {
            // Simulate ConnectionPhaseListener.connectionAcquired having fired for this call.
            firstArg<Request>().tag(ConnectionState::class.java)!!.established = true
            call
        }
        every { call.execute() } throws SocketTimeoutException("timeout")

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.ServerError(408)
    }

    @Test
    fun `timeout before connecting is classified as NetworkError`() = runTest(testDispatcher) {
        val call: Call = mockk()
        every { okHttpClient.newCall(any()) } returns call
        every { call.execute() } throws SocketTimeoutException("connect timed out")

        val result = deliveryClient.post(webhook(), "{}")

        result shouldBe DeliveryResult.NetworkError
    }

    @Test
    fun `invalid url is classified as ClientError without throwing`() = runTest(testDispatcher) {
        val result = deliveryClient.post(webhook(url = "not-a-valid-url"), "{}")

        result shouldBe DeliveryResult.ClientError(0)
    }
}
