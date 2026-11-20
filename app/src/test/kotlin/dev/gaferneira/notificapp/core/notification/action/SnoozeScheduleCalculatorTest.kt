package dev.gaferneira.notificapp.core.notification.action

import dev.gaferneira.notificapp.domain.model.SnoozeSchedule
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDateTime

class SnoozeScheduleCalculatorTest {

    @Test
    fun `single daily checkpoint before start time snoozes until today's start`() {
        // Given: a schedule with no interval (single daily checkpoint at 09:00) and now before it
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 8, 45)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it lands on today's start time
        checkpoint shouldBe LocalDateTime.of(2026, 7, 11, 9, 0)
    }

    @Test
    fun `single daily checkpoint after start time rolls to tomorrow`() {
        // Given: a schedule with no interval and now after today's start time
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 10, 0)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it rolls to the same time tomorrow
        checkpoint shouldBe LocalDateTime.of(2026, 7, 12, 9, 0)
    }

    @Test
    fun `recurring schedule before start time snoozes until today's start`() {
        // Given: a recurring schedule and now before the start time
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 7, 0)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it lands on today's start time
        checkpoint shouldBe LocalDateTime.of(2026, 7, 11, 9, 0)
    }

    @Test
    fun `recurring schedule mid-window snoozes until the next interval boundary`() {
        // Given: start 09:00, interval 60 min, window end 18:00, now 09:30
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 9, 30)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it lands on the next hourly boundary (10:00)
        checkpoint shouldBe LocalDateTime.of(2026, 7, 11, 10, 0)
    }

    @Test
    fun `recurring schedule exactly at a checkpoint returns the following checkpoint`() {
        // Given: start 09:00, interval 60 min, now exactly at 10:00
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 10, 0)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it lands on the following boundary (11:00), never the current instant
        checkpoint shouldBe LocalDateTime.of(2026, 7, 11, 11, 0)
    }

    @Test
    fun `recurring schedule exactly at window end passes through`() {
        // Given: start 09:00, interval 60 min, window end 18:00, now exactly 18:00
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 18, 0)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it passes through (window end is exclusive)
        checkpoint.shouldBeNull()
    }

    @Test
    fun `recurring schedule past window end passes through`() {
        // Given: start 09:00, interval 60 min, window end 18:00, now 18:15
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60, windowEndHour = 18, windowEndMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 18, 15)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it passes through
        checkpoint.shouldBeNull()
    }

    @Test
    fun `recurring schedule whose computed checkpoint would land at or after window end passes through`() {
        // Given: start 09:00, interval 540 min (9h), window end 18:00, now 09:30 - the only
        // checkpoint after start (18:00) lands exactly at the window end
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 540, windowEndHour = 18, windowEndMinute = 0)
        val now = LocalDateTime.of(2026, 7, 11, 9, 30)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it passes through rather than landing on/after the window end
        checkpoint.shouldBeNull()
    }

    @Test
    fun `recurring schedule without a window end passes through`() {
        // Given: an interval configured but no window end (invalid/incomplete configuration)
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 60)
        val now = LocalDateTime.of(2026, 7, 11, 9, 30)

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it passes through rather than recurring forever
        checkpoint.shouldBeNull()
    }

    @Test
    fun `single daily checkpoint with weekday filter on a scheduled day snoozes until today's start`() {
        // Given: a schedule with no interval (single daily checkpoint at 09:00), weekdays Mon-Fri,
        // and now on Friday before the start time
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )
        val now = LocalDateTime.of(2026, 7, 10, 8, 45) // Friday, 08:45

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it lands on today's start time (Friday 09:00)
        checkpoint shouldBe LocalDateTime.of(2026, 7, 10, 9, 0)
    }

    @Test
    fun `single daily checkpoint with weekday filter on non-scheduled day skips to next scheduled day`() {
        // Given: a schedule with weekdays Mon-Fri and now on Saturday morning
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )
        val now = LocalDateTime.of(2026, 7, 11, 8, 45) // Saturday, 08:45

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it skips to Monday 09:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 13, 9, 0) // Monday
    }

    @Test
    fun `recurring schedule with weekday filter on a scheduled day computes next checkpoint`() {
        // Given: a recurring schedule (09:00-18:00 hourly), weekdays Mon-Fri, and now on Friday at 09:30
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            intervalMinutes = 60,
            windowEndHour = 18,
            windowEndMinute = 0,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )
        val now = LocalDateTime.of(2026, 7, 10, 9, 30) // Friday, 09:30

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it computes the next hourly checkpoint on Friday (10:00)
        checkpoint shouldBe LocalDateTime.of(2026, 7, 10, 10, 0)
    }

    @Test
    fun `recurring schedule with weekday filter on non-scheduled day skips to next day's start time`() {
        // Given: a recurring schedule with weekdays Mon-Fri and now on Saturday at 09:30
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            intervalMinutes = 60,
            windowEndHour = 18,
            windowEndMinute = 0,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )
        val now = LocalDateTime.of(2026, 7, 11, 9, 30) // Saturday, 09:30

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it skips to Monday 09:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 13, 9, 0) // Monday
    }

    @Test
    fun `batch-at-time checkpoint with weekday filter skips to the next matching weekday`() {
        // Given: a batch-at-time schedule that only fires on Mondays, and now is Saturday
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, weekdays = setOf(DayOfWeek.MONDAY))
        val now = LocalDateTime.of(2026, 7, 11, 10, 0) // Saturday 10:00

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it skips to the next Monday at 09:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 13, 9, 0)
    }

    @Test
    fun `batch-at-time checkpoint with weekday filter rolls to next occurrence once today's time has passed`() {
        // Given: a batch-at-time schedule that only fires on Saturdays, and today's time already passed
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, weekdays = setOf(DayOfWeek.SATURDAY))
        val now = LocalDateTime.of(2026, 7, 11, 10, 0) // Saturday 10:00, after 09:00

        // When: computing the next checkpoint
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, schedule)

        // Then: it rolls over to the following Saturday at 09:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 18, 9, 0)
    }

    private val overnight = SnoozeSchedule(
        startHour = 22,
        startMinute = 0,
        intervalMinutes = 60,
        windowEndHour = 6,
        windowEndMinute = 0,
    )

    @Test
    fun `overnight window evening part snoozes until the next interval`() {
        // Given: window 22:00 -> 06:00 hourly, now 23:30 (Saturday)
        val now = LocalDateTime.of(2026, 7, 11, 23, 30)

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, overnight)

        // Then: next hourly checkpoint is 00:00 the next day, not a pass-through
        checkpoint shouldBe LocalDateTime.of(2026, 7, 12, 0, 0)
    }

    @Test
    fun `overnight window early morning tail belongs to the window that started yesterday`() {
        // Given: window 22:00 -> 06:00 hourly, now 03:10 on the following day
        val now = LocalDateTime.of(2026, 7, 12, 3, 10)

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, overnight)

        // Then
        checkpoint shouldBe LocalDateTime.of(2026, 7, 12, 4, 0)
    }

    @Test
    fun `overnight window last checkpoint landing at window end passes through`() {
        // Given: now 05:30, next checkpoint 06:00 equals the window end
        val now = LocalDateTime.of(2026, 7, 12, 5, 30)

        // When / Then
        SnoozeScheduleCalculator.nextCheckpoint(now, overnight).shouldBeNull()
    }

    @Test
    fun `overnight window daytime gap snoozes until tonight's start`() {
        // Given: now 12:00, outside the 22:00 -> 06:00 window
        val now = LocalDateTime.of(2026, 7, 12, 12, 0)

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, overnight)

        // Then: waits for the window to open at 22:00 today
        checkpoint shouldBe LocalDateTime.of(2026, 7, 12, 22, 0)
    }

    @Test
    fun `overnight window exactly at window end is outside the window`() {
        // Given: now exactly 06:00
        val now = LocalDateTime.of(2026, 7, 12, 6, 0)

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(now, overnight)

        // Then: the old window is closed, next one opens at 22:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 12, 22, 0)
    }

    @Test
    fun `zero interval yields no checkpoint instead of dividing by zero`() {
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 0, windowEndHour = 18, windowEndMinute = 0)

        SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 11, 10, 0), schedule).shouldBeNull()
    }

    @Test
    fun `negative interval yields no checkpoint`() {
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = -5, windowEndHour = 18, windowEndMinute = 0)

        SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 11, 10, 0), schedule).shouldBeNull()
    }

    @Test
    fun `out of range start or window end yields no checkpoint instead of throwing`() {
        val now = LocalDateTime.of(2026, 7, 11, 10, 0)

        SnoozeScheduleCalculator.nextCheckpoint(now, SnoozeSchedule(startHour = 25, startMinute = 0)).shouldBeNull()
        SnoozeScheduleCalculator.nextCheckpoint(now, SnoozeSchedule(startHour = 9, startMinute = 61)).shouldBeNull()
        SnoozeScheduleCalculator.nextCheckpoint(
            now,
            SnoozeSchedule(startHour = 9, startMinute = 0, intervalMinutes = 30, windowEndHour = 24, windowEndMinute = 0),
        ).shouldBeNull()
        SnoozeScheduleCalculator.nextCheckpoint(
            now,
            SnoozeSchedule(startHour = 9, startMinute = 0, times = listOf(8 to 0, 99 to 0)),
        ).shouldBeNull()
    }

    @Test
    fun `batch times with weekday filter past all of today's times roll to the earliest time on the next scheduled day`() {
        // Given: Mon-Fri at 09:00 and 17:00, now Friday 18:00
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            times = listOf(17 to 0, 9 to 0),
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 10, 18, 0), schedule)

        // Then: Monday 09:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 13, 9, 0)
    }

    @Test
    fun `single weekday after today's time rolls to the same weekday next week`() {
        // Given: Wednesdays only at 09:00, now Wednesday 10:00
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, weekdays = setOf(DayOfWeek.WEDNESDAY))

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 15, 10, 0), schedule)

        // Then
        checkpoint shouldBe LocalDateTime.of(2026, 7, 22, 9, 0)
    }

    @Test
    fun `single weekday on another day snoozes until that weekday`() {
        // Given: Wednesdays only, now Thursday
        val schedule = SnoozeSchedule(startHour = 9, startMinute = 0, weekdays = setOf(DayOfWeek.WEDNESDAY))

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 16, 10, 0), schedule)

        // Then
        checkpoint shouldBe LocalDateTime.of(2026, 7, 22, 9, 0)
    }

    @Test
    fun `weekday filter with interval on a scheduled day past the window end passes through`() {
        // Given: Mon-Fri 09:00-18:00 hourly, now Friday 18:30
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            intervalMinutes = 60,
            windowEndHour = 18,
            windowEndMinute = 0,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )

        // When / Then: no snooze (it does not jump to Monday once the window closed)
        SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 10, 18, 30), schedule).shouldBeNull()
    }

    @Test
    fun `weekday filter with interval before start on a scheduled day waits for today's start`() {
        // Given: Friday-only 09:00-18:00 hourly, now Friday 07:00
        val schedule = SnoozeSchedule(
            startHour = 9,
            startMinute = 0,
            intervalMinutes = 60,
            windowEndHour = 18,
            windowEndMinute = 0,
            weekdays = setOf(DayOfWeek.FRIDAY),
        )

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 10, 7, 0), schedule)

        // Then
        checkpoint shouldBe LocalDateTime.of(2026, 7, 10, 9, 0)
    }

    @Test
    fun `overnight window with filter includes the early-morning tail of an allowed start day`() {
        // Given: 22:00 -> 06:00 hourly, Friday only; now Saturday 03:10 (tail of Friday's window)
        val schedule = overnight.copy(weekdays = setOf(DayOfWeek.FRIDAY))

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 11, 3, 10), schedule)

        // Then
        checkpoint shouldBe LocalDateTime.of(2026, 7, 11, 4, 0)
    }

    @Test
    fun `overnight window with filter excludes the tail of a start day that is not allowed`() {
        // Given: 22:00 -> 06:00 hourly, Saturday only; now Saturday 03:10 (tail of Friday's window,
        // and Friday is not in the filter)
        val schedule = overnight.copy(weekdays = setOf(DayOfWeek.SATURDAY))

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 11, 3, 10), schedule)

        // Then: not snoozed into Friday's window; it waits for Saturday 22:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 11, 22, 0)
    }

    @Test
    fun `overnight window with filter on a non-allowed evening skips to the next allowed start day`() {
        // Given: Friday only; now Saturday 23:30 (Saturday's window is not enabled, Friday's already ended)
        val schedule = overnight.copy(weekdays = setOf(DayOfWeek.FRIDAY))

        // When
        val checkpoint = SnoozeScheduleCalculator.nextCheckpoint(LocalDateTime.of(2026, 7, 11, 23, 30), schedule)

        // Then: next Friday 22:00
        checkpoint shouldBe LocalDateTime.of(2026, 7, 17, 22, 0)
    }
}
