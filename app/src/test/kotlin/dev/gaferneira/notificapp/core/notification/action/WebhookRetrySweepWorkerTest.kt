package dev.gaferneira.notificapp.core.notification.action

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import dev.gaferneira.notificapp.domain.model.WebhookDelivery
import dev.gaferneira.notificapp.domain.model.WebhookFailureType
import dev.gaferneira.notificapp.testutil.fakes.FakeWebhookDeliveryRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import androidx.work.ListenableWorker.Result as WorkResult

@OptIn(ExperimentalCoroutinesApi::class)
class WebhookRetrySweepWorkerTest {

    private val testDispatcher = StandardTestDispatcher()
    private val enqueuer: WebhookDeliveryEnqueuer = mockk()

    private val pending = WebhookDelivery(id = "d-pending", webhookId = "wh-1", payload = "{}")
    private val waiting = WebhookDelivery(id = "d-waiting", webhookId = "wh-1", payload = "{}", failureType = WebhookFailureType.NETWORK)
    private val lanDenied = WebhookDelivery(id = "d-lan", webhookId = "wh-1", payload = "{}", failureType = WebhookFailureType.LOCAL_NETWORK)
    private val client = WebhookDelivery(id = "d-client", webhookId = "wh-2", payload = "{}", failureType = WebhookFailureType.CLIENT)
    private val server = WebhookDelivery(id = "d-server", webhookId = "wh-2", payload = "{}", failureType = WebhookFailureType.SERVER, attemptCount = 4)
    private val all = listOf(pending, waiting, lanDenied, client, server)

    private fun buildWorker(mode: WebhookRetrySweepWorker.Mode, webhookId: String? = null): WebhookRetrySweepWorker {
        val deliveryRepo = FakeWebhookDeliveryRepository(all)
        val context: Context = mockk(relaxed = true)
        val factory = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker = WebhookRetrySweepWorker(appContext, workerParameters, deliveryRepo, enqueuer, testDispatcher)
        }
        return TestListenableWorkerBuilder.from(context, WebhookRetrySweepWorker::class.java)
            .setWorkerFactory(factory)
            .setInputData(
                workDataOf(
                    WebhookRetrySweepWorker.KEY_MODE to mode.name,
                    WebhookRetrySweepWorker.KEY_WEBHOOK_ID to webhookId,
                ),
            )
            .build()
    }

    private fun verifyEnqueued(vararg expected: WebhookDelivery) {
        expected.forEach {
            coVerify(exactly = 1) { enqueuer.enqueue(it.copy(failureType = null), 0L, ExistingWorkPolicy.REPLACE) }
        }
        coVerify(exactly = expected.size) { enqueuer.enqueue(any(), any(), any()) }
    }

    @BeforeEach
    fun setUp() {
        coEvery { enqueuer.enqueue(any(), any(), any()) } returns Unit
        coEvery { enqueuer.isAttemptRunning(any()) } returns false
    }

    @Test
    fun `automatic sweep re-enqueues pending, NETWORK and LOCAL_NETWORK rows and skips CLIENT and SERVER`() = runTest(testDispatcher) {
        val result = buildWorker(WebhookRetrySweepWorker.Mode.AUTOMATIC).doWork()

        result shouldBe WorkResult.success()
        verifyEnqueued(pending, waiting, lanDenied)
    }

    @Test
    fun `manual sweep re-enqueues every unresolved row including failed ones`() = runTest(testDispatcher) {
        buildWorker(WebhookRetrySweepWorker.Mode.MANUAL).doWork()

        verifyEnqueued(*all.toTypedArray())
    }

    @Test
    fun `manual sweep with a webhook id only re-enqueues that webhook's rows`() = runTest(testDispatcher) {
        buildWorker(WebhookRetrySweepWorker.Mode.MANUAL, webhookId = "wh-2").doWork()

        verifyEnqueued(client, server)
    }

    @Test
    fun `automatic sweep skips a row whose attempt is running`() = runTest(testDispatcher) {
        coEvery { enqueuer.isAttemptRunning("d-waiting") } returns true

        buildWorker(WebhookRetrySweepWorker.Mode.AUTOMATIC).doWork()

        verifyEnqueued(pending, lanDenied)
    }

    @Test
    fun `manual sweep skips a row whose attempt is running`() = runTest(testDispatcher) {
        coEvery { enqueuer.isAttemptRunning("d-server") } returns true

        buildWorker(WebhookRetrySweepWorker.Mode.MANUAL).doWork()

        verifyEnqueued(pending, waiting, lanDenied, client)
    }
}
