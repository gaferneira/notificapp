package dev.gaferneira.notificapp.features.inbox.viewmodel

import dev.gaferneira.notificapp.domain.model.NotificationOutcome
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.features.inbox.contract.InboxOutcome
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class InboxListMappingTest {

    @Nested
    inner class OutcomeTests {

        @Test
        fun `given no rule ran, then the notification is not handled`() {
            createTestNotification().toInboxOutcome() shouldBe InboxOutcome.NotHandled
        }

        @Test
        fun `given rules were applied, then it is handled with their count`() {
            val notification = createTestNotification(isProcessed = true, appliedRulesCount = 2)

            notification.toInboxOutcome() shouldBe InboxOutcome.Handled(2)
        }

        @Test
        fun `given only dry run executions, then it is dry run only`() {
            val notification = createTestNotification().copy(
                outcome = NotificationOutcome(executionCount = 1, liveExecutionCount = 0),
            )

            notification.toInboxOutcome() shouldBe InboxOutcome.DryRunOnly
        }

        @Test
        fun `given a failed action, then failed wins over handled`() {
            val notification = createTestNotification(isProcessed = true, appliedRulesCount = 1).copy(
                outcome = NotificationOutcome(executionCount = 1, liveExecutionCount = 1, hasFailedAction = true),
            )

            notification.toInboxOutcome() shouldBe InboxOutcome.Failed
        }

        @Test
        fun `given a dry run next to a live run, then it is handled, not dry run only`() {
            val notification = createTestNotification(isProcessed = true, appliedRulesCount = 1).copy(
                outcome = NotificationOutcome(executionCount = 2, liveExecutionCount = 1),
            )

            notification.toInboxOutcome() shouldBe InboxOutcome.Handled(1)
        }

        @Test
        fun `the row model carries the notification fields and its outcome`() {
            val item = createTestNotification(id = "n1", packageName = "com.a", appName = "A", title = "T", content = "C", timestamp = 5L)
                .toNotificationItem()

            item.id shouldBe "n1"
            item.appPackageName shouldBe "com.a"
            item.appName shouldBe "A"
            item.title shouldBe "T"
            item.content shouldBe "C"
            item.timestamp shouldBe 5L
            item.outcome shouldBe InboxOutcome.NotHandled
        }
    }

    @Nested
    inner class DaySeparatorTests {
        private val zone: ZoneId = ZoneOffset.UTC

        private fun row(isoDate: String, time: String = "12:00:00") = InboxListItem.NotificationRow(
            createTestNotification(timestamp = java.time.Instant.parse("${isoDate}T${time}Z").toEpochMilli()).toNotificationItem(),
        )

        private fun epochDay(isoDate: String) = LocalDate.parse(isoDate).toEpochDay()

        @Test
        fun `the first row gets a header for its day`() {
            dayHeaderBetween(null, row("2026-12-02"), zone) shouldBe InboxListItem.DayHeader(epochDay("2026-12-02"))
        }

        @Test
        fun `two rows on the same day get no header between them`() {
            dayHeaderBetween(row("2026-12-02", "18:00:00"), row("2026-12-02", "08:00:00"), zone) shouldBe null
        }

        @Test
        fun `a day change gets a header for the later row's day`() {
            dayHeaderBetween(row("2026-12-02"), row("2026-12-01", "23:59:00"), zone) shouldBe InboxListItem.DayHeader(epochDay("2026-12-01"))
        }

        @Test
        fun `nothing is added after the last row`() {
            dayHeaderBetween(row("2026-12-02"), null, zone) shouldBe null
        }

        @Test
        fun `an empty list gets no header`() {
            dayHeaderBetween(null, null, zone) shouldBe null
        }
    }

    @Nested
    inner class AppRunSeparatorTests {

        private fun row(pkg: String, id: String) = InboxListItem.NotificationRow(
            createTestNotification(id = id, packageName = pkg, appName = pkg.uppercase()).toNotificationItem(),
        )

        /** Mimics `insertSeparators` over an ordered list, optionally with day headers already in place. */
        private fun withHeaders(items: List<InboxListItem>): List<InboxListItem> = buildList {
            (listOf<InboxListItem?>(null) + items).zipWithNext().forEach { (before, after) ->
                after ?: return@forEach
                appRunHeaderBetween(before, after)?.let(::add)
                add(after)
            }
        }

        private fun headerPackages(items: List<InboxListItem>) = items.filterIsInstance<InboxListItem.AppRunHeader>().map { it.packageName }

        @Test
        fun `given A A B A, then three runs open`() {
            val result = withHeaders(listOf(row("a", "1"), row("a", "2"), row("b", "3"), row("a", "4")))

            headerPackages(result) shouldBe listOf("a", "b", "a")
        }

        @Test
        fun `given A A A, then a single run opens`() {
            val result = withHeaders(listOf(row("a", "1"), row("a", "2"), row("a", "3")))

            headerPackages(result) shouldBe listOf("a")
            result.size shouldBe 4
        }

        @Test
        fun `given a day header between two rows of the same app, then the second run opens again`() {
            val result = withHeaders(listOf(row("a", "1"), InboxListItem.DayHeader(1L), row("a", "2")))

            headerPackages(result) shouldBe listOf("a", "a")
        }

        @Test
        fun `the header carries the app name and is anchored to its first row`() {
            appRunHeaderBetween(null, row("a", "1")) shouldBe InboxListItem.AppRunHeader("a", "A", anchorId = "1")
        }

        @Test
        fun `nothing is added before a day header or after the last row`() {
            appRunHeaderBetween(null, InboxListItem.DayHeader(1L)) shouldBe null
            appRunHeaderBetween(row("a", "1"), null) shouldBe null
        }
    }
}
