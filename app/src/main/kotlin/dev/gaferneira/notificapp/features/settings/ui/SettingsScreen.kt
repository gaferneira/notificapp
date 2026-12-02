package dev.gaferneira.notificapp.features.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.BuildConfig
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.navigation.AppDestinations
import dev.gaferneira.notificapp.core.ui.navigation.MainBottomNav
import dev.gaferneira.notificapp.core.ui.navigation.NavOptions
import dev.gaferneira.notificapp.core.ui.navigation.Routes
import dev.gaferneira.notificapp.core.ui.navigation.Screen
import dev.gaferneira.notificapp.core.ui.utils.OnResumeEffect
import dev.gaferneira.notificapp.features.settings.contract.SettingsContract.UiEffect
import dev.gaferneira.notificapp.features.settings.contract.SettingsContract.UiEvent
import dev.gaferneira.notificapp.features.settings.contract.SettingsContract.UiState
import dev.gaferneira.notificapp.features.settings.viewmodel.SettingsViewModel
import dev.gaferneira.notificapp.util.openBatteryOptimizationSettings
import dev.gaferneira.notificapp.util.openNotificationListenerSettings

/**
 * Settings hub (bottom-nav tab): monitoring status, General preferences and links to the Data &
 * storage, Webhooks and About screens.
 *
 * @param navigateTo Navigation callback that accepts a route and optional NavOptions
 * @param viewModel ViewModel for state management
 */
@Composable
fun SettingsScreen(
    navigateTo: (Screen, NavOptions?) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is UiEffect.NavigateToAppSelection -> navigateTo(Routes.appSelection(isInitialSetup = false), null)
            is UiEffect.NavigateToWebhookList -> navigateTo(Routes.webhookList(), null)
            is UiEffect.NavigateToDataStorage -> navigateTo(Routes.dataStorage(), null)
            is UiEffect.NavigateToAbout -> navigateTo(Routes.about(), null)
            is UiEffect.OpenBatteryOptimizationSettings -> openBatteryOptimizationSettings(context)
            is UiEffect.ShowError -> snackbarHostState.showSnackbar(effect.message)
            // Raised only by the sub-screens' own ViewModel instances.
            is UiEffect.NavigateToBackup,
            is UiEffect.NavigateToLicenses,
            is UiEffect.ShareCrashReport,
            is UiEffect.DataCleared,
            is UiEffect.ClearDataFailed,
            -> Unit
        }
    }

    // Re-check listener status when returning to Settings (e.g. from system settings)
    OnResumeEffect { viewModel.onEvent(UiEvent.OnResume) }

    SettingsScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        navigateTo = navigateTo,
        snackbarHostState = snackbarHostState,
        onOpenNotificationAccess = { openNotificationListenerSettings(context) },
    )
}

@Composable
internal fun SettingsScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    navigateTo: (Screen, NavOptions?) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onOpenNotificationAccess: () -> Unit = {},
    versionName: String = BuildConfig.VERSION_NAME,
) {
    val spacing = NotificappTheme.tokens.spacing
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { SettingsHubTopBar() },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            MainBottomNav(
                selectedDestination = AppDestinations.SETTINGS,
                navigateTo = navigateTo,
            )
        },
    ) { innerPadding ->
        // Scrollable only as a fallback: at the default font scale the hub fits without scrolling.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.sm),
        ) {
            when {
                uiState.isLoading -> SettingsLoadingState()
                uiState.error != null -> SettingsErrorState(onRetry = { onEvent(UiEvent.OnRefresh) })
                else -> SettingsHub(
                    uiState = uiState,
                    versionName = versionName,
                    onEvent = onEvent,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                )
            }
        }
    }
}
