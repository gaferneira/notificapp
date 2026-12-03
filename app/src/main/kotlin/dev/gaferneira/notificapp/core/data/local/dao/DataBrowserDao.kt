package dev.gaferneira.notificapp.core.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import dev.gaferneira.notificapp.domain.model.CountBucket
import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.TrendPoint
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object backing the Data Browser: the joined/filtered/searched/aggregated/bulk-delete
 * surface over `extracted_field_values ⋈ rule_executions`, with `rule_fields`, `rules` and (for the title/content
 * preview only) `notifications` as `LEFT JOIN`s. App and notification id come from the execution's snapshot
 * columns (`package_name`, `app_name`, `notification_id`), so records survive retention removing the raw
 * notification (title/content are then `NULL`): history survives rule/field deletion, so a deleted rule/field falls back to
 * the snapshot names (`rule_executions.rule_name`, `extracted_field_values.field_name`) and the
 * field-type filter uses the snapshot `extracted_field_values.field_type`.
 *
 * Every query excludes dry-run executions (`rule_executions.was_dry_run = 0`) by default. Optional
 * filters use the `IN (:x) OR :hasFilter = 0` idiom from `NotificationDao.getFilteredPaged`. Result
 * ordering can't use a bound parameter as a raw SQL identifier, so the record queries select their
 * sort key via a `CASE WHEN :sortKey = <ordinal> THEN ... END` per `DataSort` entry - exactly one
 * branch is non-null for every row (all others are `NULL` for every row, which SQLite orders as ties,
 * i.e. a no-op), with a stable `created_at DESC, id ASC` tie-breaker appended.
 *
 * The browse/search surface pages over records (one rule execution each, see [DataRecordHead]):
 * `getRecordHeadsPaged` selects the executions, `getValuesForExecutions` loads a page's values in one
 * batched query (also the export's batch read). The value-level queries remain for statistics only.
 */
@Suppress("LongParameterList") // Room binds @Query params by name only, not via a POJO's nested
// properties, so the 5-dimension DataBrowserFilter (rule/app/field-type/date-from/date-to, each
// with its own IN(:x) OR :hasFilter=0 flag) can't be collapsed into a single bind parameter -
// mirrors the same tradeoff NotificationDao.getFilteredPaged makes at a smaller scale.
@Dao
internal interface DataBrowserDao {

    @Query("SELECT COUNT(*) $AGGREGATE_JOIN_NO_RULE $FILTER_WHERE")
    suspend fun getCount(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
    ): Int

    @Query(
        """
        SELECT COALESCE(r.name, re.rule_name) AS ruleName, COUNT(*) AS count
        $AGGREGATE_JOIN_WITH_RULE
        $FILTER_WHERE
        GROUP BY re.rule_id, COALESCE(r.name, re.rule_name)
        ORDER BY count DESC, re.rule_id ASC, ruleName ASC
        LIMIT 1
        """,
    )
    suspend fun getMostActiveRule(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
    ): MostActiveRuleRow?

    @Query(
        """
        SELECT COALESCE(r.name, re.rule_name) AS label, COUNT(*) AS count, re.rule_id AS ruleId
        $AGGREGATE_JOIN_WITH_RULE
        $FILTER_WHERE
        GROUP BY re.rule_id, COALESCE(r.name, re.rule_name)
        ORDER BY count DESC, re.rule_id ASC, label ASC
        """,
    )
    suspend fun getPerRuleCounts(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
    ): List<CountBucket>

    @Query(
        """
        SELECT re.app_name AS label, COUNT(*) AS count, NULL AS ruleId
        $AGGREGATE_JOIN_NO_RULE
        $FILTER_WHERE
        GROUP BY re.package_name, re.app_name
        ORDER BY count DESC, re.package_name ASC
        """,
    )
    suspend fun getPerAppCounts(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
    ): List<CountBucket>

    // Trend bucketing expression: buckets by the user's local calendar day.
    @Query(
        """
        SELECT strftime('%Y-%m-%d', re.created_at / 1000, 'unixepoch', 'localtime') AS date, COUNT(*) AS count
        $AGGREGATE_JOIN_NO_RULE
        WHERE re.was_dry_run = 0
        AND (re.rule_id IN (:ruleIds) OR :hasRuleFilter = 0)
        AND (re.package_name IN (:packageNames) OR :hasPackageFilter = 0)
        AND (efv.field_type IN (:fieldTypes) OR :hasFieldTypeFilter = 0)
        AND re.created_at >= :sinceMillis
        GROUP BY date
        ORDER BY date ASC
        """,
    )
    suspend fun getTrend(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        sinceMillis: Long,
    ): List<TrendPoint>

    /**
     * One page source of record heads: one row per non-dry-run execution that has at least one
     * extracted value and matches the filter. Field type and search match a record when ANY of its
     * values matches (two independent `EXISTS`). The values of each page are loaded separately via
     * [getValuesForExecutions]. `FIELD_*` sort keys have no per-record meaning and fall through to
     * the `created_at DESC, id ASC` tie-breaker.
     */
    @Query(RECORD_HEAD_SELECT + RECORD_FROM + RECORD_WHERE + RECORD_SORT_ORDER)
    fun getRecordHeadsPaged(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
        valueMin: Double,
        hasValueMinFilter: Boolean,
        valueMax: Double,
        hasValueMaxFilter: Boolean,
        ftsQuery: String,
        hasSearchFilter: Boolean,
        sortKey: Int,
    ): PagingSource<Int, DataRecordHead>

    /** Number of records [getRecordHeadsPaged] lists for the same filter. */
    @Query("SELECT COUNT(*) $RECORD_FROM $RECORD_WHERE")
    suspend fun getRecordCount(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
        valueMin: Double,
        hasValueMinFilter: Boolean,
        valueMax: Double,
        hasValueMaxFilter: Boolean,
        ftsQuery: String,
        hasSearchFilter: Boolean,
    ): Int

    /**
     * Execution ids of the records [getRecordHeadsPaged] lists for the same filter, in [sortKey] order
     * (same expression as the paged list). Snapshot for the streaming export and the bulk-delete preview.
     */
    @Query("SELECT re.id $RECORD_FROM $RECORD_WHERE $RECORD_SORT_ORDER")
    suspend fun getSortedExecutionIds(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
        valueMin: Double,
        hasValueMinFilter: Boolean,
        valueMax: Double,
        hasValueMaxFilter: Boolean,
        ftsQuery: String,
        hasSearchFilter: Boolean,
        sortKey: Int,
    ): List<String>

    /**
     * Live sum/count/min/max per (field name, type, unit) of the numeric values of the records
     * [getRecordHeadsPaged] lists for the same filter, plus the group's value in its most recent capture
     * (`latest`; ties on `created_at` resolved like the list's default order). All numeric values of a
     * matching record count, not only those inside a value range, so the summary describes the records
     * the list shows. `latest` is a correlated subquery over the same filter rather than a second flow,
     * so every emission is consistent.
     */
    @Query(
        """
        SELECT COALESCE(rf.name, tv.field_name) AS fieldName, tv.field_type AS fieldType, tv.value_unit AS unit,
               SUM(tv.value_number) AS sum, COUNT(tv.value_number) AS count,
               MIN(tv.value_number) AS minValue, MAX(tv.value_number) AS maxValue,
               (
                   SELECT lv.value_number
                   $RECORD_FROM
                   JOIN extracted_field_values lv ON lv.rule_execution_id = re.id
                   LEFT JOIN rule_fields lrf ON lv.rule_field_id = lrf.id
                   $RECORD_WHERE
                   AND lv.field_type = tv.field_type AND lv.value_unit IS tv.value_unit
                   AND COALESCE(lrf.name, lv.field_name) = COALESCE(rf.name, tv.field_name)
                   AND lv.value_number IS NOT NULL
                   ORDER BY re.created_at DESC, re.id ASC, lv.rowid ASC
                   LIMIT 1
               ) AS latest
        $RECORD_FROM
        JOIN extracted_field_values tv ON tv.rule_execution_id = re.id
        LEFT JOIN rule_fields rf ON tv.rule_field_id = rf.id
        $RECORD_WHERE
        AND tv.field_type IN ('NUMBER', 'CURRENCY') AND tv.value_number IS NOT NULL
        GROUP BY COALESCE(rf.name, tv.field_name), tv.field_type, tv.value_unit
        ORDER BY count DESC, fieldName ASC, tv.field_type ASC, tv.value_unit ASC
        """,
    )
    fun observeTotals(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
        valueMin: Double,
        hasValueMinFilter: Boolean,
        valueMax: Double,
        hasValueMaxFilter: Boolean,
        ftsQuery: String,
        hasSearchFilter: Boolean,
    ): Flow<List<DataTotalRow>>

    /**
     * Live frequency of each distinct non-blank text value per STRING field over the records
     * [getRecordHeadsPaged] lists for the same filter: fields in name order, most frequent value first
     * (ties alphabetical). SQLite has no cheap per-group limit, so the repository keeps the top 3 per
     * field.
     */
    @Query(
        """
        SELECT COALESCE(rf.name, tv.field_name) AS fieldName, tv.value_text AS valueText, COUNT(*) AS count
        $RECORD_FROM
        JOIN extracted_field_values tv ON tv.rule_execution_id = re.id
        LEFT JOIN rule_fields rf ON tv.rule_field_id = rf.id
        $RECORD_WHERE
        AND tv.field_type = 'STRING' AND tv.value_text IS NOT NULL AND TRIM(tv.value_text) != ''
        GROUP BY COALESCE(rf.name, tv.field_name), tv.value_text
        ORDER BY fieldName ASC, count DESC, tv.value_text ASC
        """,
    )
    fun observeTopValues(
        ruleIds: List<String>,
        hasRuleFilter: Boolean,
        packageNames: List<String>,
        hasPackageFilter: Boolean,
        fieldTypes: List<String>,
        hasFieldTypeFilter: Boolean,
        dateFrom: Long,
        hasDateFromFilter: Boolean,
        dateTo: Long,
        hasDateToFilter: Boolean,
        valueMin: Double,
        hasValueMinFilter: Boolean,
        valueMax: Double,
        hasValueMaxFilter: Boolean,
        ftsQuery: String,
        hasSearchFilter: Boolean,
    ): Flow<List<DataTopValueRow>>

    /**
     * Distinct (field name, type, unit) combinations present in the given executions, in first-seen
     * (extraction) order. Drives the pivoted export's columns without reading the values twice.
     */
    @Query(
        """
        SELECT COALESCE(rf.name, efv.field_name) AS fieldName, efv.field_type AS fieldType, efv.value_unit AS unit
        FROM extracted_field_values efv
        LEFT JOIN rule_fields rf ON efv.rule_field_id = rf.id
        WHERE efv.rule_execution_id IN (:executionIds)
        GROUP BY COALESCE(rf.name, efv.field_name), efv.field_type, efv.value_unit
        ORDER BY MIN(efv.rowid) ASC
        """,
    )
    suspend fun getFieldProfile(executionIds: List<String>): List<FieldProfileRow>

    /** Current field names of the rule's `SAVE_DATA` action, in the rule's field order. */
    @Query(
        """
        SELECT rf.name FROM rule_fields rf
        JOIN rule_actions ra ON rf.action_id = ra.id
        WHERE ra.rule_id = :ruleId AND ra.type = 'SAVE_DATA'
        ORDER BY rf.rowid ASC
        """,
    )
    suspend fun getRuleFieldNames(ruleId: String): List<String>

    /** All values of the given executions (one batched query per page), in extraction order. */
    @Query("$ROW_SELECT WHERE efv.rule_execution_id IN (:executionIds) ORDER BY efv.rowid ASC")
    suspend fun getValuesForExecutions(executionIds: List<String>): List<DataBrowserRow>

    /** The subset of [executionIds] that still has at least one value. */
    @Query("SELECT DISTINCT rule_execution_id FROM extracted_field_values WHERE rule_execution_id IN (:executionIds)")
    suspend fun getExecutionIdsWithValues(executionIds: List<String>): List<String>

    /** Delete every value of the given executions (the record disappears; the execution row stays). */
    @Query("DELETE FROM extracted_field_values WHERE rule_execution_id IN (:executionIds)")
    suspend fun deleteByExecutionIds(executionIds: List<String>): Int
}

/** Projection for [DataBrowserDao.getRecordHeadsPaged]: the per-execution part of a `DataRecord`. */
internal data class DataRecordHead(
    val executionId: String,
    val notificationId: String?,
    val ruleName: String,
    val packageName: String,
    val appName: String,
    val createdAt: Long,
)

/** Projection for [DataBrowserDao.observeTotals]. */
internal data class DataTotalRow(
    val fieldName: String,
    val fieldType: String,
    val unit: String?,
    val sum: Double,
    val count: Int,
    val minValue: Double,
    val maxValue: Double,
    val latest: Double,
)

/** Projection for [DataBrowserDao.observeTopValues]. */
internal data class DataTopValueRow(val fieldName: String, val valueText: String, val count: Int)

/** Projection for [DataBrowserDao.getFieldProfile]. */
internal data class FieldProfileRow(val fieldName: String, val fieldType: String, val unit: String?)

/** Projection for [DataBrowserDao.getMostActiveRule]. */
internal data class MostActiveRuleRow(val ruleName: String, val count: Int)

private const val ROW_SELECT = """
    SELECT
        efv.id AS valueId,
        efv.rule_execution_id AS executionId,
        re.notification_id AS notificationId,
        COALESCE(r.name, re.rule_name) AS ruleName,
        re.package_name AS packageName,
        re.app_name AS appName,
        COALESCE(rf.name, efv.field_name) AS fieldName,
        efv.field_type AS fieldType,
        efv.value_text AS valueText,
        efv.value_number AS valueNumber,
        efv.value_epoch_day AS valueDate,
        efv.value_unit AS unit,
        n.title AS notificationTitle,
        n.content AS notificationContent,
        re.created_at AS createdAt
    FROM extracted_field_values efv
    LEFT JOIN rule_fields rf ON efv.rule_field_id = rf.id
    JOIN rule_executions re ON efv.rule_execution_id = re.id
    LEFT JOIN rules r ON re.rule_id = r.id
    LEFT JOIN notifications n ON re.notification_id = n.id
"""

/** Base join for aggregation queries that need the rule name (per-rule counts, most-active). */
private const val AGGREGATE_JOIN_WITH_RULE = """
    FROM extracted_field_values efv
    JOIN rule_executions re ON efv.rule_execution_id = re.id
    LEFT JOIN rules r ON re.rule_id = r.id
"""

/** Base join for aggregation/count queries that don't need the rule name. */
private const val AGGREGATE_JOIN_NO_RULE = """
    FROM extracted_field_values efv
    JOIN rule_executions re ON efv.rule_execution_id = re.id
"""

/**
 * Shared optional-filter predicate: rule / source app / field type / date range, plus the
 * mandatory dry-run exclusion. Every query above joins `efv` and `re` under those aliases
 * (`rf`/`r` are optional LEFT JOINs the fragment never touches), so it is reusable verbatim.
 * The field-type filter reads the snapshot `efv.field_type` so orphaned values still match.
 */
private const val FILTER_WHERE = """
    WHERE re.was_dry_run = 0
    AND (re.rule_id IN (:ruleIds) OR :hasRuleFilter = 0)
    AND (re.package_name IN (:packageNames) OR :hasPackageFilter = 0)
    AND (efv.field_type IN (:fieldTypes) OR :hasFieldTypeFilter = 0)
    AND (re.created_at >= :dateFrom OR :hasDateFromFilter = 0)
    AND (re.created_at <= :dateTo OR :hasDateToFilter = 0)
"""

private const val RECORD_HEAD_SELECT = """
    SELECT
        re.id AS executionId,
        re.notification_id AS notificationId,
        COALESCE(r.name, re.rule_name) AS ruleName,
        re.package_name AS packageName,
        re.app_name AS appName,
        re.created_at AS createdAt
"""

private const val RECORD_FROM = """
    FROM rule_executions re
    LEFT JOIN rules r ON re.rule_id = r.id
"""

/**
 * Record-level filter: rule / app / date constrain the execution; a record only exists when it has a
 * value; field type, numeric range (NUMBER/CURRENCY values only) and text search each match when ANY
 * value of the execution matches. The dry-run exclusion is mandatory, as for every Data Browser query.
 */
private const val RECORD_WHERE = """
    WHERE re.was_dry_run = 0
    AND (re.rule_id IN (:ruleIds) OR :hasRuleFilter = 0)
    AND (re.package_name IN (:packageNames) OR :hasPackageFilter = 0)
    AND (re.created_at >= :dateFrom OR :hasDateFromFilter = 0)
    AND (re.created_at <= :dateTo OR :hasDateToFilter = 0)
    AND EXISTS (SELECT 1 FROM extracted_field_values efv WHERE efv.rule_execution_id = re.id)
    AND (:hasFieldTypeFilter = 0 OR EXISTS (
        SELECT 1 FROM extracted_field_values efv
        WHERE efv.rule_execution_id = re.id AND efv.field_type IN (:fieldTypes)
    ))
    AND ((:hasValueMinFilter = 0 AND :hasValueMaxFilter = 0) OR EXISTS (
        SELECT 1 FROM extracted_field_values efv
        WHERE efv.rule_execution_id = re.id
        AND efv.field_type IN ('NUMBER', 'CURRENCY') AND efv.value_number IS NOT NULL
        AND (:hasValueMinFilter = 0 OR efv.value_number >= :valueMin)
        AND (:hasValueMaxFilter = 0 OR efv.value_number <= :valueMax)
    ))
    AND (:hasSearchFilter = 0 OR EXISTS (
        SELECT 1 FROM extracted_field_values efv
        WHERE efv.rule_execution_id = re.id
        AND efv.rowid IN (
            SELECT rowid FROM extracted_field_values_fts WHERE extracted_field_values_fts MATCH :ftsQuery
        )
    ))
"""

private const val RECORD_SORT_ORDER = """
    ORDER BY
        CASE WHEN :sortKey = 0 THEN re.created_at END DESC,
        CASE WHEN :sortKey = 1 THEN re.created_at END ASC,
        CASE WHEN :sortKey = 2 THEN COALESCE(r.name, re.rule_name) END ASC,
        CASE WHEN :sortKey = 3 THEN COALESCE(r.name, re.rule_name) END DESC,
        CASE WHEN :sortKey = 4 THEN re.app_name END ASC,
        CASE WHEN :sortKey = 5 THEN re.app_name END DESC,
        re.created_at DESC,
        re.id ASC
"""
