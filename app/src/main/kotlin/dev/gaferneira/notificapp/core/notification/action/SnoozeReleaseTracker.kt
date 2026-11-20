package dev.gaferneira.notificapp.core.notification.action

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks notifications expected to reappear from a scheduled-snooze release, so that reappearance
 * isn't immediately re-batched to the next checkpoint by [SnoozeActionExecutor]. Once `snooze()`
 * is called for a key in scheduled mode, the next post event observed for that same key is by
 * construction the release - nothing else should legitimately post under an actively-snoozed key
 * - so a plain presence check is enough; no timestamp/epsilon matching is needed.
 *
 * Each entry expires at `snooze delay + [EXPIRY_MARGIN_MS]`: if the release never arrives (the app
 * cleared the notification, the process died, the user dismissed the snoozed entry), a stale flag
 * must not later swallow a genuinely new match under the same key. Expired entries are dropped on
 * the next [markPending]/[consumeIfPending].
 *
 * Mirrors [dev.gaferneira.notificapp.core.notification.NotificationDeduplicator]'s in-memory,
 * mutex-guarded pattern rather than adding persistence for what is inherently transient state. If
 * the listener service process dies between [markPending] and the repost, that one checkpoint's
 * release is treated as a fresh match and re-batched to the next checkpoint instead of shown -
 * self-correcting on the next cycle, same accepted risk class as the deduplicator's cache.
 */
@Singleton
class SnoozeReleaseTracker @Inject constructor(
    private val timeProvider: CurrentTimeProvider,
) {
    private val pendingUntil = mutableMapOf<String, Long>()
    private val mutex = Mutex()

    /**
     * Mark [sbnKey] as expected to reappear from a scheduled release after [snoozeDelayMs]. Call
     * only after a snooze was actually issued.
     */
    suspend fun markPending(sbnKey: String, snoozeDelayMs: Long) = mutex.withLock {
        val now = timeProvider.nowEpochMillis()
        pendingUntil.values.removeAll { it < now }
        pendingUntil[sbnKey] = now + snoozeDelayMs + EXPIRY_MARGIN_MS
    }

    /** If [sbnKey] was marked pending and has not expired, clear it and return true. Otherwise return false. */
    suspend fun consumeIfPending(sbnKey: String): Boolean = mutex.withLock {
        val deadline = pendingUntil.remove(sbnKey) ?: return@withLock false
        deadline >= timeProvider.nowEpochMillis()
    }

    companion object {
        /**
         * Slack on top of the snooze delay: the OS may release a snoozed notification late (Doze,
         * alarm batching) and the repost goes through the listener asynchronously. 5 minutes keeps
         * a late release recognised while bounding how long a stale flag can mis-handle a new match.
         */
        const val EXPIRY_MARGIN_MS = 5 * 60_000L
    }
}
