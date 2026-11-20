package dev.gaferneira.notificapp.core.network

import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.domain.model.WebhookTestResult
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
import org.junit.jupiter.api.Test
import java.io.IOException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

@OptIn(ExperimentalCoroutinesApi::class)
class WebhookTestClientTest {

    private val testDispatcher = StandardTestDispatcher()
    private val okHttpClient: OkHttpClient = mockk()
    private val localNetworkAccess = FakeLocalNetworkAccess()
    private val testClient = WebhookTestClient(okHttpClient, localNetworkAccess, testDispatcher)

    @Test
    fun `blocked local network returns LocalNetworkDenied without calling OkHttp`() = runTest(testDispatcher) {
        localNetworkAccess.blocked = true
        val webhook = Webhook(id = "wh-1", name = "Homelab", url = "http://192.168.1.50/hook")

        val result = testClient.post(webhook)

        result shouldBe WebhookTestResult.LocalNetworkDenied
        verify(exactly = 0) { okHttpClient.newCall(any()) }
    }

    private fun stubCallThrowing(e: IOException) {
        val call: Call = mockk()
        every { okHttpClient.newCall(any()) } returns call
        every { call.execute() } throws e
    }

    private val webhook = Webhook(id = "wh-1", name = "Homelab", url = "https://ha.local/hook")

    @Test
    fun `SSLHandshakeException is reported as TlsError`() = runTest(testDispatcher) {
        stubCallThrowing(SSLHandshakeException("bad cert"))

        testClient.post(webhook) shouldBe WebhookTestResult.TlsError
    }

    @Test
    fun `SSLPeerUnverifiedException is reported as TlsError`() = runTest(testDispatcher) {
        stubCallThrowing(SSLPeerUnverifiedException("hostname mismatch"))

        testClient.post(webhook) shouldBe WebhookTestResult.TlsError
    }

    @Test
    fun `generic SSLException stays NetworkError`() = runTest(testDispatcher) {
        stubCallThrowing(SSLException("connection reset"))

        testClient.post(webhook) shouldBe WebhookTestResult.NetworkError
    }
}
