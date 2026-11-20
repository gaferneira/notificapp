package dev.gaferneira.notificapp.core.notification.action

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.domain.model.WebhookFailureType
import dev.gaferneira.notificapp.domain.repository.WebhookDeliveryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import timber.log.Timber
import androidx.work.ListenableWorker.Result as WorkResult

/**
 * Re-enqueues unresolved `webhook_deliveries` rows for an immediate delivery attempt, reset to
 * `PENDING`, so deliveries survive process death and are retried as soon as something suggests the
 * target may be reachable. Started via [WebhookRetryTrigger] in one of two [Mode]s:
 * - [Mode.AUTOMATIC] (app start, validated network change): only rows that are still waiting for
 *   connectivity or permission (failure type null, NETWORK or LOCAL_NETWORK). Permanently failed
 *   rows (CLIENT, exhausted SERVER) are never re-sent automatically.
 * - [Mode.MANUAL] (user "Retry"): every unresolved row, failed ones included.
 *
 * When [KEY_WEBHOOK_ID] is in the input data only that webhook's rows are considered. Rows whose
 * delivery attempt is running right now are skipped (REPLACE would cancel it and risk a duplicate
 * send). Re-enqueues use [ExistingWorkPolicy.REPLACE] (at-least-once, see [WebhookDeliveryEnqueuer]).
 */
@HiltWorker
class WebhookRetrySweepWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val deliveryRepo: WebhookDeliveryRepository,
    private val enqueuer: WebhookDeliveryEnqueuer,
    @Dispatcher(DispatcherType.IO) private val io: CoroutineDispatcher,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): WorkResult = withContext(io) {
        val webhookId = inputData.getString(KEY_WEBHOOK_ID)
        val mode = Mode.fromName(inputData.getString(KEY_MODE))
        deliveryRepo.getAllUnresolved().fold(
            onSuccess = { unresolved ->
                val inScope = unresolved.filter { webhookId == null || it.webhookId == webhookId }
                val toRetry = inScope.filter { mode == Mode.MANUAL || it.failureType in AUTOMATIC_RETRYABLE }
                var skippedRunning = 0
                toRetry.forEach { delivery ->
                    if (enqueuer.isAttemptRunning(delivery.id)) {
                        skippedRunning++
                    } else {
                        enqueuer.enqueue(delivery.copy(failureType = null), existingWorkPolicy = ExistingWorkPolicy.REPLACE)
                    }
                }
                Timber.d("Retry sweep ($mode): re-enqueued ${toRetry.size - skippedRunning}, skipped $skippedRunning running")
                WorkResult.success()
            },
            onFailure = {
                Timber.e("Failed to load unresolved webhook deliveries for retry sweep")
                WorkResult.failure()
            },
        )
    }

    /** Which rows a sweep re-sends; see the class KDoc. */
    enum class Mode {
        AUTOMATIC,
        MANUAL,
        ;

        companion object {
            /** Unknown/missing names fall back to the conservative [AUTOMATIC]. */
            fun fromName(name: String?): Mode = entries.firstOrNull { it.name == name } ?: AUTOMATIC
        }
    }

    companion object {
        /** Separate unique names per mode so an automatic trigger never replaces a pending manual sweep. */
        const val UNIQUE_WORK_NAME_MANUAL = "webhook_retry_sweep_manual"
        const val UNIQUE_WORK_NAME_AUTOMATIC = "webhook_retry_sweep_auto"

        /** [androidx.work.Data] key carrying the [Mode] name. */
        const val KEY_MODE = "sweep_mode"

        private val AUTOMATIC_RETRYABLE = setOf(null, WebhookFailureType.NETWORK, WebhookFailureType.LOCAL_NETWORK)

        /** Optional [androidx.work.Data] key: restrict the sweep to this webhook's deliveries. */
        const val KEY_WEBHOOK_ID = "webhook_id"
    }
}
