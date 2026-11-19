package dev.gaferneira.notificapp.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import dev.gaferneira.notificapp.core.data.export.DataCsvSerializer
import dev.gaferneira.notificapp.core.data.export.DataJsonSerializer
import dev.gaferneira.notificapp.core.data.export.DataPivotCsvSerializer
import dev.gaferneira.notificapp.core.data.export.DataPivotJsonSerializer
import dev.gaferneira.notificapp.core.data.export.PivotColumns
import dev.gaferneira.notificapp.core.data.export.PivotFieldProfile
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.dao.DataBrowserDao
import dev.gaferneira.notificapp.core.data.local.dao.DataTopValueRow
import dev.gaferneira.notificapp.core.data.local.dao.DataTotalRow
import dev.gaferneira.notificapp.core.data.local.dao.ExtractedFieldValueDao
import dev.gaferneira.notificapp.core.data.local.dao.FieldProfileRow
import dev.gaferneira.notificapp.core.data.local.dao.FtsQuerySanitizer
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.core.notification.action.CurrentTimeProvider
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataStatistics
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.TrendPoint
import dev.gaferneira.notificapp.domain.repository.DataBrowserRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.OutputStream
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/**
 * Implementation of [DataBrowserRepository].
 *
 * Follows Repository Pattern (ADR 005) with `Result<T>` for explicit error handling (ADR 006) and
 * injected coroutine dispatchers for testability (ADR 008). The join/filter/sort/aggregation logic
 * itself lives entirely in [DataBrowserDao]'s raw `@Query`s; this repository composes those calls,
 * shapes the `DataBrowserFilter` into DAO parameter tuples, fills zero-count trend days, and wraps
 * the batched export/bulk-delete flows.
 *
 * `exportRows` receives an already-open [OutputStream] `sink` rather than a file path, so
 * temp-file-then-rename atomicity at the final share-sheet destination is the caller's
 * responsibility (see `design.md`): this method's contract is to snapshot the matching ID set once,
 * stream fixed-size batches without ever materializing the full result set, and surface any
 * failure as [Result.failure] so the caller knows not to rename a partial temp file into place.
 */
internal class DataBrowserRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val dataBrowserDao: DataBrowserDao,
    private val extractedFieldValueDao: ExtractedFieldValueDao,
    private val currentTimeProvider: CurrentTimeProvider,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : DataBrowserRepository {

    override fun browsePaged(filter: DataBrowserFilter): Flow<PagingData<DataRecord>> = recordPager(filter, includeSearch = false)

    override fun searchPaged(filter: DataBrowserFilter): Flow<PagingData<DataRecord>> = recordPager(filter, includeSearch = true)

    override suspend fun countRecords(filter: DataBrowserFilter): Result<Int> = withContext(ioDispatcher) {
        dbCatching("Failed to count data browser records") {
            val params = filter.toQueryParams()
            dataBrowserDao.getRecordCount(
                ruleIds = params.ruleIds,
                hasRuleFilter = params.hasRuleFilter,
                packageNames = params.packageNames,
                hasPackageFilter = params.hasPackageFilter,
                fieldTypes = params.fieldTypeNames,
                hasFieldTypeFilter = params.hasFieldTypeFilter,
                dateFrom = params.dateFrom,
                hasDateFromFilter = params.hasDateFromFilter,
                dateTo = params.dateTo,
                hasDateToFilter = params.hasDateToFilter,
                valueMin = params.valueMin,
                hasValueMinFilter = params.hasValueMinFilter,
                valueMax = params.valueMax,
                hasValueMaxFilter = params.hasValueMaxFilter,
                ftsQuery = params.ftsQuery,
                hasSearchFilter = params.hasSearchFilter,
            )
        }
    }

    override suspend fun statistics(filter: DataBrowserFilter): Result<DataStatistics> = withContext(ioDispatcher) {
        dbCatching("Failed to compute data browser statistics") {
            val params = filter.toQueryParams()
            val total = dataBrowserDao.getCount(
                ruleIds = params.ruleIds, hasRuleFilter = params.hasRuleFilter,
                packageNames = params.packageNames, hasPackageFilter = params.hasPackageFilter,
                fieldTypes = params.fieldTypeNames, hasFieldTypeFilter = params.hasFieldTypeFilter,
                dateFrom = params.dateFrom, hasDateFromFilter = params.hasDateFromFilter,
                dateTo = params.dateTo, hasDateToFilter = params.hasDateToFilter,
            )
            val weekStartMillis = startOfCurrentLocalWeekMillis()
            val existingFrom = params.dateFrom.takeIf { params.hasDateFromFilter } ?: Long.MIN_VALUE
            // Intersect with an already-narrower user date filter, so "this week" never returns
            // data outside the base filter the caller requested (e.g. a dateFrom in the future
            // relative to the week start still wins).
            val thisWeek = dataBrowserDao.getCount(
                ruleIds = params.ruleIds, hasRuleFilter = params.hasRuleFilter,
                packageNames = params.packageNames, hasPackageFilter = params.hasPackageFilter,
                fieldTypes = params.fieldTypeNames, hasFieldTypeFilter = params.hasFieldTypeFilter,
                dateFrom = maxOf(existingFrom, weekStartMillis), hasDateFromFilter = true,
                dateTo = params.dateTo, hasDateToFilter = params.hasDateToFilter,
            )
            val mostActiveRuleName = dataBrowserDao.getMostActiveRule(
                ruleIds = params.ruleIds, hasRuleFilter = params.hasRuleFilter,
                packageNames = params.packageNames, hasPackageFilter = params.hasPackageFilter,
                fieldTypes = params.fieldTypeNames, hasFieldTypeFilter = params.hasFieldTypeFilter,
                dateFrom = params.dateFrom, hasDateFromFilter = params.hasDateFromFilter,
                dateTo = params.dateTo, hasDateToFilter = params.hasDateToFilter,
            )?.ruleName
            val perRule = dataBrowserDao.getPerRuleCounts(
                ruleIds = params.ruleIds, hasRuleFilter = params.hasRuleFilter,
                packageNames = params.packageNames, hasPackageFilter = params.hasPackageFilter,
                fieldTypes = params.fieldTypeNames, hasFieldTypeFilter = params.hasFieldTypeFilter,
                dateFrom = params.dateFrom, hasDateFromFilter = params.hasDateFromFilter,
                dateTo = params.dateTo, hasDateToFilter = params.hasDateToFilter,
            )
            val perApp = dataBrowserDao.getPerAppCounts(
                ruleIds = params.ruleIds, hasRuleFilter = params.hasRuleFilter,
                packageNames = params.packageNames, hasPackageFilter = params.hasPackageFilter,
                fieldTypes = params.fieldTypeNames, hasFieldTypeFilter = params.hasFieldTypeFilter,
                dateFrom = params.dateFrom, hasDateFromFilter = params.hasDateFromFilter,
                dateTo = params.dateTo, hasDateToFilter = params.hasDateToFilter,
            )
            val trend = buildTrend(params)
            DataStatistics(
                total = total,
                thisWeek = thisWeek,
                mostActiveRuleName = mostActiveRuleName,
                perRule = perRule,
                perApp = perApp,
                trend = trend,
            )
        }
    }

    override fun observeTotals(filter: DataBrowserFilter): Flow<List<DataTotal>> {
        val params = filter.toQueryParams()
        return dataBrowserDao.observeTotals(
            ruleIds = params.ruleIds,
            hasRuleFilter = params.hasRuleFilter,
            packageNames = params.packageNames,
            hasPackageFilter = params.hasPackageFilter,
            fieldTypes = params.fieldTypeNames,
            hasFieldTypeFilter = params.hasFieldTypeFilter,
            dateFrom = params.dateFrom,
            hasDateFromFilter = params.hasDateFromFilter,
            dateTo = params.dateTo,
            hasDateToFilter = params.hasDateToFilter,
            valueMin = params.valueMin,
            hasValueMinFilter = params.hasValueMinFilter,
            valueMax = params.valueMax,
            hasValueMaxFilter = params.hasValueMaxFilter,
            ftsQuery = params.ftsQuery,
            hasSearchFilter = params.hasSearchFilter,
        )
            .map { rows -> rows.map { it.toTotal() } }
            .catch { e ->
                Timber.e(e, "Failed to observe data browser totals")
                emit(emptyList())
            }
            .flowOn(ioDispatcher)
    }

    override fun observeTopValues(filter: DataBrowserFilter): Flow<List<DataTopValue>> {
        val params = filter.toQueryParams()
        return dataBrowserDao.observeTopValues(
            ruleIds = params.ruleIds,
            hasRuleFilter = params.hasRuleFilter,
            packageNames = params.packageNames,
            hasPackageFilter = params.hasPackageFilter,
            fieldTypes = params.fieldTypeNames,
            hasFieldTypeFilter = params.hasFieldTypeFilter,
            dateFrom = params.dateFrom,
            hasDateFromFilter = params.hasDateFromFilter,
            dateTo = params.dateTo,
            hasDateToFilter = params.hasDateToFilter,
            valueMin = params.valueMin,
            hasValueMinFilter = params.hasValueMinFilter,
            valueMax = params.valueMax,
            hasValueMaxFilter = params.hasValueMaxFilter,
            ftsQuery = params.ftsQuery,
            hasSearchFilter = params.hasSearchFilter,
        )
            .map { rows -> rows.toTopValues() }
            .catch { e ->
                Timber.e(e, "Failed to observe data browser top values")
                emit(emptyList())
            }
            .flowOn(ioDispatcher)
    }

    override suspend fun exportRows(
        filter: DataBrowserFilter,
        sink: OutputStream,
        format: ExportFormat,
    ): Result<Unit> = withContext(ioDispatcher) {
        dbCatching("Failed to export data browser records") {
            val ids = resolveSortedExecutionIds(filter)
            val writer = sink.bufferedWriter()
            val zone = ZoneId.systemDefault()
            val ruleId = filter.ruleIds.singleOrNull()
            if (ruleId != null) {
                exportPivoted(ruleId, ids, writer, format, zone)
            } else {
                exportLong(ids, writer, format, zone)
            }
            writer.flush()
        }
    }

    /** One line (or JSON entry) per extracted value: all values of every matching record, records in snapshot order. */
    private suspend fun exportLong(ids: List<String>, writer: Appendable, format: ExportFormat, zone: ZoneId) {
        when (format) {
            ExportFormat.CSV -> {
                DataCsvSerializer.writeHeader(writer)
                ids.chunked(EXPORT_BATCH_SIZE).forEach { batchIds ->
                    DataCsvSerializer.writeRows(writer, readRowsInOrder(batchIds), zone)
                }
            }
            ExportFormat.JSON -> {
                DataJsonSerializer.writeArrayStart(writer)
                ids.chunked(EXPORT_BATCH_SIZE).forEachIndexed { index, batchIds ->
                    DataJsonSerializer.writeRows(writer, readRowsInOrder(batchIds), isFirstBatch = index == 0, zone = zone)
                }
                DataJsonSerializer.writeArrayEnd(writer)
            }
        }
    }

    /**
     * One row (or JSON entry) per capture of a single rule. A first pass over the id snapshot only reads the
     * distinct (field, type, unit) combinations to fix the columns; the second streams the records.
     */
    private suspend fun exportPivoted(ruleId: String, ids: List<String>, writer: Appendable, format: ExportFormat, zone: ZoneId) {
        val chunks = ids.chunked(EXPORT_BATCH_SIZE)
        val columns = PivotColumns.resolve(
            ruleFieldOrder = dataBrowserDao.getRuleFieldNames(ruleId),
            profile = chunks.flatMap { dataBrowserDao.getFieldProfile(it) }.map { it.toProfile() },
        )
        when (format) {
            ExportFormat.CSV -> {
                DataPivotCsvSerializer.writeHeader(writer, columns)
                chunks.forEach { batchIds ->
                    DataPivotCsvSerializer.writeRecords(writer, readRecordsInOrder(batchIds), columns, zone)
                }
            }
            ExportFormat.JSON -> {
                DataJsonSerializer.writeArrayStart(writer)
                chunks.forEachIndexed { index, batchIds ->
                    DataPivotJsonSerializer.writeRecords(writer, readRecordsInOrder(batchIds), columns, isFirstBatch = index == 0, zone = zone)
                }
                DataJsonSerializer.writeArrayEnd(writer)
            }
        }
    }

    /** The same sorted snapshot the export reads; order is irrelevant to the delete but sharing the query keeps both in lockstep. */
    override suspend fun previewDelete(filter: DataBrowserFilter): Result<List<String>> = withContext(ioDispatcher) {
        dbCatching("Failed to preview data browser bulk delete") { resolveSortedExecutionIds(filter) }
    }

    override suspend fun deleteRecord(executionId: String): Result<Unit> = withContext(ioDispatcher) {
        dbCatching("Failed to delete record $executionId") { extractedFieldValueDao.deleteValuesForExecution(executionId) }
    }

    override suspend fun deleteRecords(executionIds: List<String>): Result<Int> = withContext(ioDispatcher) {
        dbCatching("Failed to bulk delete data browser records") {
            if (executionIds.isEmpty()) return@dbCatching 0
            // Chunk the bound `IN (:ids)` list like exportRows batches reads (EXPORT_BATCH_SIZE): an
            // unbounded single delete can exceed SQLite's bound-parameter limit. The whole delete
            // still stays atomic: every chunk runs inside this one withTransaction block.
            database.withTransaction {
                executionIds.chunked(EXPORT_BATCH_SIZE).sumOf { chunk ->
                    val existing = dataBrowserDao.getExecutionIdsWithValues(chunk).size
                    dataBrowserDao.deleteByExecutionIds(chunk)
                    existing
                }
            }
        }
    }

    /**
     * All values of one batch of executions. The batch query has no execution ordering; restore the
     * snapshot's (sorted) order here. The sort is stable, so values keep their extraction order.
     */
    private suspend fun readRowsInOrder(batchIds: List<String>): List<DataBrowserRow> {
        val position = batchIds.withIndex().associate { (index, id) -> id to index }
        return dataBrowserDao.getValuesForExecutions(batchIds).sortedBy { position[it.executionId] ?: Int.MAX_VALUE }
    }

    private suspend fun readRecordsInOrder(batchIds: List<String>): List<DataRecord> = readRowsInOrder(batchIds).toRecords()

    private suspend fun resolveSortedExecutionIds(filter: DataBrowserFilter): List<String> {
        val params = filter.toQueryParams()
        return dataBrowserDao.getSortedExecutionIds(
            ruleIds = params.ruleIds,
            hasRuleFilter = params.hasRuleFilter,
            packageNames = params.packageNames,
            hasPackageFilter = params.hasPackageFilter,
            fieldTypes = params.fieldTypeNames,
            hasFieldTypeFilter = params.hasFieldTypeFilter,
            dateFrom = params.dateFrom,
            hasDateFromFilter = params.hasDateFromFilter,
            dateTo = params.dateTo,
            hasDateToFilter = params.hasDateToFilter,
            valueMin = params.valueMin,
            hasValueMinFilter = params.hasValueMinFilter,
            valueMax = params.valueMax,
            hasValueMaxFilter = params.hasValueMaxFilter,
            ftsQuery = params.ftsQuery,
            hasSearchFilter = params.hasSearchFilter,
            sortKey = filter.sort.ordinal,
        )
    }

    /**
     * Day-bucketed trend for the last [TREND_WINDOW_DAYS] local calendar days (oldest first),
     * filling in zero-count days the `GROUP BY` query omits - a superset covering both the 7- and
     * 30-day views the statistics spec asks for; callers wanting the 7-day window take the last 7
     * entries.
     */
    private suspend fun buildTrend(params: DataBrowserQueryParams): List<TrendPoint> {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(currentTimeProvider.nowEpochMillis()).atZone(zone).toLocalDate()
        val windowStart = today.minusDays((TREND_WINDOW_DAYS - 1).toLong())
        val sinceMillis = windowStart.atStartOfDay(zone).toInstant().toEpochMilli()
        val buckets = dataBrowserDao.getTrend(
            params.ruleIds,
            params.hasRuleFilter,
            params.packageNames,
            params.hasPackageFilter,
            params.fieldTypeNames,
            params.hasFieldTypeFilter,
            sinceMillis,
        )
        val countsByDate = buckets.associate { it.date to it.count }
        return (0 until TREND_WINDOW_DAYS).map { offset ->
            val date = windowStart.plusDays(offset.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
            TrendPoint(date = date, count = countsByDate[date] ?: 0)
        }
    }

    private fun startOfCurrentLocalWeekMillis(): Long {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(currentTimeProvider.nowEpochMillis()).atZone(zone).toLocalDate()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    /**
     * Pages record heads from the DAO and batch-loads each page's values ([DataRecordPagingSource]).
     * [includeSearch] false ignores [DataBrowserFilter.searchQuery] (plain browse).
     */
    private fun recordPager(filter: DataBrowserFilter, includeSearch: Boolean): Flow<PagingData<DataRecord>> {
        val params = filter.toQueryParams(includeSearch)
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                prefetchDistance = PREFETCH_DISTANCE,
                enablePlaceholders = false,
                initialLoadSize = INITIAL_LOAD_SIZE,
            ),
            pagingSourceFactory = {
                DataRecordPagingSource(
                    delegate = dataBrowserDao.getRecordHeadsPaged(
                        ruleIds = params.ruleIds,
                        hasRuleFilter = params.hasRuleFilter,
                        packageNames = params.packageNames,
                        hasPackageFilter = params.hasPackageFilter,
                        fieldTypes = params.fieldTypeNames,
                        hasFieldTypeFilter = params.hasFieldTypeFilter,
                        dateFrom = params.dateFrom,
                        hasDateFromFilter = params.hasDateFromFilter,
                        dateTo = params.dateTo,
                        hasDateToFilter = params.hasDateToFilter,
                        valueMin = params.valueMin,
                        hasValueMinFilter = params.hasValueMinFilter,
                        valueMax = params.valueMax,
                        hasValueMaxFilter = params.hasValueMaxFilter,
                        ftsQuery = params.ftsQuery,
                        hasSearchFilter = params.hasSearchFilter,
                        sortKey = filter.sort.ordinal,
                    ),
                    loadValues = dataBrowserDao::getValuesForExecutions,
                )
            },
        ).flow.flowOn(ioDispatcher)
    }

    private companion object {
        const val PAGE_SIZE = 50
        const val PREFETCH_DISTANCE = 100
        const val INITIAL_LOAD_SIZE = 100
        const val TREND_WINDOW_DAYS = 30

        /** Fixed-size ID-set batching for streaming export (design.md, LOCKED). */
        const val EXPORT_BATCH_SIZE = 1000
    }
}

/** DAO-parameter shape shared by every filtered [DataBrowserDao] query. */
private data class DataBrowserQueryParams(
    val ruleIds: List<String>,
    val hasRuleFilter: Boolean,
    val packageNames: List<String>,
    val hasPackageFilter: Boolean,
    val fieldTypeNames: List<String>,
    val hasFieldTypeFilter: Boolean,
    val dateFrom: Long,
    val hasDateFromFilter: Boolean,
    val dateTo: Long,
    val hasDateToFilter: Boolean,
    val valueMin: Double,
    val hasValueMinFilter: Boolean,
    val valueMax: Double,
    val hasValueMaxFilter: Boolean,
    val ftsQuery: String,
    val hasSearchFilter: Boolean,
)

/**
 * The bind values of [this] filter, derived in one place. [includeSearch] false drops the search (plain
 * browse); otherwise a blank query means no search and a non-blank one is sanitized into an FTS match.
 */
private fun DataBrowserFilter.toQueryParams(includeSearch: Boolean = true): DataBrowserQueryParams = DataBrowserQueryParams(
    ruleIds = ruleIds,
    hasRuleFilter = ruleIds.isNotEmpty(),
    packageNames = packageNames,
    hasPackageFilter = packageNames.isNotEmpty(),
    fieldTypeNames = fieldTypes.map { it.name },
    hasFieldTypeFilter = fieldTypes.isNotEmpty(),
    dateFrom = dateFrom ?: 0L,
    hasDateFromFilter = dateFrom != null,
    dateTo = dateTo ?: Long.MAX_VALUE,
    hasDateToFilter = dateTo != null,
    valueMin = valueMin ?: 0.0,
    hasValueMinFilter = valueMin != null,
    valueMax = valueMax ?: 0.0,
    hasValueMaxFilter = valueMax != null,
    ftsQuery = FtsQuerySanitizer.toMatchExpression(if (includeSearch) searchQuery else ""),
    hasSearchFilter = includeSearch && searchQuery.isNotBlank(),
)

private fun DataTotalRow.toTotal() = DataTotal(
    fieldName = fieldName,
    type = RuleField.FieldType.valueOf(fieldType),
    unit = unit,
    sum = sum,
    count = count,
    min = minValue,
    max = maxValue,
    latest = latest,
)

/** The rows arrive grouped by field with the most frequent value first, so the top values are the first [TOP_VALUES_PER_FIELD] of each field. */
private fun List<DataTopValueRow>.toTopValues(): List<DataTopValue> = groupBy { it.fieldName }
    .flatMap { (_, rows) -> rows.take(TOP_VALUES_PER_FIELD) }
    .map { DataTopValue(fieldName = it.fieldName, value = it.valueText, count = it.count) }

private const val TOP_VALUES_PER_FIELD = 3

private fun FieldProfileRow.toProfile() = PivotFieldProfile(
    name = fieldName,
    type = RuleField.FieldType.valueOf(fieldType),
    unit = unit,
)
