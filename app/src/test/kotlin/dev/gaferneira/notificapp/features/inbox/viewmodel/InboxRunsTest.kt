package dev.gaferneira.notificapp.features.inbox.viewmodel

import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.testutil.createTestNotification
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class InboxRunsTest {

    private fun row(pkg: String, id: String) = InboxListItem.NotificationRow(
        createTestNotification(id = id, packageName = pkg, appName = pkg.uppercase()).toNotificationItem(),
    )

    private fun present(items: List<InboxListItem>, expanded: Set<String> = emptySet()) = items.indices.map { presentRow(it, items.size, { i -> items.getOrNull(i) }, expanded) }

    private val aabA = listOf(row("a", "1"), row("a", "2"), row("b", "3"), row("a", "4"))

    @Test
    fun `given A A B A collapsed, then run of A, B and A render as summary, hidden, plain, plain`() {
        val kinds = present(aabA).map { it.kind }

        kinds shouldBe listOf(RowKind.SUMMARY, RowKind.HIDDEN, RowKind.PLAIN, RowKind.PLAIN)
    }

    @Test
    fun `the summary describes the run from its latest to its earliest notification`() {
        val summary = present(aabA)[0]

        summary.runCount shouldBe 2
        summary.anchorId shouldBe "1"
        summary.earliest?.id shouldBe "2"
    }

    @Test
    fun `given a single notification, then it is a plain row with no neighbours`() {
        val result = present(listOf(row("a", "1")))[0]

        result.kind shouldBe RowKind.PLAIN
        result.hasRowAbove shouldBe false
        result.hasRowBelow shouldBe false
    }

    @Test
    fun `given A A A, then it is one run of three`() {
        present(listOf(row("a", "1"), row("a", "2"), row("a", "3")))[0].runCount shouldBe 3
    }

    @Test
    fun `given an expanded run, then every row shows and card positions chain from the summary`() {
        val result = present(aabA, expanded = setOf("1"))

        result.map { it.kind } shouldBe listOf(RowKind.EXPANDED_FIRST, RowKind.MEMBER, RowKind.PLAIN, RowKind.PLAIN)
        result[0].hasRowAbove shouldBe true
        result[0].hasRowBelow shouldBe true
        result[1].hasRowAbove shouldBe true
        result[1].hasRowBelow shouldBe false
    }

    @Test
    fun `given a day header splits two rows of one app, then they are separate runs`() {
        val items = listOf(row("a", "1"), InboxListItem.DayHeader(1L), row("a", "2"))

        present(items).map { it.kind } shouldBe listOf(RowKind.PLAIN, RowKind.NONE, RowKind.PLAIN)
    }

    @Test
    fun `a run that follows another app's row asks for a gap above, the first of a day does not`() {
        val result = present(aabA)

        result[0].gapAbove shouldBe false
        result[2].gapAbove shouldBe true
        result[3].gapAbove shouldBe true
    }

    @Test
    fun `given a day header item, then it has no presentation`() {
        presentRow(0, 1, { InboxListItem.DayHeader(1L) }, emptySet()).kind shouldBe RowKind.NONE
    }

    @Test
    fun `runNotifications lists every row of the run a presentation belongs to`() {
        val items = listOf(row("a", "1"), row("a", "2"), row("b", "3"), row("a", "4"))
        val peek = { i: Int -> items.getOrNull(i) }

        val summary = presentRow(0, items.size, peek, emptySet())
        val hidden = presentRow(1, items.size, peek, emptySet())
        val plain = presentRow(2, items.size, peek, emptySet())

        runNotifications(summary, peek).map { it.id } shouldBe listOf("1", "2")
        runNotifications(hidden, peek).map { it.id } shouldBe listOf("1", "2")
        runNotifications(plain, peek).map { it.id } shouldBe listOf("3")
    }
}
