package dev.gaferneira.notificapp.testutil

import dev.gaferneira.notificapp.core.notification.action.CurrentTimeProvider
import dev.gaferneira.notificapp.core.notification.action.SnoozeReleaseTracker
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** A [SnoozeReleaseTracker] on a fixed clock, for tests that only need the dependency satisfied. */
fun createTestReleaseTracker(epochMillis: Long = 0L): SnoozeReleaseTracker = SnoozeReleaseTracker(
    object : CurrentTimeProvider {
        override fun now(): LocalDateTime = LocalDateTime.ofEpochSecond(epochMillis / 1000, 0, ZoneOffset.UTC)

        override fun nowEpochMillis(): Long = epochMillis

        override fun zone(): ZoneId = ZoneId.of("UTC")
    },
)
