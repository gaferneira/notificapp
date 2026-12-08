package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.action.ActionExecutor
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ExtractedFields
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.SnoozeMode
import dev.gaferneira.notificapp.domain.model.SnoozeSchedule
import dev.gaferneira.notificapp.domain.model.getSnoozeMode
import dev.gaferneira.notificapp.domain.model.getSnoozeSchedule
import dev.gaferneira.notificapp.domain.model.getThrottleResetAt
import dev.gaferneira.notificapp.domain.model.getThrottleWindowMinutes
import dev.gaferneira.notificapp.domain.model.getValidSnoozeDurationMinutes
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Executes [dev.gaferneira.notificapp.domain.model.ActionType.SNOOZE_NOTIFICATION] by snoozing
 * the system notification through the currently connected [SystemNotificationController].
 *
 * [SnoozeMode.DURATION] snoozes for a fixed relative duration. [SnoozeMode.SCHEDULED] snoozes
 * until the next checkpoint computed by [SnoozeScheduleCalculator], or passes the notification
 * through unsnoozed when outside a configured recurrence window. [SnoozeMode.THROTTLE] lets the
 * first match in a rolling window through and drops (cancels, never re-delivers) every further
 * match inside that window. DURATION and SCHEDULED record the expected release in
 * [SnoozeReleaseTracker]; the pipeline ([dev.gaferneira.notificapp.core.notification.ProcessNotificationUseCase])
 * consumes it so the OS re-post is neither re-processed nor re-snoozed. See `docs/specs/snooze-scheduling/spec.md`.
 */
class SnoozeActionExecutor @Inject constructor(
    private val controllerHolder: SystemNotificationControllerHolder,
    private val timeProvider: CurrentTimeProvider,
    private val releaseTracker: SnoozeReleaseTracker,
    private val throttleTracker: NotificationThrottleTracker,
) : ActionExecutor {

    override suspend fun execute(notification: Notification, action: RuleAction, extractedFields: ExtractedFields): ActionOutcome {
        val controller = controllerHolder.get()
        val sbnKey = notification.sbnKey
        return when {
            controller == null -> {
                Timber.w("Cannot snooze notification ${notification.id}: listener not connected")
                ActionOutcome.SKIPPED
            }
            sbnKey == null -> {
                Timber.w("Cannot snooze notification ${notification.id}: no SBN key")
                ActionOutcome.SKIPPED
            }
            else -> when (action.getSnoozeMode()) {
                SnoozeMode.DURATION -> executeDuration(controller, sbnKey, notification, action)
                SnoozeMode.SCHEDULED -> executeScheduled(controller, sbnKey, notification, action)
                SnoozeMode.THROTTLE -> executeThrottle(controller, sbnKey, notification, action)
            }
        }
    }

    private suspend fun executeDuration(
        controller: SystemNotificationController,
        sbnKey: String,
        notification: Notification,
        action: RuleAction,
    ): ActionOutcome {
        val durationMinutes = action.getValidSnoozeDurationMinutes()
        return when {
            durationMinutes == null -> {
                Timber.w("Cannot snooze notification ${notification.id}: invalid snooze duration")
                ActionOutcome.SKIPPED
            }
            else -> {
                val durationMs = durationMinutes * 60_000L
                controller.snooze(sbnKey, durationMs)
                releaseTracker.markPending(sbnKey, durationMs)
                Timber.d("Snoozed notification ${notification.id} for $durationMinutes minutes")
                ActionOutcome.SUCCESS
            }
        }
    }

    private suspend fun executeScheduled(
        controller: SystemNotificationController,
        sbnKey: String,
        notification: Notification,
        action: RuleAction,
    ): ActionOutcome {
        val schedule = action.getSnoozeSchedule()
        return if (schedule == null) {
            Timber.w("Cannot schedule-snooze notification ${notification.id}: invalid schedule config")
            ActionOutcome.SKIPPED
        } else {
            deliverScheduledSnooze(controller, sbnKey, notification, schedule)
        }
    }

    private suspend fun deliverScheduledSnooze(
        controller: SystemNotificationController,
        sbnKey: String,
        notification: Notification,
        schedule: SnoozeSchedule,
    ): ActionOutcome {
        // "Now" is derived from a single instant so the calculator and the delay cannot disagree.
        val zone = timeProvider.zone()
        val nowMs = timeProvider.nowEpochMillis()
        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone)
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)
        // Checkpoints are wall-clock times; resolve them in the device zone (a DST gap shifts
        // forward) and subtract the real instant, so a DST change cannot skew the release by an hour.
        val durationMs = checkpoint?.let { it.atZone(zone).toInstant().toEpochMilli() - nowMs }
        when {
            checkpoint == null -> Timber.d("Notification ${notification.id} is outside the snooze window, passing through")
            durationMs == null || durationMs <= 0L ->
                Timber.w("Snooze checkpoint $checkpoint is not in the future for notification ${notification.id}, passing through")
            else -> {
                controller.snooze(sbnKey, durationMs)
                releaseTracker.markPending(sbnKey, durationMs)
                Timber.d("Snoozed notification ${notification.id} until $checkpoint")
            }
        }
        return ActionOutcome.SUCCESS
    }

    private suspend fun executeThrottle(
        controller: SystemNotificationController,
        sbnKey: String,
        notification: Notification,
        action: RuleAction,
    ): ActionOutcome {
        val windowMs = action.getThrottleWindowMinutes() * 60_000L
        val deliver = throttleTracker.shouldDeliver(
            actionId = action.id,
            packageName = notification.packageName,
            windowMs = windowMs,
            resetAt = action.getThrottleResetAt(),
        )
        return if (deliver) {
            Timber.d("Throttle window opened for notification ${notification.id}, leaving it visible")
            ActionOutcome.SUCCESS
        } else {
            controller.cancel(sbnKey)
            Timber.d("Throttle window still open for notification ${notification.id}, suppressing")
            ActionOutcome.SUPPRESSED
        }
    }
}
