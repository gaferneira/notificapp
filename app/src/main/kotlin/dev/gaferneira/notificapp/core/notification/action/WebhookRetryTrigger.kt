package dev.gaferneira.notificapp.core.notification.action

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.domain.action.WebhookRetryScheduler
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point for "retry unresolved webhook deliveries now": enqueues
 * [WebhookRetrySweepWorker] as unique work (REPLACE) in a given [WebhookRetrySweepWorker.Mode].
 * Each mode has its own unique work name so an automatic trigger never replaces a pending manual
 * one. Automatic: app start and validated network changes (via [NetworkRetryDebouncer]). Manual:
 * the webhook list's "Retry" action.
 */
@Singleton
class WebhookRetryTrigger @Inject constructor(
    @ApplicationContext private val context: Context,
) : WebhookRetryScheduler {

    /** Manual retry: re-sends all unresolved deliveries (failed ones too), or only those of [webhookId]. */
    override fun retryNow(webhookId: String?) {
        enqueueSweep(WebhookRetrySweepWorker.Mode.MANUAL, webhookId, WebhookRetrySweepWorker.UNIQUE_WORK_NAME_MANUAL)
    }

    /** Automatic retry: re-sends only rows still waiting for connectivity or permission, for all webhooks. */
    fun retryAutomatically() {
        enqueueSweep(WebhookRetrySweepWorker.Mode.AUTOMATIC, null, WebhookRetrySweepWorker.UNIQUE_WORK_NAME_AUTOMATIC)
    }

    private fun enqueueSweep(mode: WebhookRetrySweepWorker.Mode, webhookId: String?, uniqueName: String) {
        val request = OneTimeWorkRequestBuilder<WebhookRetrySweepWorker>()
            .setInputData(
                workDataOf(
                    WebhookRetrySweepWorker.KEY_WEBHOOK_ID to webhookId,
                    WebhookRetrySweepWorker.KEY_MODE to mode.name,
                ),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
    }
}
