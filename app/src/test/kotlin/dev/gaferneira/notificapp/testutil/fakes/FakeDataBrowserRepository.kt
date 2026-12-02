package dev.gaferneira.notificapp.testutil.fakes

import androidx.paging.PagingData
import dev.gaferneira.notificapp.domain.model.CountBucket
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataStatistics
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.repository.DataBrowserRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import java.io.OutputStream

/**
 * Deterministic in-memory [DataBrowserRepository] fake for VM tests. The paginated methods return
 * [pagedRows] (an empty [PagingData] by default) while tracking every call's filter (faking Paging3's
 * real pipeline isn't worth the complexity for VM-level tests, mirroring `FakeNotificationRepository`).
 */
class FakeDataBrowserRepository : DataBrowserRepository {

    val browseCalls = mutableListOf<DataBrowserFilter>()
    val searchCalls = mutableListOf<DataBrowserFilter>()
    val countCalls = mutableListOf<DataBrowserFilter>()
    val deleteRecordCalls = mutableListOf<String>()
    val deleteRecordsCalls = mutableListOf<List<String>>()
    val exportCalls = mutableListOf<Pair<DataBrowserFilter, ExportFormat>>()

    var pagedRows: PagingData<DataRecord> = PagingData.empty()
    var previewDeleteResult: Result<List<String>> = Result.success(emptyList())
    var deleteRecordResult: Result<Unit> = Result.success(Unit)
    var deleteRecordsResult: Result<Int> = Result.success(0)

    /** Maps a filter to its record count; defaults to [defaultCount] for every filter. */
    var countFor: (DataBrowserFilter) -> Result<Int> = { Result.success(defaultCount) }
    var defaultCount: Int = 0
    var exportResult: Result<Unit> = Result.success(Unit)

    /** Every filter [observeTotals] was called with, and the totals it currently emits (set to push an update). */
    val totalsCalls = mutableListOf<DataBrowserFilter>()
    val totals = MutableStateFlow<List<DataTotal>>(emptyList())

    /** Every filter [observeTopValues] was called with, and the top values it currently emits. */
    val topValuesCalls = mutableListOf<DataBrowserFilter>()
    val topValues = MutableStateFlow<List<DataTopValue>>(emptyList())

    /** When set, [exportRows] suspends until it completes (lets a test cancel an in-flight export). */
    var exportGate: CompletableDeferred<Unit>? = null

    override fun browsePaged(filter: DataBrowserFilter): Flow<PagingData<DataRecord>> {
        browseCalls += filter
        return flowOf(pagedRows)
    }

    override fun searchPaged(filter: DataBrowserFilter): Flow<PagingData<DataRecord>> {
        searchCalls += filter
        return flowOf(pagedRows)
    }

    override suspend fun countRecords(filter: DataBrowserFilter): Result<Int> {
        countCalls += filter
        return countFor(filter)
    }

    /** Per-rule counts the statistics report (keyed by rule name). */
    var perRuleCounts: List<CountBucket> = emptyList()

    override suspend fun statistics(filter: DataBrowserFilter): Result<DataStatistics> = Result.success(
        DataStatistics(total = 0, thisWeek = 0, mostActiveRuleName = null, perRule = perRuleCounts, perApp = emptyList(), trend = emptyList()),
    )

    override fun observeTotals(filter: DataBrowserFilter): Flow<List<DataTotal>> {
        totalsCalls += filter
        return totals
    }

    override fun observeTopValues(filter: DataBrowserFilter): Flow<List<DataTopValue>> {
        topValuesCalls += filter
        return topValues
    }

    override suspend fun exportRows(filter: DataBrowserFilter, sink: OutputStream, format: ExportFormat): Result<Unit> {
        exportCalls += filter to format
        exportGate?.await()
        return exportResult
    }

    override suspend fun previewDelete(filter: DataBrowserFilter): Result<List<String>> = previewDeleteResult

    override suspend fun deleteRecord(executionId: String): Result<Unit> {
        deleteRecordCalls += executionId
        return deleteRecordResult
    }

    override suspend fun deleteRecords(executionIds: List<String>): Result<Int> {
        deleteRecordsCalls += executionIds
        return deleteRecordsResult
    }
}
