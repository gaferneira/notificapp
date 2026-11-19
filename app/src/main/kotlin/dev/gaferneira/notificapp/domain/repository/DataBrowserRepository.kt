package dev.gaferneira.notificapp.domain.repository

import androidx.paging.PagingData
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataStatistics
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import kotlinx.coroutines.flow.Flow
import java.io.OutputStream

/**
 * Repository for browsing, searching, aggregating, exporting, and deleting extracted rule data
 * (the "Data Browser" surface). Separate from [RuleExecutionRepository], which stays scoped to
 * audit/throttle concerns.
 *
 * Every query excludes extractions whose source `RuleExecution.wasDryRun` is true by default.
 */
interface DataBrowserRepository {

    /**
     * Paginated, filtered, sorted browse of extracted data as one [DataRecord] per rule execution
     * (all of its values). Field-type filters match a record when any of its values matches. No
     * free-text search.
     */
    fun browsePaged(filter: DataBrowserFilter): Flow<PagingData<DataRecord>>

    /**
     * Like [browsePaged], additionally narrowed by [DataBrowserFilter.searchQuery] via full-text
     * search over `value_text`: a record matches when any of its values matches.
     */
    fun searchPaged(filter: DataBrowserFilter): Flow<PagingData<DataRecord>>

    /** Number of records [browsePaged]/[searchPaged] would list for [filter] (search included). */
    suspend fun countRecords(filter: DataBrowserFilter): Result<Int>

    /**
     * Aggregate statistics (total, this-week, most-active rule, per-rule/per-app counts, trend
     * series) over the data matching [filter]'s rule/app/field-type/date constraints.
     */
    suspend fun statistics(filter: DataBrowserFilter): Result<DataStatistics>

    /**
     * Live sum/count/average/min/max/latest of the NUMBER and CURRENCY values of the records matching
     * [filter] (search included), one [DataTotal] per (field name, type, unit). Re-emits when the underlying
     * data changes; emits an empty list when nothing numeric matches or the query fails.
     */
    fun observeTotals(filter: DataBrowserFilter): Flow<List<DataTotal>>

    /**
     * Live most frequent values of every STRING field of the records matching [filter] (search
     * included): at most 3 [DataTopValue]s per field name, most frequent first (ties by value),
     * grouped by field name. Re-emits when the data changes; emits an empty list when nothing
     * matches or the query fails.
     */
    fun observeTopValues(filter: DataBrowserFilter): Flow<List<DataTopValue>>

    /**
     * Stream the records matching [filter] (whole rule executions, same matching and sort as the
     * list) to [sink] as [format], one bounded batch at a time so the full result set is never
     * materialized in memory. Snapshots the matching execution-ID set once up front, so the export
     * is immune to concurrent inserts/deletes.
     *
     * With exactly one rule in [DataBrowserFilter.ruleIds] the output is pivoted (one row/object per
     * capture, one column per field); otherwise it is long (one line/object per extracted value).
     */
    suspend fun exportRows(filter: DataBrowserFilter, sink: OutputStream, format: ExportFormat): Result<Unit>

    /**
     * Resolve and return the execution IDs of the records matching [filter], for bulk-delete
     * preview. The returned list is what a subsequent [deleteRecords] call MUST use - callers must
     * not re-resolve the filter at confirm time.
     */
    suspend fun previewDelete(filter: DataBrowserFilter): Result<List<String>>

    /**
     * Delete every extracted value of the record for [executionId]. A no-op (not a failure) if the
     * record no longer exists. The rule execution itself is kept.
     */
    suspend fun deleteRecord(executionId: String): Result<Unit>

    /**
     * Delete all values of exactly the given [executionIds] (the previously previewed set) inside
     * one transaction. Never re-resolves a filter. Returns the number of records removed.
     */
    suspend fun deleteRecords(executionIds: List<String>): Result<Int>
}
