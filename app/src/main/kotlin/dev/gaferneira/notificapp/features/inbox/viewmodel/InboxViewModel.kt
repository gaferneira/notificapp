package dev.gaferneira.notificapp.features.inbox.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.core.ui.mvi.MviViewModel
import dev.gaferneira.notificapp.domain.NotificationListenerStatusProvider
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter
import dev.gaferneira.notificapp.domain.repository.NotificationRepository
import dev.gaferneira.notificapp.domain.repository.SelectedAppRepository
import dev.gaferneira.notificapp.domain.repository.UserPreferencesRepository
import dev.gaferneira.notificapp.features.inbox.contract.InboxConfirmation
import dev.gaferneira.notificapp.features.inbox.contract.InboxEffect
import dev.gaferneira.notificapp.features.inbox.contract.InboxEvent
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilter
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.features.inbox.contract.InboxUiState
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem
import dev.gaferneira.notificapp.features.inbox.contract.SelectedNotification
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * ViewModel for the Inbox Screen with Pagination.
 *
 * Implements MVI pattern per ADR 001:
 * - StateFlow for UI state (filter configuration)
 * - Separate Flow<PagingData<InboxListItem>> for paginated content with headers
 * - Channel for effects
 * - Centralized event handling via onEvent()
 *
 * Pagination Strategy:
 * - App, status and date-window filters are applied at the database level (SQL WHERE clauses)
 * - Search query filtering is applied in-memory via PagingData.filter operator
 * - Pager is recreated when filters change via flatMapLatest
 * - cachedIn(viewModelScope) preserves data across configuration changes
 * - Day headers are inserted via PagingData.insertSeparators() when the calendar day changes
 * - Same-app runs are folded at render time (see presentRow): the paged stream stays one item per notification
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList") // Hilt-injected collaborators
@HiltViewModel(assistedFactory = InboxViewModel.Factory::class)
class InboxViewModel @AssistedInject constructor(
    @Assisted visitArgs: InboxVisitArgs,
    private val savedStateHandle: SavedStateHandle,
    private val listenerStatus: NotificationListenerStatusProvider,
    private val notificationRepository: NotificationRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val selectedAppRepository: SelectedAppRepository,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : MviViewModel<InboxUiState, InboxEvent, InboxEffect>(
    InboxUiState(
        filter = (savedStateHandle.resolveStatusOverride(visitArgs.initialStatus)?.let { InboxFilter(status = it) } ?: InboxFilter())
            .copy(since = savedStateHandle.resolveSince(visitArgs.since), selectedApps = savedStateHandle.resolveApps(visitArgs.app)),
        expandedRuns = savedStateHandle.get<ArrayList<String>>(KEY_EXPANDED_RUNS).orEmpty().toSet(),
    ),
) {

    @AssistedFactory
    interface Factory {
        /** [visitArgs] carries the route's per-visit status override and date window. */
        fun create(visitArgs: InboxVisitArgs): InboxViewModel
    }

    /**
     * The paginated notification stream with day headers.
     * Recreated whenever filters change via flatMapLatest.
     */
    val notifications: Flow<PagingData<InboxListItem>> =
        uiState
            .map { PagingKey(it.searchQuery, it.filter.selectedApps.sorted(), it.filter.status, it.filter.since) }
            .distinctUntilChanged()
            .flatMapLatest { key ->
                val isProcessed = key.status.toIsProcessed()

                // Use search query if provided, otherwise use filtered paged
                val pagingFlow = if (key.searchQuery.isBlank()) {
                    notificationRepository.observeNotificationsPaged(
                        packageNames = key.selectedApps,
                        isProcessed = isProcessed,
                        since = key.since,
                    )
                } else {
                    notificationRepository.searchNotificationsPaged(
                        query = key.searchQuery,
                        packageNames = key.selectedApps,
                        isProcessed = isProcessed,
                        since = key.since,
                    )
                }

                // Map domain model to UI model and insert day headers
                pagingFlow.map { pagingData ->
                    pagingData
                        .map { it.toNotificationItem() }
                        .map { InboxListItem.NotificationRow(it) }
                        .insertSeparators { before, after -> dayHeaderBetween(before, after) }
                }
            }
            .cachedIn(viewModelScope)

    /**
     * Per-visit status from the route (e.g. Home's "Rules fired" tile). While set it replaces the
     * saved filter in the state but is never persisted; the first filter edit drops it. Kept in
     * [SavedStateHandle] so process death doesn't re-apply the route's status over the user's edits.
     */
    private var initialStatusOverride: NotificationStatusFilter?
        get() = savedStateHandle[KEY_STATUS_OVERRIDE]
        set(value) {
            savedStateHandle[KEY_STATUS_OVERRIDE] = value
        }

    /**
     * Per-visit date window from the route (e.g. Home's "Last 7 days" tiles). Unlike the status
     * override it survives filter edits until the user removes it (chip or clear), and it is never
     * persisted with the saved filter. Kept in [SavedStateHandle] so a removal survives process death.
     */
    private var since: Long?
        get() = savedStateHandle[KEY_SINCE]
        set(value) {
            savedStateHandle[KEY_SINCE] = value
        }

    /**
     * Per-visit app from the route (e.g. Insights' top apps). Like [initialStatusOverride] it replaces
     * the saved app selection in the state without being persisted, and the first filter edit drops it.
     */
    private var initialAppOverride: String?
        get() = savedStateHandle[KEY_APP_OVERRIDE]
        set(value) {
            savedStateHandle[KEY_APP_OVERRIDE] = value
        }

    init {
        loadSavedFilters()
        loadAppNames()
        checkNotificationListenerStatus()
    }

    /**
     * Load saved filter preferences from the repository.
     */
    private fun loadSavedFilters() {
        viewModelScope.launch {
            userPreferencesRepository.observeInboxFilters()
                .collect { filters ->
                    val override = initialStatusOverride
                    val saved = override?.let { InboxFilter(status = it) } ?: filters.toInboxFilter()
                    val base = initialAppOverride?.let { saved.copy(selectedApps = setOf(it)) } ?: saved
                    setState { copy(filter = base.copy(since = since)) }
                }
        }
    }

    /** Display names for the active-filter chips. */
    private fun loadAppNames() {
        viewModelScope.launch {
            notificationRepository.observeAppsWithNotifications()
                .collect { apps -> setState { copy(appNames = apps.associate { it.packageName to it.name }) } }
        }
    }

    override fun onEvent(event: InboxEvent) {
        when (event) {
            is InboxEvent.OnSearchQueryChange -> updateSearchQuery(event.query)
            is InboxEvent.OnFilterChange -> saveFilter(event.filter)
            is InboxEvent.OnRemoveFilter -> saveFilter(uiState.value.filter.without(event.chip))
            InboxEvent.OnClearFilters -> {
                updateSearchQuery("")
                saveFilter(InboxFilter())
            }
            is InboxEvent.OnRunToggled -> toggleRun(event.anchorId)
            is InboxEvent.OnNotificationClick -> onNotificationClick(event.notification)
            is InboxEvent.OnResume -> checkNotificationListenerStatus()
            else -> onSelectionEvent(event)
        }
    }

    private fun onSelectionEvent(event: InboxEvent) {
        when (event) {
            is InboxEvent.OnNotificationLongClick -> toggleSelection(event.notification)
            is InboxEvent.OnRunSelectionToggled -> toggleRunSelection(event.notifications)
            is InboxEvent.OnSelectAllClicked -> selectAll(event.loaded)
            InboxEvent.OnSelectionCleared -> clearSelection()
            InboxEvent.OnDeleteSelectedClicked -> confirm(InboxConfirmation.DeleteSelected)
            InboxEvent.OnShowOnlySelectedAppClicked -> showOnlySelectedApp()
            InboxEvent.OnStopMonitoringClicked -> uiState.value.singleSelectedApp?.let { confirm(InboxConfirmation.StopMonitoring(it)) }
            InboxEvent.OnConfirmationAccepted -> acceptConfirmation()
            InboxEvent.OnConfirmationDismissed -> setState { copy(pendingConfirmation = null) }
            else -> Unit
        }
    }

    private fun checkNotificationListenerStatus() {
        viewModelScope.launch(ioDispatcher) {
            try {
                val isListenerActive = listenerStatus.isEnabled()
                setState { copy(isNotificationListenerActive = isListenerActive) }
            } catch (e: SecurityException) {
                Timber.e(e, "Failed to check notification listener status")
            }
        }
    }

    private fun updateSearchQuery(query: String) {
        // A selection made under another search/filter could hide selected rows, so it ends here.
        setState { copy(searchQuery = query, selection = emptyMap(), pendingConfirmation = null) }
    }

    /**
     * Persists [filter] (without its per-visit [InboxFilter.since], which only lives in
     * [SavedStateHandle]); the saved-filters collector in [loadSavedFilters] feeds it back to the state.
     */
    private fun saveFilter(filter: InboxFilter) {
        setState { copy(selection = emptyMap(), pendingConfirmation = null) }
        if (filter.since != since) {
            // The window isn't persisted, so a change wouldn't re-emit through the collector.
            since = filter.since
            setState { copy(filter = this.filter.copy(since = filter.since)) }
        }
        if (initialStatusOverride != null || initialAppOverride != null) {
            // Leaving the per-visit overrides: show the edit now, since persisting a value equal to
            // the saved one wouldn't re-emit through the saved-filters collector.
            initialStatusOverride = null
            initialAppOverride = null
            setState { copy(filter = filter) }
        }
        viewModelScope.launch {
            userPreferencesRepository.setInboxFilters(filter.toSettings())
                .onFailure { e ->
                    Timber.e(e, "Failed to save inbox filters")
                }
        }
    }

    private fun toggleRun(anchorId: String) {
        val expanded = uiState.value.expandedRuns.let { if (anchorId in it) it - anchorId else it + anchorId }
        savedStateHandle[KEY_EXPANDED_RUNS] = ArrayList(expanded)
        setState { copy(expandedRuns = expanded) }
    }

    private fun onNotificationClick(notification: NotificationItem) {
        // While selecting, a tap toggles the row instead of opening it.
        if (uiState.value.isSelecting) {
            toggleSelection(notification)
        } else {
            sendEffect(InboxEffect.NavigateToNotificationDetail(notification.id))
        }
    }

    private fun NotificationItem.toSelected() = SelectedNotification(appPackageName, appName)

    /** Toggles [notification] in the selection, starting multi-select if needed; emptying it ends the mode. */
    private fun toggleSelection(notification: NotificationItem) {
        setState {
            val selected = if (notification.id in selection) selection - notification.id else selection + (notification.id to notification.toSelected())
            copy(selection = selected, pendingConfirmation = null)
        }
    }

    /** Selects all of a run's rows, or deselects them when every one is already selected. */
    private fun toggleRunSelection(notifications: List<NotificationItem>) {
        if (notifications.isEmpty()) return
        setState {
            val allSelected = notifications.all { it.id in selection }
            val selected = if (allSelected) {
                selection - notifications.map { it.id }.toSet()
            } else {
                selection + notifications.associate { it.id to it.toSelected() }
            }
            copy(selection = selected, pendingConfirmation = null)
        }
    }

    /**
     * Selects every notification loaded in the list (paging: the rest of a long history is not in
     * memory), so "select all" means "all currently listed", like the Rules screen's.
     */
    private fun selectAll(loaded: List<NotificationItem>) {
        if (loaded.isEmpty()) return
        setState { copy(selection = loaded.associate { it.id to it.toSelected() }) }
    }

    private fun clearSelection() {
        setState { copy(selection = emptyMap(), pendingConfirmation = null) }
    }

    private fun confirm(confirmation: InboxConfirmation) {
        if (!uiState.value.isSelecting) return
        setState { copy(pendingConfirmation = confirmation) }
    }

    private fun acceptConfirmation() {
        val confirmation = uiState.value.pendingConfirmation ?: return
        setState { copy(pendingConfirmation = null) }
        when (confirmation) {
            InboxConfirmation.DeleteSelected -> deleteSelected()
            is InboxConfirmation.StopMonitoring -> stopMonitoring(confirmation)
        }
    }

    private fun deleteSelected() {
        val ids = uiState.value.selection.keys.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            notificationRepository.deleteNotifications(ids)
                .onSuccess {
                    clearSelection()
                    sendEffect(InboxEffect.ShowMessage(UiText.PluralResource(R.plurals.inbox_bulk_deleted, ids.size, arrayOf(ids.size))))
                }
                .onFailure { e ->
                    Timber.e(e, "Failed to delete ${ids.size} notifications")
                    sendEffect(InboxEffect.ShowMessage(UiText.StringResource(R.string.inbox_error_bulk_delete)))
                }
        }
    }

    private fun showOnlySelectedApp() {
        val app = uiState.value.singleSelectedApp ?: return
        saveFilter(uiState.value.filter.copy(selectedApps = setOf(app.packageName)))
    }

    private fun stopMonitoring(confirmation: InboxConfirmation.StopMonitoring) {
        val app = confirmation.app
        viewModelScope.launch {
            selectedAppRepository.removeApp(app.packageName)
                .onSuccess {
                    clearSelection()
                    sendEffect(InboxEffect.ShowMessage(UiText.StringResource(R.string.notification_detail_monitoring_stopped, arrayOf(app.appName))))
                }
                .onFailure { e ->
                    Timber.e(e, "Failed to stop monitoring ${app.packageName}")
                    sendEffect(InboxEffect.ShowMessage(UiText.StringResource(R.string.notification_detail_message_monitoring_failed)))
                }
        }
    }
}

/**
 * Per-visit route arguments for the Inbox (never persisted).
 *
 * @property initialStatus Status override for this visit; null keeps the saved filter
 * @property since Date window for this visit (epoch millis, inclusive); null = no bound
 * @property app Package name replacing the saved app selection for this visit; null keeps it
 */
data class InboxVisitArgs(
    val initialStatus: NotificationStatusFilter? = null,
    val since: Long? = null,
    val app: String? = null,
)

// File-scoped so the constructor's super-call argument (resolveStatusOverride) can reach it.
private const val KEY_STATUS_OVERRIDE = "inbox_status_override"
private const val KEY_SINCE = "inbox_since"
private const val KEY_APP_OVERRIDE = "inbox_app_override"
private const val KEY_EXPANDED_RUNS = "inbox_expanded_runs"

/** What the paging query depends on; a change recreates the Pager. */
private data class PagingKey(
    val searchQuery: String,
    val selectedApps: List<String>,
    val status: NotificationStatusFilter,
    val since: Long?,
)

/**
 * Seeds the override from the route on first creation only; once the key exists (including a
 * null left by a filter edit) the saved value wins, so a restored ViewModel keeps the user's choice.
 */
private fun SavedStateHandle.resolveStatusOverride(initialStatus: NotificationStatusFilter?): NotificationStatusFilter? {
    if (!contains(KEY_STATUS_OVERRIDE)) set(KEY_STATUS_OVERRIDE, initialStatus)
    return get(KEY_STATUS_OVERRIDE)
}

/** Same first-creation-only seeding as [resolveStatusOverride], for the per-visit date window. */
private fun SavedStateHandle.resolveSince(initialSince: Long?): Long? {
    if (!contains(KEY_SINCE)) set(KEY_SINCE, initialSince)
    return get(KEY_SINCE)
}

/** Same first-creation-only seeding as [resolveStatusOverride], for the per-visit app. Returns the seeded selection. */
private fun SavedStateHandle.resolveApps(initialApp: String?): Set<String> {
    if (!contains(KEY_APP_OVERRIDE)) set(KEY_APP_OVERRIDE, initialApp)
    return get<String?>(KEY_APP_OVERRIDE)?.let { setOf(it) } ?: emptySet()
}
