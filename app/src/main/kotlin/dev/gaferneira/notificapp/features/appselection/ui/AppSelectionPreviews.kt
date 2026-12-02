package dev.gaferneira.notificapp.features.appselection.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.AppCategoryKey
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.AppFilter
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiState
import kotlinx.collections.immutable.persistentListOf

private val sampleApps = persistentListOf(
    AppInfo("com.google.android.gm", "Gmail", AppCategoryKey.EMAIL),
    AppInfo("com.whatsapp", "WhatsApp", AppCategoryKey.MESSAGING),
    AppInfo("com.revolut.revolut", "Revolut", AppCategoryKey.FINANCIAL),
    AppInfo("com.amazon.mShop.android.shopping", "Amazon", AppCategoryKey.SHOPPING),
    AppInfo("com.microsoft.office.outlook", "Outlook with a very long application name that cannot fit", AppCategoryKey.EMAIL),
    AppInfo("com.uber", "Uber", null),
)

private fun loadedState(isInitialSetup: Boolean, selected: Set<String> = setOf("com.google.android.gm")) = UiState(
    availableApps = sampleApps,
    selectedPackageNames = selected,
    isLoading = false,
    isInitialSetup = isInitialSetup,
)

@Composable
private fun ScreenPreviewContent(uiState: UiState) {
    NotificappTheme {
        AppSelectionScreenContent(uiState = uiState, onEvent = {})
    }
}

/** The filters and body of a state under the header, as the screen shows them. */
@Composable
private fun StatePreviewContent(uiState: UiState, state: @Composable () -> Unit) {
    NotificappTheme {
        Column(modifier = Modifier.fillMaxSize().padding(NotificappTheme.tokens.spacing.gutter)) {
            AppSelectionFilters(uiState = uiState, onEvent = {})
            state()
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun AppSelectionInitialSetupPreview() = ScreenPreviewContent(loadedState(isInitialSetup = true))

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun AppSelectionFromSettingsPreview() = ScreenPreviewContent(loadedState(isInitialSetup = false, selected = sampleApps.map { it.packageName }.take(3).toSet()))

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppSelectionNothingSelectedPreview() = ScreenPreviewContent(loadedState(isInitialSetup = true, selected = emptySet()))

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppSelectionCategoryFilterPreview() = ScreenPreviewContent(
    loadedState(isInitialSetup = false).copy(filter = AppFilter.Category(AppCategoryKey.EMAIL)),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun AppSelectionLoadingPreview() = StatePreviewContent(UiState(isInitialSetup = false)) { AppSelectionLoading() }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun AppSelectionErrorPreview() = StatePreviewContent(UiState(isInitialSetup = false)) {
    AppSelectionError(message = UiText.StringResource(R.string.app_selection_error_load, arrayOf("boom")).asString(), onRetry = {})
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppSelectionNoResultsPreview() = ScreenPreviewContent(loadedState(isInitialSetup = false).copy(searchQuery = "zzz"))
