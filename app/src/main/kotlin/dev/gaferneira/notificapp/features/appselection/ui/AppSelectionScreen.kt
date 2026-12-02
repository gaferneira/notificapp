package dev.gaferneira.notificapp.features.appselection.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.EmptyStateMessage
import dev.gaferneira.notificapp.core.designsystem.component.FilterEmptyState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.AppFilter
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiEffect
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiEvent
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiState
import dev.gaferneira.notificapp.features.appselection.viewmodel.AppSelectionViewModel

/**
 * App Selection screen for choosing which apps to monitor.
 *
 * Search, quick-filter chips and the installed apps as one grouped list, with a bottom bar holding
 * the selection count and the Continue/Save action.
 *
 * @param isInitialSetup True when reached from onboarding (Continue goes Home); false when opened
 * from Settings or a rule health check (Save/back return to the previous screen)
 * @param modifier Modifier for the screen
 * @param viewModel ViewModel for state management
 */
@Composable
fun AppSelectionScreen(
    isInitialSetup: Boolean,
    modifier: Modifier = Modifier,
    viewModel: AppSelectionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(isInitialSetup) {
        viewModel.onEvent(UiEvent.OnScreenOpened(isInitialSetup))
    }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is UiEffect.ShowError -> snackbarHostState.showSnackbar(effect.message.asString(context))
        }
    }

    // Silently re-sync the installed-app list when returning to this screen (selection is preserved)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onEvent(UiEvent.OnRefresh)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AppSelectionScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@Composable
internal fun AppSelectionScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val tokens = NotificappTheme.tokens
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (uiState.isInitialSetup == false) {
                AppSelectionTopBar(onBackClick = { onEvent(UiEvent.OnBackClicked) })
            }
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = tokens.spacing.gutter),
        ) {
            if (uiState.isInitialSetup == true) {
                InitialSetupHeader()
            }
            AppSelectionFilters(uiState = uiState, onEvent = onEvent)
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            AppSelectionBody(
                uiState = uiState,
                onEvent = onEvent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            AppSelectionBottomBar(uiState = uiState, onEvent = onEvent)
        }
    }
}

/** Switches between the skeleton, the error card, the empty states and the app list. */
@Composable
private fun AppSelectionBody(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    when {
        uiState.isLoading -> AppSelectionLoading(modifier)
        uiState.error != null -> AppSelectionError(
            message = uiState.error.asString(),
            onRetry = { onEvent(UiEvent.OnRefresh) },
            modifier = modifier,
        )
        uiState.filteredApps.isEmpty() -> if (uiState.isFilteredOrSearching) {
            FilterEmptyState(
                onClearFilters = {
                    onEvent(UiEvent.OnSearchQueryChanged(""))
                    onEvent(UiEvent.OnFilterSelected(AppFilter.All))
                },
                modifier = modifier,
            )
        } else {
            EmptyStateMessage(
                title = stringResource(R.string.app_selection_empty),
                message = stringResource(R.string.app_selection_empty_message),
                modifier = modifier,
            )
        }
        else -> AppList(
            apps = uiState.filteredApps,
            selectedPackages = uiState.selectedPackageNames,
            onAppToggled = { packageName, isSelected -> onEvent(UiEvent.OnAppToggled(packageName, isSelected)) },
            modifier = modifier,
        )
    }
}
