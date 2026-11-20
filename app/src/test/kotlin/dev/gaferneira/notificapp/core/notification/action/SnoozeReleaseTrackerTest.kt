package dev.gaferneira.notificapp.core.notification.action

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SnoozeReleaseTrackerTest {

    private class MutableTimeProvider(var nowMs: Long = 0L) : CurrentTimeProvider {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 7, 11, 9, 0)

        override fun nowEpochMillis(): Long = nowMs

        override fun zone(): ZoneId = ZoneId.of("UTC")
    }

    private val delayMs = 60 * 60_000L

    @Test
    fun `consuming a pending key returns true and clears it`() = runTest {
        // Given: a key marked pending
        val tracker = SnoozeReleaseTracker(MutableTimeProvider())
        tracker.markPending("sbn-key", delayMs)

        // When: consuming it twice
        val first = tracker.consumeIfPending("sbn-key")
        val second = tracker.consumeIfPending("sbn-key")

        // Then: only the first consumption succeeds (consumed once)
        first shouldBe true
        second shouldBe false
    }

    @Test
    fun `consuming a key that was never marked returns false`() = runTest {
        // Given: a tracker with nothing marked
        val tracker = SnoozeReleaseTracker(MutableTimeProvider())

        // When / Then
        tracker.consumeIfPending("unknown-key") shouldBe false
    }

    @Test
    fun `independent keys do not interfere with each other`() = runTest {
        // Given: two keys, only one marked pending
        val tracker = SnoozeReleaseTracker(MutableTimeProvider())
        tracker.markPending("key-a", delayMs)

        // When / Then
        tracker.consumeIfPending("key-a") shouldBe true
        tracker.consumeIfPending("key-b") shouldBe false
    }

    @Test
    fun `a pending key is still consumable just before the delay plus margin elapses`() = runTest {
        // Given
        val time = MutableTimeProvider()
        val tracker = SnoozeReleaseTracker(time)
        tracker.markPending("k", delayMs)

        // When: the clock is one millisecond before expiry
        time.nowMs = delayMs + SnoozeReleaseTracker.EXPIRY_MARGIN_MS - 1

        // Then
        tracker.consumeIfPending("k") shouldBe true
    }

    @Test
    fun `a pending key expires after the delay plus margin and is not consumed`() = runTest {
        // Given
        val time = MutableTimeProvider()
        val tracker = SnoozeReleaseTracker(time)
        tracker.markPending("k", delayMs)

        // When: the clock passes delay + margin
        time.nowMs = delayMs + SnoozeReleaseTracker.EXPIRY_MARGIN_MS + 1

        // Then: it is treated as a fresh match, and the stale entry is gone
        tracker.consumeIfPending("k") shouldBe false
        time.nowMs = 0L
        tracker.consumeIfPending("k") shouldBe false
    }

    @Test
    fun `marking prunes entries that already expired`() = runTest {
        // Given: an old pending key that expired
        val time = MutableTimeProvider()
        val tracker = SnoozeReleaseTracker(time)
        tracker.markPending("old", delayMs)
        time.nowMs = delayMs + SnoozeReleaseTracker.EXPIRY_MARGIN_MS + 1

        // When: another key is marked, then the clock goes back (only to prove the old entry is gone)
        tracker.markPending("new", delayMs)
        time.nowMs = 0L

        // Then
        tracker.consumeIfPending("old") shouldBe false
        tracker.consumeIfPending("new") shouldBe true
    }
}
