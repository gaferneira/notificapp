package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.ExtractedFields
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.SNOOZE_DURATION_MINUTES_KEY
import dev.gaferneira.notificapp.domain.model.SNOOZE_MODE_KEY
import dev.gaferneira.notificapp.domain.model.SnoozeMode
import dev.gaferneira.notificapp.domain.model.SnoozeSchedule
import dev.gaferneira.notificapp.domain.repository.RuleExecutionRepository
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

private class FixedTimeProvider(
    private val fixed: LocalDateTime,
    private val fixedEpochMillis: Long = fixed.toInstant(ZoneOffset.UTC).toEpochMilli(),
    private val zone: ZoneId = ZoneId.of("UTC"),
) : CurrentTimeProvider {
    override fun now(): LocalDateTime = fixed

    override fun nowEpochMillis(): Long = fixedEpochMillis

    override fun zone(): ZoneId = zone
}

class SnoozeActionExecutorTest {

    private fun noopRuleExecutionRepository(): RuleExecutionRepository = mockk {
        coEvery { lastThrottleDeliveryAt(any(), any(), any()) } returns Result.success(null)
    }

    private fun executor(
        controller: SystemNotificationController? = null,
        now: LocalDateTime = LocalDateTime.of(2026, 7, 11, 9, 30),
        nowEpochMillis: Long = now.toInstant(ZoneOffset.UTC).toEpochMilli(),
        ruleExecutionRepository: RuleExecutionRepository = noopRuleExecutionRepository(),
        zone: ZoneId = ZoneId.of("UTC"),
    ) = SnoozeActionExecutor(
        controllerHolder = SystemNotificationControllerHolder().apply { set(controller) },
        timeProvider = FixedTimeProvider(now, nowEpochMillis, zone),
        releaseTracker = SnoozeReleaseTracker(FixedTimeProvider(now, nowEpochMillis, zone)),
        throttleTracker = NotificationThrottleTracker(ruleExecutionRepository, FixedTimeProvider(now, nowEpochMillis, zone)),
    )

    private val madrid = ZoneId.of("Europe/Madrid")

    private suspend fun scheduledSnoozeDelayMs(zonedNow: ZonedDateTime, startHour: Int, startMinute: Int = 0): Long {
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(
            controller,
            now = zonedNow.toLocalDateTime(),
            nowEpochMillis = zonedNow.toInstant().toEpochMilli(),
            zone = zonedNow.zone,
        )
        val action = RuleAction.createScheduledSnooze(id = "a", schedule = SnoozeSchedule(startHour = startHour, startMinute = startMinute))
        executor.execute(createTestNotification(sbnKey = "k"), action, ExtractedFields.EMPTY)
        val delay = slot<Long>()
        verify(exactly = 1) { controller.snooze("k", capture(delay)) }
        return delay.captured
    }

    @Test
    fun `scheduled snooze across spring-forward night is real elapsed time not local difference`() = runTest {
        // Given: Madrid 2026-03-29 01:30 (CET), clocks jump 02:00 -> 03:00; checkpoint 08:00 (CEST)
        val now = ZonedDateTime.of(2026, 3, 29, 1, 30, 0, 0, madrid)

        // When / Then: 5h30 of real time, not the 6h30 local difference
        scheduledSnoozeDelayMs(now, 8) shouldBe (5 * 60 + 30) * 60_000L
    }

    @Test
    fun `scheduled snooze across fall-back night is real elapsed time not local difference`() = runTest {
        // Given: Madrid 2026-10-25 01:30 (CEST), clocks fall 03:00 -> 02:00; checkpoint 08:00 (CET)
        val now = ZonedDateTime.of(2026, 10, 25, 1, 30, 0, 0, madrid)

        // When / Then: 7h30 of real time, not the 6h30 local difference
        scheduledSnoozeDelayMs(now, 8) shouldBe (7 * 60 + 30) * 60_000L
    }

    @Test
    fun `scheduled checkpoint inside the spring-forward gap resolves forward`() = runTest {
        // Given: Madrid 2026-03-29 01:00 (CET) and a 02:30 checkpoint that does not exist
        val now = ZonedDateTime.of(2026, 3, 29, 1, 0, 0, 0, madrid)

        // When / Then: ZonedDateTime shifts it by the gap length to 03:30 CEST = 1h30 of real time
        scheduledSnoozeDelayMs(now, 2, 30) shouldBe 90 * 60_000L
    }

    @Test
    fun `duration mode is unaffected by a DST night`() = runTest {
        // Given: Madrid spring-forward night and a 60-minute duration snooze
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val now = ZonedDateTime.of(2026, 3, 29, 1, 30, 0, 0, madrid)
        val executor = executor(controller, now = now.toLocalDateTime(), nowEpochMillis = now.toInstant().toEpochMilli(), zone = madrid)
        val action = createTestAction(
            type = ActionType.SNOOZE_NOTIFICATION,
            config = mapOf(SNOOZE_MODE_KEY to SnoozeMode.DURATION.name, SNOOZE_DURATION_MINUTES_KEY to "60"),
        )

        // When
        executor.execute(createTestNotification(sbnKey = "k"), action, ExtractedFields.EMPTY)

        // Then: exactly 60 minutes
        verify(exactly = 1) { controller.snooze("k", 60 * 60_000L) }
    }

    @Test
    fun `disconnected controller yields SKIPPED`() = runTest {
        // Given: an executor with no controller set
        val executor = executor(controller = null)
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = createTestAction(type = ActionType.SNOOZE_NOTIFICATION)

        // When: executing the action
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: the outcome is SKIPPED
        outcome shouldBe ActionOutcome.SKIPPED
    }

    @Test
    fun `notification without sbnKey yields SKIPPED`() = runTest {
        // Given: a connected controller but a notification without an sbnKey
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller)
        val notification = createTestNotification(sbnKey = null)
        val action = createTestAction(type = ActionType.SNOOZE_NOTIFICATION)

        // When: executing the action
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: the outcome is SKIPPED and the controller is never invoked
        outcome shouldBe ActionOutcome.SKIPPED
        verify(exactly = 0) { controller.snooze(any(), any()) }
    }

    @Test
    fun `connected controller with a valid key snoozes with duration in ms and yields SUCCESS`() = runTest {
        // Given: a connected controller and a notification with an sbnKey, and a 20-minute snooze config
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller)
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = createTestAction(
            type = ActionType.SNOOZE_NOTIFICATION,
            config = mapOf(SNOOZE_DURATION_MINUTES_KEY to "20"),
        )

        // When: executing the action
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: the controller snoozes with duration converted to ms (20 * 60_000) and outcome is SUCCESS
        outcome shouldBe ActionOutcome.SUCCESS
        verify(exactly = 1) { controller.snooze("sbn-key", 20 * 60_000L) }
    }

    @Test
    fun `scheduled mode snoozes until the next checkpoint`() = runTest {
        // Given: a connected controller, now = 09:30, and a scheduled snooze starting at 10:00
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller, now = LocalDateTime.of(2026, 7, 11, 9, 30))
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = RuleAction.createScheduledSnooze(id = "a", schedule = SnoozeSchedule(startHour = 10, startMinute = 0))

        // When: executing the action
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: it snoozes for exactly 30 minutes (until 10:00) and succeeds
        outcome shouldBe ActionOutcome.SUCCESS
        verify(exactly = 1) { controller.snooze("sbn-key", 30 * 60_000L) }
    }

    @Test
    fun `scheduled mode does not re-snooze a checkpoint's own release`() = runTest {
        // Given: an executor that already scheduled a release for this key
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller, now = LocalDateTime.of(2026, 7, 11, 9, 30))
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = RuleAction.createScheduledSnooze(id = "a", schedule = SnoozeSchedule(startHour = 10, startMinute = 0))
        executor.execute(notification, action, ExtractedFields.EMPTY)

        // When: the notification "reappears" (the same key is processed again)
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: it is left visible - snooze() is called only once (from the first execution)
        outcome shouldBe ActionOutcome.SUCCESS
        verify(exactly = 1) { controller.snooze(any(), any()) }
    }

    @Test
    fun `scheduled mode outside the recurrence window passes through without snoozing`() = runTest {
        // Given: a recurring schedule 09:00-18:00 and a match at 18:15 (past the window end)
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller, now = LocalDateTime.of(2026, 7, 11, 18, 15))
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = RuleAction.createScheduledSnooze(
            id = "a",
            schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0),
        )

        // When: executing the action
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: the notification passes through unsnoozed
        outcome shouldBe ActionOutcome.SUCCESS
        verify(exactly = 0) { controller.snooze(any(), any()) }
    }

    @Test
    fun `scheduled mode with missing schedule config yields SKIPPED`() = runTest {
        // Given: a SCHEDULED-mode action missing its required start-time keys
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller)
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = createTestAction(
            type = ActionType.SNOOZE_NOTIFICATION,
            config = mapOf(SNOOZE_MODE_KEY to SnoozeMode.SCHEDULED.name.lowercase()),
        )

        // When: executing the action
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: the outcome is SKIPPED and the controller is never invoked
        outcome shouldBe ActionOutcome.SKIPPED
        verify(exactly = 0) { controller.snooze(any(), any()) }
    }

    @Test
    fun `throttle mode delivers the first match and leaves it untouched`() = runTest {
        // Given: a throttle action with a 10-minute window
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller, nowEpochMillis = 0L)
        val notification = createTestNotification(sbnKey = "sbn-key", packageName = "com.test.app")
        val action = RuleAction.createThrottleSnooze(id = "a", windowMinutes = 10)

        // When: the first match arrives
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: it delivers and is never cancelled
        outcome shouldBe ActionOutcome.SUCCESS
        verify(exactly = 0) { controller.cancel(any()) }
    }

    @Test
    fun `throttle mode suppresses a second match inside the window`() = runTest {
        // Given: a throttle action with a 10-minute window and an already-delivered first match
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller, nowEpochMillis = 0L)
        val notification = createTestNotification(sbnKey = "sbn-key", packageName = "com.test.app")
        val action = RuleAction.createThrottleSnooze(id = "a", windowMinutes = 10)
        executor.execute(notification, action, ExtractedFields.EMPTY)

        // When: a second match arrives while still inside the window
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: it is suppressed and cancelled
        outcome shouldBe ActionOutcome.SUPPRESSED
        verify(atLeast = 1) { controller.cancel("sbn-key") }
    }

    @Test
    fun `throttle mode delivers again after the window elapses`() = runTest {
        // Given: a throttle action with a 10-minute window, delivered at t=0
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val ruleExecutionRepository = noopRuleExecutionRepository()
        val timeProvider = MutableFixedTimeProvider(LocalDateTime.of(2026, 7, 11, 9, 30), 0L)
        val throttleTracker = NotificationThrottleTracker(ruleExecutionRepository, timeProvider)
        val executor = SnoozeActionExecutor(
            controllerHolder = SystemNotificationControllerHolder().apply { set(controller) },
            timeProvider = timeProvider,
            releaseTracker = SnoozeReleaseTracker(timeProvider),
            throttleTracker = throttleTracker,
        )
        val notification = createTestNotification(sbnKey = "sbn-key", packageName = "com.test.app")
        val action = RuleAction.createThrottleSnooze(id = "a", windowMinutes = 10)
        executor.execute(notification, action, ExtractedFields.EMPTY)

        // When: the window (10 minutes = 600_000ms) has fully elapsed
        timeProvider.fixedEpochMillis = 600_000L
        val outcome = executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: it delivers again
        outcome shouldBe ActionOutcome.SUCCESS
    }

    @Test
    fun `duration mode with zero or negative minutes yields SKIPPED and never snoozes`() = runTest {
        listOf("0", "-15").forEach { minutes ->
            // Given: a DURATION-mode action with a nonsense duration
            val controller = mockk<SystemNotificationController>(relaxed = true)
            val action = createTestAction(
                type = ActionType.SNOOZE_NOTIFICATION,
                config = mapOf(SNOOZE_DURATION_MINUTES_KEY to minutes),
            )

            // When: executing
            val outcome = executor(controller).execute(createTestNotification(sbnKey = "sbn-key"), action, ExtractedFields.EMPTY)

            // Then: skipped, controller untouched
            outcome shouldBe ActionOutcome.SKIPPED
            verify(exactly = 0) { controller.snooze(any(), any()) }
        }
    }

    @Test
    fun `scheduled mode with zero interval yields SKIPPED and never snoozes`() = runTest {
        // Given: a recurring schedule with interval 0 (previously division by zero)
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val action = RuleAction.createScheduledSnooze(
            id = "a",
            schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 0, windowEndHour = 18, windowEndMinute = 0),
        )

        // When
        val outcome = executor(controller).execute(createTestNotification(sbnKey = "sbn-key"), action, ExtractedFields.EMPTY)

        // Then
        outcome shouldBe ActionOutcome.SKIPPED
        verify(exactly = 0) { controller.snooze(any(), any()) }
    }

    @Test
    fun `scheduled snooze outside the window does not mark a release as pending`() = runTest {
        // Given: a 09:00-18:00 recurrence window, a match at 18:15 (pass-through) and a shared tracker
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val time = FixedTimeProvider(LocalDateTime.of(2026, 7, 11, 18, 15))
        val tracker = SnoozeReleaseTracker(time)
        val executor = SnoozeActionExecutor(
            controllerHolder = SystemNotificationControllerHolder().apply { set(controller) },
            timeProvider = time,
            releaseTracker = tracker,
            throttleTracker = NotificationThrottleTracker(noopRuleExecutionRepository(), time),
        )
        val action = RuleAction.createScheduledSnooze(
            id = "a",
            schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0),
        )

        // When: the match passes through
        executor.execute(createTestNotification(sbnKey = "sbn-key"), action, ExtractedFields.EMPTY)

        // Then: nothing was snoozed and no release flag was left behind
        verify(exactly = 0) { controller.snooze(any(), any()) }
        tracker.consumeIfPending("sbn-key") shouldBe false
    }

    @Test
    fun `scheduled snooze marks a release only after actually snoozing`() = runTest {
        // Given: a schedule with a future checkpoint
        val controller = mockk<SystemNotificationController>(relaxed = true)
        val executor = executor(controller, now = LocalDateTime.of(2026, 7, 11, 9, 30))
        val notification = createTestNotification(sbnKey = "sbn-key")
        val action = RuleAction.createScheduledSnooze(id = "a", schedule = SnoozeSchedule(startHour = 10, startMinute = 0))

        // When: the first match snoozes, and the repost (same key) arrives
        executor.execute(notification, action, ExtractedFields.EMPTY)
        executor.execute(notification, action, ExtractedFields.EMPTY)

        // Then: only one snooze was issued - the repost was recognised as the release
        verify(exactly = 1) { controller.snooze("sbn-key", any()) }
    }
}

private class MutableFixedTimeProvider(private val fixed: LocalDateTime, var fixedEpochMillis: Long) : CurrentTimeProvider {
    override fun now(): LocalDateTime = fixed

    override fun nowEpochMillis(): Long = fixedEpochMillis

    override fun zone(): ZoneId = ZoneId.of("UTC")
}
