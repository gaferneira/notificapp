package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserUiState

/** Between the filters and the list: the summary card and its customize sheet. */
@Composable
internal fun DataBrowserSummary(uiState: DataBrowserUiState, onEvent: (DataBrowserEvent) -> Unit) {
    var showCustomize by rememberSaveable { mutableStateOf(false) }
    if (uiState.hasSummaryData) {
        DataSummaryPanel(
            totals = uiState.totals,
            topValues = uiState.topValues,
            metrics = uiState.summaryMetrics,
            expanded = uiState.summaryExpanded,
            onToggleExpanded = { onEvent(DataBrowserEvent.OnToggleSummaryExpanded) },
            onCustomize = { showCustomize = true },
        )
    }
    if (showCustomize) {
        DataSummaryCustomizeSheet(
            metrics = uiState.summaryMetrics,
            fieldOptions = uiState.summaryFieldOptions,
            onToggleMetric = { onEvent(DataBrowserEvent.OnToggleSummaryMetric(it)) },
            onToggleField = { onEvent(DataBrowserEvent.OnToggleSummaryField(it)) },
            onDismiss = { showCustomize = false },
        )
    }
}
