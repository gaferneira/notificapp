package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.navigation.NavOptions
import dev.gaferneira.notificapp.core.ui.navigation.Screen
import dev.gaferneira.notificapp.core.ui.navigation.navOptions
import dev.gaferneira.notificapp.core.ui.utils.LocalIoDispatcher
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEffect
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserUiState
import dev.gaferneira.notificapp.features.databrowser.contract.activeFilterCount
import dev.gaferneira.notificapp.features.databrowser.contract.hasValueLevelFilter
import dev.gaferneira.notificapp.features.databrowser.contract.isNarrowed
import dev.gaferneira.notificapp.features.databrowser.contract.isTableMode
import dev.gaferneira.notificapp.features.databrowser.contract.supportsTable
import dev.gaferneira.notificapp.features.databrowser.viewmodel.DataBrowserViewModel
import dev.gaferneira.notificapp.features.databrowser.viewmodel.DataBrowserVisitArgs
import kotlinx.coroutines.launch

/**
 * Data Browser Screen: a pushed drill-down (no bottom nav) with paginated browse/filter/search of
 * extracted rule data, CSV/JSON export via the share sheet, swipe-to-delete with Undo, and a bulk
 * delete (overflow menu) behind a mandatory confirmation. [initialRuleId] pre-filters to one rule and
 * [initialSince] to data from that instant on (both removable chips).
 */
@Composable
fun DataBrowserScreen(
    navigateTo: (Screen, NavOptions?) -> Unit,
    navigateBack: () -> Unit,
    initialRuleId: String? = null,
    initialSince: Long? = null,
    viewModel: DataBrowserViewModel = hiltViewModel<DataBrowserViewModel, DataBrowserViewModel.Factory> {
        it.create(DataBrowserVisitArgs(initialRuleId, initialSince))
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val records = viewModel.records.collectAsLazyPagingItems()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val ioDispatcher = LocalIoDispatcher.current

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is DataBrowserEffect.ShowError -> snackbarHostState.showSnackbar(effect.message.asString(context))
            is DataBrowserEffect.ShowBulkDeleted -> snackbarHostState.showSnackbar(
                context.resources.getQuantityString(R.plurals.data_bulk_deleted, effect.count, effect.count),
            )
            // Launched so a pending Undo snackbar never blocks the effect collector.
            is DataBrowserEffect.ShowUndoDelete -> coroutineScope.launch {
                showUndoSnackbar(context, snackbarHostState, effect.executionId, viewModel::onEvent)
            }
            is DataBrowserEffect.RequestExportSink -> {
                coroutineScope.launch {
                    val shared = exportAndShare(context, ioDispatcher, viewModel::exportTo, effect.format)
                    if (!shared) snackbarHostState.showSnackbar(resources.getString(R.string.data_error_export))
                }
            }
        }
    }

    DataBrowserScreenContent(
        uiState = uiState,
        records = records,
        onEvent = viewModel::onEvent,
        navigateTo = navigateTo,
        navigateBack = navigateBack,
        snackbarHostState = snackbarHostState,
    )
}

@Composable
internal fun DataBrowserScreenContent(
    uiState: DataBrowserUiState,
    records: LazyPagingItems<DataRecord>,
    onEvent: (DataBrowserEvent) -> Unit,
    navigateTo: (Screen, NavOptions?) -> Unit,
    navigateBack: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val tokens = NotificappTheme.tokens
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            DataBrowserTopBar(
                isExporting = uiState.isExporting,
                activeFilterCount = uiState.filter.activeFilterCount(),
                menu = DataMenuState(
                    sort = uiState.filter.sort,
                    viewMode = uiState.viewMode,
                    supportsTable = uiState.filter.supportsTable(),
                ),
                onBack = navigateBack,
                onFilterClick = { showFilterSheet = true },
                onExport = { onEvent(DataBrowserEvent.OnExportClick(it)) },
                onSort = { onEvent(DataBrowserEvent.OnSortChange(it)) },
                onViewMode = { onEvent(DataBrowserEvent.OnViewModeChange(it)) },
                onBulkDelete = { onEvent(DataBrowserEvent.OnBulkDeleteClick) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = tokens.spacing.gutter),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            DataBrowserHeader(uiState = uiState, onEvent = onEvent)
            DataBrowserSummary(uiState = uiState, onEvent = onEvent)
            DataRecordList(
                records = records,
                filter = uiState.filter,
                tableColumns = if (uiState.isTableMode()) uiState.tableColumns else null,
                // A record whose notification was removed by retention has nowhere to drill down to.
                onRecordClick = { record -> record.notificationId?.let { navigateTo(Screen.NotificationDetails(it), null) } },
                onDeleteRecord = { onEvent(DataBrowserEvent.OnDeleteRecordClick(it)) },
                onClearFilters = { onEvent(DataBrowserEvent.OnClearFilters) },
                onGoToRules = { navigateTo(Screen.Rules, navOptions { clearStack() }) },
            )
        }
    }

    if (showFilterSheet) {
        FilterSheetHost(uiState = uiState, onEvent = onEvent, onClose = { showFilterSheet = false })
    }

    uiState.pendingDeleteCount?.let { count ->
        BulkDeleteConfirmDialog(
            count = count,
            isFiltered = uiState.filter.isNarrowed(),
            deletesUnmatchedFields = uiState.filter.hasValueLevelFilter(),
            onConfirm = { onEvent(DataBrowserEvent.OnConfirmBulkDelete) },
            onDismiss = { onEvent(DataBrowserEvent.OnCancelBulkDelete) },
        )
    }
}

/** Hosts the filter sheet; applying a draft forwards it to the ViewModel and closes the sheet. */
@Composable
private fun FilterSheetHost(uiState: DataBrowserUiState, onEvent: (DataBrowserEvent) -> Unit, onClose: () -> Unit) {
    DataBrowserFilterBottomSheet(
        currentFilter = uiState.filter,
        ruleOptions = uiState.ruleOptions,
        appOptions = uiState.appOptions,
        onFilterApplied = {
            onEvent(DataBrowserEvent.OnFilterChange(it))
            onClose()
        },
        onDismiss = onClose,
    )
}
