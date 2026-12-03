package dev.gaferneira.notificapp.features.databrowser.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.core.ui.text.uniqueRuleLabels
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.domain.model.preferences.DataSummarySettings
import dev.gaferneira.notificapp.domain.model.saveDataFields
import dev.gaferneira.notificapp.domain.repository.DataBrowserRepository
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.domain.repository.RuleRepository
import dev.gaferneira.notificapp.domain.repository.UserPreferencesRepository
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEffect
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserUiState
import dev.gaferneira.notificapp.features.databrowser.contract.DataViewMode
import dev.gaferneira.notificapp.features.databrowser.contract.FilterOption
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryFieldOption
import dev.gaferneira.notificapp.features.databrowser.contract.summaryFieldOptions
import dev.gaferneira.notificapp.features.databrowser.contract.summaryScope
import dev.gaferneira.notificapp.features.databrowser.contract.topRuleOptions
import dev.gaferneira.notificapp.features.databrowser.contract.without
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.OutputStream

/**
 * ViewModel for the Data Browser Screen.
 *
 * Implements MVI pattern per ADR 001:
 * - StateFlow for UI state (filter, view mode, table columns, summary, delete-confirmation, export-in-progress)
 * - Separate `Flow<PagingData<DataRecord>>` for paginated content (one record per captured rule execution), recreated per filter change
 *   via `flatMapLatest` (mirrors `InboxViewModel`)
 * - Channel for effects
 * - Centralized event handling via onEvent()
 *
 * Bulk delete NEVER re-resolves the filter at confirm time: [onBulkDeleteClick] resolves and
 * caches the concrete execution-ID list (the matching records) via `previewDelete`, and
 * [onConfirmBulkDelete] deletes exactly that cached list, per the data-deletion spec's "only the
 * originally-resolved ID set is deleted".
 *
 * Single-record delete is deferred behind an Undo window: [onDeleteRecordClick] only hides the record
 * (via [hiddenExecutionIds], filtered out of [records]) and offers Undo; the repository delete (all of
 * the record's values) happens when the [UNDO_WINDOW_MS] timer owned by this ViewModel fires (so a
 * rotation never commits early), on [DataBrowserEvent.OnDeleteCommitted] (snackbar dismissed), when
 * another delete starts, before an export or bulk-delete preview (so the hidden record is not exported
 * or counted), or in [onCleared]. Undo restores the record without touching the repository.
 *
 * Export is a streamed write, so [exportTo] is a plain suspend function the UI calls directly with
 * a real `OutputStream` sink it owns - not routed through [DataBrowserEvent]/the effect channel,
 * since only the UI layer can create an Android file/Uri. See [DataBrowserEffect] doc for the full
 * split of responsibilities.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList") // Hilt ViewModel: assisted args + SavedStateHandle + repositories + injected dispatcher, same precedent as RuleEditorViewModel
@HiltViewModel(assistedFactory = DataBrowserViewModel.Factory::class)
class DataBrowserViewModel @AssistedInject constructor(
    @Assisted visitArgs: DataBrowserVisitArgs,
    private val savedStateHandle: SavedStateHandle,
    private val dataBrowserRepository: DataBrowserRepository,
    private val ruleRepository: RuleRepository,
    private val notificationRepository: NotificationRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : MviViewModel<DataBrowserUiState, DataBrowserEvent, DataBrowserEffect>(
    DataBrowserUiState(
        filter = DataBrowserFilter(
            ruleIds = listOfNotNull(savedStateHandle.resolveRuleId(visitArgs.ruleId)),
            dateFrom = savedStateHandle.resolveSince(visitArgs.since),
        ),
        viewMode = savedStateHandle.resolveViewMode(),
        summaryExpanded = savedStateHandle[KEY_SUMMARY_EXPANDED] ?: false,
    ),
) {

    @AssistedFactory
    interface Factory {
        /**
         * [DataBrowserVisitArgs.ruleId] pre-filters the list to that rule and [DataBrowserVisitArgs.since] (inclusive epoch millis) to
         * data from then on, with no upper bound. Both are removable chips, seeded only on first creation: their
         * current values live in the `SavedStateHandle` so a removed chip stays removed after process death.
         */
        fun create(visitArgs: DataBrowserVisitArgs): DataBrowserViewModel
    }

    /** Records swiped away: hidden from [records] immediately, deleted for real once committed. */
    private val hiddenExecutionIds = MutableStateFlow<Set<String>>(emptySet())

    /** The single record whose delete is still inside its Undo window, if any. */
    private var pendingDeleteId: String? = null

    /** Fires [commitPendingDelete] once the Undo window of [pendingDeleteId] elapses. */
    private var undoTimerJob: Job? = null

    /** The last ID list resolved by [onBulkDeleteClick]; [onConfirmBulkDelete] deletes exactly this set. */
    private var previewedDeleteIds: List<String> = emptyList()

    /**
     * The paginated record stream. Recreated whenever [DataBrowserUiState.filter] changes via
     * `flatMapLatest`; a blank [DataBrowserFilter.searchQuery] uses the plain filtered browse
     * query, a non-blank one uses the FTS-backed search query.
     */
    val records: Flow<PagingData<DataRecord>> =
        uiState
            .map { it.filter }
            .distinctUntilChanged()
            .flatMapLatest { filter ->
                if (filter.searchQuery.isBlank()) {
                    dataBrowserRepository.browsePaged(filter)
                } else {
                    dataBrowserRepository.searchPaged(filter)
                }
            }
            .cachedIn(viewModelScope)
            .combine(hiddenExecutionIds) { paging, hidden ->
                if (hidden.isEmpty()) paging else paging.filter { it.executionId !in hidden }
            }

    /** Extracted fields per rule id, from the observed rules; feeds [DataBrowserUiState.tableColumns] and the summary's field options. */
    private val ruleFields = MutableStateFlow<Map<String, List<RuleField>>>(emptyMap())

    init {
        observeFilterOptions()
        observeTableColumns()
        observeSummary()
    }

    override fun onEvent(event: DataBrowserEvent) {
        when (event) {
            is DataBrowserEvent.OnSearchQueryChange -> updateFilter { copy(searchQuery = event.query) }
            is DataBrowserEvent.OnFilterChange -> updateFilter { event.filter }
            is DataBrowserEvent.OnSortChange -> updateFilter { copy(sort = event.sort) }
            is DataBrowserEvent.OnViewModeChange -> {
                savedStateHandle[KEY_VIEW_MODE] = event.mode.name
                setState { copy(viewMode = event.mode) }
            }
            is DataBrowserEvent.OnRemoveFilterChip -> updateFilter { without(event.chip) }
            DataBrowserEvent.OnClearFilters -> updateFilter { DataBrowserFilter(sort = sort) }
            is DataBrowserEvent.OnExportClick -> onExportClick(event.format)
            is DataBrowserEvent.OnDeleteRecordClick -> onDeleteRecordClick(event.executionId)
            is DataBrowserEvent.OnUndoDelete -> onUndoDelete(event.executionId)
            is DataBrowserEvent.OnDeleteCommitted -> commitPendingDelete(event.executionId)
            is DataBrowserEvent.SummaryEvent -> onSummaryEvent(event)
            is DataBrowserEvent.BulkDeleteEvent -> onBulkDeleteEvent(event)
        }
    }

    private fun onSummaryEvent(event: DataBrowserEvent.SummaryEvent) {
        when (event) {
            DataBrowserEvent.OnToggleSummaryExpanded -> onToggleSummaryExpanded()
            is DataBrowserEvent.OnToggleSummaryMetric -> onToggleSummaryMetric(event.metric)
            is DataBrowserEvent.OnToggleSummaryField -> onToggleSummaryField(event.fieldName)
        }
    }

    private fun onBulkDeleteEvent(event: DataBrowserEvent.BulkDeleteEvent) {
        when (event) {
            DataBrowserEvent.OnBulkDeleteClick -> onBulkDeleteClick()
            DataBrowserEvent.OnConfirmBulkDelete -> onConfirmBulkDelete()
            DataBrowserEvent.OnCancelBulkDelete -> onCancelBulkDelete()
        }
    }

    private inline fun updateFilter(crossinline reducer: DataBrowserFilter.() -> DataBrowserFilter) {
        val newFilter = uiState.value.filter.reducer()
        setState { copy(filter = newFilter) }
        // Only the route-seeded dimensions are restorable; keep them current so removed chips stay removed.
        savedStateHandle[KEY_RULE_ID] = newFilter.ruleIds.singleOrNull()
        savedStateHandle[KEY_SINCE] = newFilter.dateFrom.takeIf { newFilter.dateTo == null }
    }

    /**
     * Feeds the filter sheet: rules limited to those that extract at least one field (so every
     * offered rule can return results) and apps that have captured notifications.
     */
    private fun observeFilterOptions() {
        viewModelScope.launch {
            ruleRepository.observeAllRules().collect { rules ->
                val withData = rules.filter { it.saveDataFields().isNotEmpty() }
                val labels = uniqueRuleLabels(withData.map { it.id to it.name })
                val options = withData
                    .map { FilterOption(id = it.id, label = labels.getValue(it.id)) }
                    .sortedBy { it.label.lowercase() }
                setState { copy(ruleOptions = options.toImmutableList()) }
                val counts = dataBrowserRepository.statistics(DataBrowserFilter()).getOrNull()
                    ?.perRule.orEmpty().mapNotNull { bucket -> bucket.ruleId?.let { it to bucket.count } }.toMap()
                setState { copy(quickRules = topRuleOptions(options, counts).toImmutableList()) }
                ruleFields.value = rules.associate { rule -> rule.id to rule.saveDataFields() }
            }
        }
        viewModelScope.launch {
            notificationRepository.observeAppsWithNotifications().collect { apps ->
                val options = apps
                    .map { FilterOption(id = it.packageName, label = it.name) }
                    .sortedBy { it.label.lowercase() }
                setState { copy(appOptions = options.toImmutableList()) }
            }
        }
    }

    /** The single filtered rule's field names, or none when zero or several rules are filtered. */
    private fun observeTableColumns() {
        viewModelScope.launch {
            combine(
                uiState.map { it.filter.ruleIds.singleOrNull() }.distinctUntilChanged(),
                ruleFields,
            ) { ruleId, fieldsByRule -> ruleId?.let { fieldsByRule[it] }.orEmpty().map { it.name } }
                .distinctUntilChanged()
                .collect { names -> setState { copy(tableColumns = names.toImmutableList()) } }
        }
    }

    /**
     * Live summary of the records matching the current filter: numeric aggregates and text top values
     * (both follow filter and data changes) narrowed by the saved metrics and, for a single filtered rule,
     * that rule's saved field selection. Several or no rules summarize every numeric field and no text
     * field, so cross-rule results stay free of noise.
     */
    private fun observeSummary() {
        val filters = uiState.map { it.filter }.distinctUntilChanged()
        val totals = filters.flatMapLatest { filter -> dataBrowserRepository.observeTotals(filter) }
        val topValues = filters.flatMapLatest { filter -> dataBrowserRepository.observeTopValues(filter) }
        val singleRuleId = filters.map { it.ruleIds.singleOrNull() }.distinctUntilChanged()
        viewModelScope.launch {
            combine(
                totals,
                topValues,
                userPreferencesRepository.observeDataSummarySettings(),
                ruleFields,
                singleRuleId,
            ) { totalRows, topRows, settings, fieldsByRule, ruleId ->
                buildSummary(totalRows, topRows, settings, ruleId?.let { fieldsByRule[it] }, ruleId)
            }.collect { summary ->
                setState {
                    copy(
                        totals = summary.totals.toImmutableList(),
                        topValues = summary.topValues.toImmutableList(),
                        summaryMetrics = summary.metrics.toImmutableSet(),
                        summaryFieldOptions = summary.fieldOptions.toImmutableList(),
                        hasSummaryData = summary.hasData,
                    )
                }
            }
        }
    }

    private class SummaryState(
        val totals: List<DataTotal>,
        val topValues: List<DataTopValue>,
        val metrics: Set<DataSummaryMetric>,
        val fieldOptions: List<SummaryFieldOption>,
        val hasData: Boolean,
    )

    /** [ruleFields] is the single filtered rule's fields, or null when no single known rule is filtered. */
    private fun buildSummary(
        totals: List<DataTotal>,
        topValues: List<DataTopValue>,
        settings: DataSummarySettings,
        ruleFields: List<RuleField>?,
        ruleId: String?,
    ): SummaryState {
        val options = ruleFields?.let { summaryFieldOptions(it, settings.fieldsByRule[ruleId]) }
        val scope = summaryScope(totals, topValues, options)
        val showTopValues = DataSummaryMetric.TOP_VALUES in settings.metrics
        return SummaryState(
            totals = scope.totals,
            topValues = if (showTopValues) scope.topValues else emptyList(),
            metrics = settings.metrics,
            fieldOptions = options.orEmpty(),
            hasData = scope.totals.isNotEmpty() || scope.topValues.isNotEmpty(),
        )
    }

    private fun onToggleSummaryExpanded() {
        val expanded = !uiState.value.summaryExpanded
        savedStateHandle[KEY_SUMMARY_EXPANDED] = expanded
        setState { copy(summaryExpanded = expanded) }
    }

    private fun onToggleSummaryMetric(metric: DataSummaryMetric) {
        val metrics = uiState.value.summaryMetrics
        if (metrics.size == 1 && metric in metrics) return // the last metric stays on
        viewModelScope.launch {
            userPreferencesRepository.toggleDataSummaryMetric(metric).onFailure(::reportSummarySettingsFailure)
        }
    }

    private fun onToggleSummaryField(fieldName: String) {
        val ruleId = uiState.value.filter.ruleIds.singleOrNull()
        val options = uiState.value.summaryFieldOptions
        val selected = options.filter { it.selected }.map { it.name }.toSet()
        val next = if (fieldName in selected) selected - fieldName else selected + fieldName
        // The last selected field stays summarized, and only the rule's own fields can be toggled.
        if (ruleId == null || next.isEmpty() || options.none { it.name == fieldName }) return
        viewModelScope.launch {
            userPreferencesRepository.setDataSummaryFields(ruleId, next).onFailure(::reportSummarySettingsFailure)
        }
    }

    private fun reportSummarySettingsFailure(e: Throwable) {
        Timber.e(e, "Failed to save data summary settings")
        sendEffect(DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_summary_settings)))
    }

    private fun onExportClick(format: ExportFormat) {
        sendEffect(DataBrowserEffect.RequestExportSink(format))
    }

    /**
     * Streams the currently filtered data to [sink] as [format] via the repository. Called
     * directly by the UI (not through [onEvent]) once it has opened a real cache-file
     * `OutputStream` in response to [DataBrowserEffect.RequestExportSink].
     */
    suspend fun exportTo(sink: OutputStream, format: ExportFormat): Result<Unit> {
        // A row hidden by a pending Undo must not leak into the export: make that delete final first.
        commitPendingNow()
        setState { copy(isExporting = true) }
        val result = try {
            dataBrowserRepository.exportRows(uiState.value.filter, sink, format)
        } finally {
            setState { copy(isExporting = false) }
        }
        result.onFailure { e ->
            Timber.e(e, "Failed to export data browser rows")
            sendEffect(DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_export)))
        }
        return result
    }

    private fun onDeleteRecordClick(executionId: String) {
        // A second swipe closes the previous Undo window: the first delete becomes final.
        pendingDeleteId?.let { commitPendingDelete(it) }
        pendingDeleteId = executionId
        hiddenExecutionIds.value += executionId
        sendEffect(DataBrowserEffect.ShowUndoDelete(executionId))
        undoTimerJob = viewModelScope.launch {
            delay(UNDO_WINDOW_MS)
            commitPendingDelete(executionId)
        }
    }

    private fun onUndoDelete(executionId: String) {
        if (pendingDeleteId != executionId) return
        pendingDeleteId = null
        undoTimerJob?.cancel()
        hiddenExecutionIds.value -= executionId
    }

    /** Deletes [executionId] if it is still the pending one; stale commits (already committed/undone) are ignored. */
    private fun commitPendingDelete(executionId: String) {
        if (pendingDeleteId != executionId) return
        pendingDeleteId = null
        undoTimerJob?.cancel()
        viewModelScope.launch { deleteAndReport(executionId) }
    }

    /** Commits the pending delete (if any) and waits for it, so callers read a repository without the hidden record. */
    private suspend fun commitPendingNow() {
        val id = pendingDeleteId ?: return
        pendingDeleteId = null
        undoTimerJob?.cancel()
        deleteAndReport(id)
    }

    private suspend fun deleteAndReport(executionId: String) {
        dataBrowserRepository.deleteRecord(executionId)
            .onFailure { e ->
                Timber.e(e, "Failed to delete record $executionId")
                hiddenExecutionIds.value -= executionId
                sendEffect(DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_delete)))
            }
    }

    /** `viewModelScope` is already cancelled here, so a still-pending delete is committed on a detached scope. */
    override fun onCleared() {
        pendingDeleteId?.let { id ->
            pendingDeleteId = null
            CoroutineScope(SupervisorJob() + ioDispatcher).launch {
                dataBrowserRepository.deleteRecord(id)
                    .onFailure { e -> Timber.e(e, "Failed to delete record $id on clear") }
            }
        }
        super.onCleared()
    }

    private fun onBulkDeleteClick() {
        viewModelScope.launch {
            commitPendingNow()
            dataBrowserRepository.previewDelete(uiState.value.filter)
                .onSuccess { ids ->
                    previewedDeleteIds = ids
                    setState { copy(pendingDeleteCount = ids.size) }
                }
                .onFailure { e ->
                    Timber.e(e, "Failed to preview bulk delete")
                    sendEffect(DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_preview_delete)))
                }
        }
    }

    /**
     * Deletes exactly [previewedDeleteIds] - the set resolved by the most recent
     * [onBulkDeleteClick] - never re-resolving the filter, per the data-deletion spec.
     */
    private fun onConfirmBulkDelete() {
        val ids = previewedDeleteIds
        viewModelScope.launch {
            setState { copy(pendingDeleteCount = null) }
            dataBrowserRepository.deleteRecords(ids)
                .onSuccess { count ->
                    previewedDeleteIds = emptyList()
                    sendEffect(DataBrowserEffect.ShowBulkDeleted(count))
                }
                .onFailure { e ->
                    Timber.e(e, "Failed to bulk delete data browser records")
                    sendEffect(DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_delete_entries)))
                }
        }
    }

    private fun onCancelBulkDelete() {
        previewedDeleteIds = emptyList()
        setState { copy(pendingDeleteCount = null) }
    }
}

/** The route's per-visit arguments: an optional rule pre-filter and an optional date lower bound. */
data class DataBrowserVisitArgs(val ruleId: String? = null, val since: Long? = null)

/** How long a swiped-away row can be restored with Undo before the delete becomes final. */
const val UNDO_WINDOW_MS = 5_000L

// File-scoped so the constructor's super-call argument can reach them.
private const val KEY_RULE_ID = "data_browser_rule_id"
private const val KEY_SINCE = "data_browser_since"
private const val KEY_VIEW_MODE = "data_browser_view_mode"
private const val KEY_SUMMARY_EXPANDED = "data_browser_summary_expanded"

/** The saved layout (survives process death); cards when nothing valid is saved. */
private fun SavedStateHandle.resolveViewMode(): DataViewMode = get<String>(KEY_VIEW_MODE)
    ?.let { saved -> DataViewMode.entries.firstOrNull { it.name == saved } }
    ?: DataViewMode.CARDS

/** Seeds the route's rule only on first creation; afterwards the saved value (possibly removed) wins. */
private fun SavedStateHandle.resolveRuleId(initialRuleId: String?): String? {
    if (!contains(KEY_RULE_ID)) set(KEY_RULE_ID, initialRuleId)
    return get(KEY_RULE_ID)
}

/** Same first-creation-only seeding as [resolveRuleId], for the route's date lower bound. */
private fun SavedStateHandle.resolveSince(initialSince: Long?): Long? {
    if (!contains(KEY_SINCE)) set(KEY_SINCE, initialSince)
    return get(KEY_SINCE)
}
