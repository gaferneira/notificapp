package dev.gaferneira.notificapp.core.notification.action

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class NetworkRetryDebouncerTest {

    private val trigger: WebhookRetryTrigger = mockk(relaxed = true)
    private val timeProvider: CurrentTimeProvider = mockk()
    private val debouncer = NetworkRetryDebouncer(trigger, timeProvider)

    private fun at(millis: Long) {
        every { timeProvider.nowEpochMillis() } returns millis
    }

    @Test
    fun `first request triggers an automatic retry`() {
        at(1_000L)

        debouncer.requestAutomaticRetry()

        verify(exactly = 1) { trigger.retryAutomatically() }
    }

    @Test
    fun `second request within 30 seconds is skipped`() {
        at(1_000L)
        debouncer.requestAutomaticRetry()
        at(1_000L + 29_999L)

        debouncer.requestAutomaticRetry()

        verify(exactly = 1) { trigger.retryAutomatically() }
    }

    @Test
    fun `request after 30 seconds triggers again`() {
        at(1_000L)
        debouncer.requestAutomaticRetry()
        at(1_000L + 30_000L)

        debouncer.requestAutomaticRetry()

        verify(exactly = 2) { trigger.retryAutomatically() }
    }
}
