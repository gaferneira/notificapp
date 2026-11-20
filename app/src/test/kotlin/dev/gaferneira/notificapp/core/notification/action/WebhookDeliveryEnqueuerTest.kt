package dev.gaferneira.notificapp.core.notification.action

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import dev.gaferneira.notificapp.domain.model.WebhookDelivery
import dev.gaferneira.notificapp.testutil.fakes.FakeWebhookDeliveryRepository
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs on the JVM via Robolectric (JUnit 4 runner, Vintage engine) with WorkManager's test driver. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebhookDeliveryEnqueuerTest {

    private lateinit var context: Context
    private lateinit var enqueuer: WebhookDeliveryEnqueuer
    private val delivery = WebhookDelivery(id = "d-1", webhookId = "wh-1", payload = "{}")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        enqueuer = WebhookDeliveryEnqueuer(context, FakeWebhookDeliveryRepository())
    }

    @Test
    fun `first enqueue uses the unique name webhook_delivery_id`(): Unit = runBlocking {
        enqueuer.enqueue(delivery)

        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork("webhook_delivery_d-1").get()
        infos.size shouldBe 1
        WebhookDeliveryEnqueuer.uniqueWorkName("d-1") shouldBe "webhook_delivery_d-1"
    }

    @Test
    fun `isAttemptRunning is false for an enqueued attempt that has not started`(): Unit = runBlocking {
        enqueuer.enqueue(delivery)

        enqueuer.isAttemptRunning("d-1") shouldBe false
        WorkManager.getInstance(context).getWorkInfosForUniqueWork("webhook_delivery_d-1").get()
            .single().state shouldBe WorkInfo.State.ENQUEUED
    }

    @Test
    fun `isAttemptRunning is false when no work exists for the delivery`(): Unit = runBlocking {
        enqueuer.isAttemptRunning("unknown") shouldBe false
    }
}
