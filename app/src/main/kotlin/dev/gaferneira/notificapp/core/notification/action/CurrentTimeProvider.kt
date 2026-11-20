package dev.gaferneira.notificapp.core.notification.action

import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Seam for reading the current wall-clock time, so scheduling logic that depends on "now" (e.g.
 * [SnoozeScheduleCalculator]) can be exercised with a fixed instant in tests instead of the real
 * clock.
 */
interface CurrentTimeProvider {
    fun now(): LocalDateTime

    /**
     * Current wall-clock time as epoch millis, for logic that needs precise duration math (e.g.
     * [NotificationThrottleTracker]) rather than a calendar-aware [LocalDateTime].
     */
    fun nowEpochMillis(): Long

    /** The device time zone, for converting epoch millis (e.g. a notification's arrival time) to local time. */
    fun zone(): ZoneId
}

/**
 * Real, system-clock-backed [CurrentTimeProvider], using the device's default time zone - wall
 * clock local time is what a user means by "9am".
 */
class SystemCurrentTimeProvider @Inject constructor() : CurrentTimeProvider {
    override fun now(): LocalDateTime = LocalDateTime.now()

    override fun nowEpochMillis(): Long = System.currentTimeMillis()

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
