package dev.gaferneira.notificapp.features.databrowser.contract

import androidx.paging.LoadState
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.domain.model.preferences.DataSummarySettings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet

/**
 * UI state for the Data Browser screen. The paged record list itself is exposed as a separate
 * `Flow<PagingData<DataRecord>>` from the ViewModel (mirroring `InboxViewModel`), not stored
 * here - this state only holds filter configuration and delete-confirmation state.
 *
 * No `core.extraction` imports here (architectureCheck rule 7: contract purity) - `DataRecord`
 * / `DataBrowserFilter` are plain `domain.model` types, not extraction internals.
 */
data class DataBrowserUiState(
    val filter: DataBrowserFilter = DataBrowserFilter(),
    /** Count of records a bulk delete would remove, shown in the confirmation dialog. Null = dialog hidden. */
    val pendingDeleteCount: Int? = null,
    val isExporting: Boolean = false,
    /** Rules the filter sheet offers: only rules that extract at least one field (Extract data). */
    val ruleOptions: ImmutableList<FilterOption> = persistentListOf(),
    /** Apps the filter sheet offers: apps that have captured notifications. */
    val appOptions: ImmutableList<FilterOption> = persistentListOf(),
    /** Rules offered as quick filter chips: the ones with the most records first, see [topRuleOptions]. */
    val quickRules: ImmutableList<FilterOption> = persistentListOf(),
    /** The chosen layout. Only effective while the filter has exactly one rule, see [isTableMode]. */
    val viewMode: DataViewMode = DataViewMode.CARDS,
    /** Field names of the single filtered rule, in the rule's field order; the table's base columns. */
    val tableColumns: ImmutableList<String> = persistentListOf(),
    /** Aggregates of the numeric values matching the filter, limited to the summarized fields (see [summaryScope]). */
    val totals: ImmutableList<DataTotal> = persistentListOf(),
    /** Top values of the summarized text fields; empty while the Top values metric is off. */
    val topValues: ImmutableList<DataTopValue> = persistentListOf(),
    /** True while the summary card is expanded; kept across process death. */
    val summaryExpanded: Boolean = false,
    /** Metrics the summary shows (global setting). */
    val summaryMetrics: ImmutableSet<DataSummaryMetric> = DataSummarySettings.DEFAULT_METRICS.toImmutableSet(),
    /** The single filtered rule's summarizable fields with their selection; empty unless exactly one rule is filtered. */
    val summaryFieldOptions: ImmutableList<SummaryFieldOption> = persistentListOf(),
    /** True when the filter matches something the summary could cover, so the card is shown (even if the selection hides it all). */
    val hasSummaryData: Boolean = false,
)

/** Cards (one per capture) or a compact table (one row per capture, one column per field). */
enum class DataViewMode { CARDS, TABLE }

/** The table needs one fixed set of columns, so it is only offered while exactly one rule is filtered. */
fun DataBrowserFilter.supportsTable(): Boolean = ruleIds.size == 1

/** True when the list renders as a table: it was chosen and the filter allows it. */
fun DataBrowserUiState.isTableMode(): Boolean = viewMode == DataViewMode.TABLE && filter.supportsTable()

/**
 * Table columns: the rule's [ruleFields] first, then field names only seen in [loaded] records (fields
 * since deleted from the rule), in first-seen order. Columns can only grow while paging loads more records.
 */
fun tableColumnNames(ruleFields: List<String>, loaded: List<DataRecord>): List<String> = (ruleFields + loaded.flatMap { record -> record.fields.map { it.name } }).distinct()

/** One selectable entry (rule or app) offered by the filter sheet; [label] is the display text. */
data class FilterOption(val id: String, val label: String)

/** How many rules the quick filter row offers before the filter sheet. */
const val QUICK_RULE_LIMIT = 4

/**
 * The rules worth a quick chip: those with at least one record, most records first (ties by name),
 * at most [limit]. [recordCounts] is keyed by rule name, as the statistics report it.
 */
fun topRuleOptions(options: List<FilterOption>, recordCounts: Map<String, Int>, limit: Int = QUICK_RULE_LIMIT): List<FilterOption> = options
    .filter { (recordCounts[it.label] ?: 0) > 0 }
    .sortedWith(compareByDescending<FilterOption> { recordCounts.getValue(it.label) }.thenBy { it.label.lowercase() })
    .take(limit)

/** One dismissible entry of the active-filter chips row. */
sealed interface DataFilterChip {
    data class Rule(val id: String) : DataFilterChip
    data class App(val packageName: String) : DataFilterChip
    data class FieldType(val type: RuleField.FieldType) : DataFilterChip
    data object DateRange : DataFilterChip
    data object ValueRange : DataFilterChip
}

/** The individual active filters, in display order (rules, apps, field types, date range, value range). */
fun DataBrowserFilter.activeChips(): List<DataFilterChip> = buildList {
    ruleIds.forEach { add(DataFilterChip.Rule(it)) }
    packageNames.forEach { add(DataFilterChip.App(it)) }
    fieldTypes.forEach { add(DataFilterChip.FieldType(it)) }
    if (dateFrom != null || dateTo != null) add(DataFilterChip.DateRange)
    if (valueMin != null || valueMax != null) add(DataFilterChip.ValueRange)
}

/** This filter without the single value represented by [chip]; everything else (incl. sort) is kept. */
fun DataBrowserFilter.without(chip: DataFilterChip): DataBrowserFilter = when (chip) {
    is DataFilterChip.Rule -> copy(ruleIds = ruleIds - chip.id)
    is DataFilterChip.App -> copy(packageNames = packageNames - chip.packageName)
    is DataFilterChip.FieldType -> copy(fieldTypes = fieldTypes - chip.type)
    DataFilterChip.DateRange -> copy(dateFrom = null, dateTo = null)
    DataFilterChip.ValueRange -> copy(valueMin = null, valueMax = null)
}

/** Count of active filter dimensions (rule, app, field type, date range, value range), each counted once, for the badge. */
fun DataBrowserFilter.activeFilterCount(): Int = (if (ruleIds.isNotEmpty()) 1 else 0) +
    (if (packageNames.isNotEmpty()) 1 else 0) +
    (if (fieldTypes.isNotEmpty()) 1 else 0) +
    (if (dateFrom != null || dateTo != null) 1 else 0) +
    (if (valueMin != null || valueMax != null) 1 else 0)

/**
 * True when the user narrowed the list by a rule, app, field type, date bound or a non-blank search.
 * Sort does not count, so "nothing matches" is only reported when the user can actually undo something.
 */
fun DataBrowserFilter.isNarrowed(): Boolean = activeFilterCount() > 0 || searchQuery.isNotBlank()

/**
 * True when a dimension that matches single values is active (search, field type, value range). A record
 * matches when any of its values does, so a bulk delete under one of these removes fields that did not match.
 */
fun DataBrowserFilter.hasValueLevelFilter(): Boolean = searchQuery.isNotBlank() || fieldTypes.isNotEmpty() || valueMin != null || valueMax != null

/**
 * Sort options offered for records. `FIELD_ASC`/`FIELD_DESC` stay in [DataSort] (their ordinals are SQL
 * parameters and export still uses them) but have no meaning for a multi-field record, so the menu hides them.
 */
val RECORD_SORT_OPTIONS: List<DataSort> = DataSort.entries - setOf(DataSort.FIELD_ASC, DataSort.FIELD_DESC)

/** What the Data list area renders for a given paging refresh state. */
enum class DataListContent { Loading, Error, FilterEmpty, NoData, Records }

/** Pure branch selection for the Data list; empty states never show while loading (no flicker). */
fun dataListContent(refresh: LoadState, itemCount: Int, filter: DataBrowserFilter): DataListContent = when {
    refresh is LoadState.Loading -> DataListContent.Loading
    refresh is LoadState.Error -> DataListContent.Error
    itemCount > 0 -> DataListContent.Records
    filter.isNarrowed() -> DataListContent.FilterEmpty
    else -> DataListContent.NoData
}

/**
 * UI Events for DataBrowserScreen.
 */
sealed interface DataBrowserEvent {
    data class OnSearchQueryChange(val query: String) : DataBrowserEvent
    data class OnFilterChange(val filter: DataBrowserFilter) : DataBrowserEvent
    data class OnSortChange(val sort: DataSort) : DataBrowserEvent

    /** Switches between cards and table; kept across process death, only effective for a single-rule filter. */
    data class OnViewModeChange(val mode: DataViewMode) : DataBrowserEvent

    /** Resets rule, app, date, field-type filters and the search query; keeps the sort. */
    data object OnClearFilters : DataBrowserEvent

    /** Removes the single filter value behind a chip. */
    data class OnRemoveFilterChip(val chip: DataFilterChip) : DataBrowserEvent
    data class OnExportClick(val format: ExportFormat) : DataBrowserEvent

    /** Swipe/accessibility delete: hides the record and offers Undo; the real delete (all its values) is deferred. */
    data class OnDeleteRecordClick(val executionId: String) : DataBrowserEvent

    /** Undo snackbar action: restores the record hidden for [executionId] without touching the repository. */
    data class OnUndoDelete(val executionId: String) : DataBrowserEvent

    /** Undo window ended (snackbar dismissed/timed out): commits the pending delete for [executionId]. */
    data class OnDeleteCommitted(val executionId: String) : DataBrowserEvent

    /** Events of the summary card; handled together by the ViewModel. */
    sealed interface SummaryEvent : DataBrowserEvent

    /** Expands or collapses the summary card; kept across process death. */
    data object OnToggleSummaryExpanded : SummaryEvent

    /** Switches one summary metric on or off (global); the last enabled metric cannot be switched off. */
    data class OnToggleSummaryMetric(val metric: DataSummaryMetric) : SummaryEvent

    /** Switches one field of the single filtered rule in or out of the summary (saved per rule); the last selected field stays. */
    data class OnToggleSummaryField(val fieldName: String) : SummaryEvent

    /** Events of the bulk-delete flow (preview, confirm, cancel); handled together by the ViewModel. */
    sealed interface BulkDeleteEvent : DataBrowserEvent
    data object OnBulkDeleteClick : BulkDeleteEvent
    data object OnConfirmBulkDelete : BulkDeleteEvent
    data object OnCancelBulkDelete : BulkDeleteEvent
}

/**
 * UI Effects (one-time events) for DataBrowserScreen.
 *
 * Export is a streamed, potentially large write (never a single in-memory
 * materialization), so the effect only tells the UI *when* to open a real file `OutputStream` -
 * it never carries the exported content itself. The UI opens a cache-file sink on
 * [RequestExportSink] and calls `DataBrowserViewModel.exportTo(sink, format)` directly (a plain
 * suspend function, not routed through [DataBrowserEvent]/this channel, since only the UI layer
 * can create an Android file/Uri), then renames the temp file into place and launches the share
 * sheet itself on success - mirroring the file-ownership split already used by
 * `RulesScreen.shareRuleJson`.
 */
sealed interface DataBrowserEffect {
    data class RequestExportSink(val format: ExportFormat) : DataBrowserEffect
    data class ShowError(val message: UiText) : DataBrowserEffect

    /** Shows the Undo snackbar for the record hidden by a pending delete of [executionId]. */
    data class ShowUndoDelete(val executionId: String) : DataBrowserEffect

    /** [count] records were removed by the bulk delete. */
    data class ShowBulkDeleted(val count: Int) : DataBrowserEffect
}
