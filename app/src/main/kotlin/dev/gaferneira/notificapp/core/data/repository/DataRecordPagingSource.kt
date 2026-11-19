package dev.gaferneira.notificapp.core.data.repository

import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.gaferneira.notificapp.core.data.local.dao.DataRecordHead
import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import kotlinx.coroutines.CancellationException

/**
 * Pages [DataRecord]s by wrapping the DAO's execution-head [delegate] (one row per record, so a page
 * never splits a record) and loading the values of each loaded page with a single batched
 * [loadValues] call (no N+1). Invalidation is forwarded both ways so Room's table observer on the
 * delegate keeps refreshing the list when values are deleted or inserted.
 *
 * A head whose values vanished between the two queries is dropped; the delegate's pending
 * invalidation reloads the list right after.
 */
internal class DataRecordPagingSource(
    private val delegate: PagingSource<Int, DataRecordHead>,
    private val loadValues: suspend (executionIds: List<String>) -> List<DataBrowserRow>,
) : PagingSource<Int, DataRecord>() {

    init {
        delegate.registerInvalidatedCallback { invalidate() }
        registerInvalidatedCallback { delegate.invalidate() }
    }

    override val jumpingSupported: Boolean get() = delegate.jumpingSupported

    override fun getRefreshKey(state: PagingState<Int, DataRecord>): Int? = state.anchorPosition?.let { anchor -> maxOf(0, anchor - state.config.initialLoadSize / 2) }

    // Mirrors Room's own paging source: any load failure becomes a LoadResult.Error, not a crash.
    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, DataRecord> = try {
        when (val result = delegate.load(params)) {
            is LoadResult.Page -> LoadResult.Page(
                data = assemble(result.data),
                prevKey = result.prevKey,
                nextKey = result.nextKey,
                itemsBefore = result.itemsBefore,
                itemsAfter = result.itemsAfter,
            )
            is LoadResult.Error -> LoadResult.Error(result.throwable)
            is LoadResult.Invalid -> LoadResult.Invalid()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LoadResult.Error(e)
    }

    private suspend fun assemble(heads: List<DataRecordHead>): List<DataRecord> {
        if (heads.isEmpty()) return emptyList()
        val valuesByExecution = loadValues(heads.map { it.executionId }).groupBy { it.executionId }
        return heads.mapNotNull { head ->
            val fields = valuesByExecution[head.executionId].orEmpty().map { it.toField() }
            if (fields.isEmpty()) {
                null
            } else {
                DataRecord(
                    executionId = head.executionId,
                    notificationId = head.notificationId,
                    ruleName = head.ruleName,
                    packageName = head.packageName,
                    appName = head.appName,
                    createdAt = head.createdAt,
                    fields = fields,
                )
            }
        }
    }
}

internal fun DataBrowserRow.toField() = DataRecordField(
    valueId = valueId,
    name = fieldName,
    type = fieldType,
    valueText = valueText,
    valueNumber = valueNumber,
    valueDate = valueDate,
    unit = unit,
)

/**
 * Groups value rows into records, in the order each execution first appears (rows of one execution
 * need not be adjacent, but their relative order is the extraction order).
 */
internal fun List<DataBrowserRow>.toRecords(): List<DataRecord> = groupBy { it.executionId }.values.map { rows ->
    val first = rows.first()
    DataRecord(
        executionId = first.executionId,
        notificationId = first.notificationId,
        ruleName = first.ruleName,
        packageName = first.packageName,
        appName = first.appName,
        createdAt = first.createdAt,
        fields = rows.map { it.toField() },
    )
}
