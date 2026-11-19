package dev.gaferneira.notificapp.core.data.repository

import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.gaferneira.notificapp.core.data.local.dao.DataRecordHead
import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.RuleField
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class DataRecordPagingSourceTest {

    private class FakeHeadSource(
        private val heads: List<DataRecordHead>,
        private val failWith: Throwable? = null,
    ) : PagingSource<Int, DataRecordHead>() {
        override fun getRefreshKey(state: PagingState<Int, DataRecordHead>): Int? = null

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, DataRecordHead> = failWith?.let { LoadResult.Error(it) }
            ?: LoadResult.Page(data = heads, prevKey = null, nextKey = 20, itemsBefore = 0, itemsAfter = 5)
    }

    private fun head(id: String) = DataRecordHead(
        executionId = id,
        notificationId = "n-$id",
        ruleName = "Rule $id",
        packageName = "com.a",
        appName = "A",
        createdAt = 1_000L,
    )

    private fun value(id: String, executionId: String, name: String) = DataBrowserRow(
        valueId = id,
        executionId = executionId,
        notificationId = "n-$executionId",
        ruleName = "Rule $executionId",
        packageName = "com.a",
        appName = "A",
        fieldName = name,
        fieldType = RuleField.FieldType.STRING,
        valueText = "text-$id",
        valueNumber = null,
        valueDate = null,
        notificationTitle = null,
        notificationContent = null,
        createdAt = 1_000L,
    )

    private fun refresh() = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 20, placeholdersEnabled = false)

    private suspend fun DataRecordPagingSource.loadPage(): PagingSource.LoadResult.Page<Int, DataRecord> {
        val result = load(refresh())
        result.shouldBeInstanceOf<PagingSource.LoadResult.Page<Int, DataRecord>>()
        return result
    }

    @Test
    fun `values of one execution are grouped into one record in extraction order`() = runTest {
        val source = DataRecordPagingSource(
            delegate = FakeHeadSource(listOf(head("e1"), head("e2"))),
            loadValues = {
                listOf(value("v1", "e1", "Merchant"), value("v3", "e2", "Merchant"), value("v2", "e1", "Amount"))
            },
        )

        val page = source.loadPage()

        page.data.map { it.executionId } shouldBe listOf("e1", "e2")
        page.data[0].fields.map { it.name } shouldBe listOf("Merchant", "Amount")
        page.data[1].fields.map { it.valueId } shouldBe listOf("v3")
    }

    @Test
    fun `the record carries the head's rule, app, notification and time`() = runTest {
        val source = DataRecordPagingSource(FakeHeadSource(listOf(head("e1")))) { listOf(value("v1", "e1", "Merchant")) }

        val record = source.loadPage().data.single()

        record.ruleName shouldBe "Rule e1"
        record.notificationId shouldBe "n-e1"
        record.appName shouldBe "A"
        record.createdAt shouldBe 1_000L
    }

    @Test
    fun `values for a whole page are loaded with a single batched call`() = runTest {
        val batches = mutableListOf<List<String>>()
        val source = DataRecordPagingSource(FakeHeadSource(listOf(head("e1"), head("e2"), head("e3")))) { ids ->
            batches += ids
            emptyList()
        }

        source.loadPage()

        batches shouldBe listOf(listOf("e1", "e2", "e3"))
    }

    @Test
    fun `an empty page does not query values`() = runTest {
        var calls = 0
        val source = DataRecordPagingSource(FakeHeadSource(emptyList())) {
            calls++
            emptyList()
        }

        source.loadPage().data shouldBe emptyList()
        calls shouldBe 0
    }

    @Test
    fun `a head whose values vanished is dropped`() = runTest {
        val source = DataRecordPagingSource(FakeHeadSource(listOf(head("e1"), head("e2")))) { listOf(value("v2", "e2", "Merchant")) }

        source.loadPage().data.map { it.executionId } shouldBe listOf("e2")
    }

    @Test
    fun `paging keys and placeholders are taken from the delegate`() = runTest {
        val source = DataRecordPagingSource(FakeHeadSource(listOf(head("e1")))) { listOf(value("v1", "e1", "Merchant")) }

        val page = source.loadPage()

        page.nextKey shouldBe 20
        page.prevKey shouldBe null
        page.itemsAfter shouldBe 5
    }

    @Test
    fun `a delegate error becomes a load error`() = runTest {
        val failure = IllegalStateException("db")
        val source = DataRecordPagingSource(FakeHeadSource(emptyList(), failWith = failure)) { emptyList() }

        val result = source.load(refresh())

        result.shouldBeInstanceOf<PagingSource.LoadResult.Error<Int, *>>().throwable shouldBe failure
    }

    @Test
    fun `a failing value query becomes a load error`() = runTest {
        val source = DataRecordPagingSource(FakeHeadSource(listOf(head("e1")))) { error("values failed") }

        source.load(refresh()).shouldBeInstanceOf<PagingSource.LoadResult.Error<Int, *>>()
    }

    @Test
    fun `invalidating the delegate invalidates the wrapper and vice versa`() {
        val delegate = FakeHeadSource(emptyList())
        val wrapper = DataRecordPagingSource(delegate) { emptyList() }

        delegate.invalidate()
        wrapper.invalid shouldBe true

        val delegate2 = FakeHeadSource(emptyList())
        val wrapper2 = DataRecordPagingSource(delegate2) { emptyList() }
        wrapper2.invalidate()
        delegate2.invalid shouldBe true
    }
}
