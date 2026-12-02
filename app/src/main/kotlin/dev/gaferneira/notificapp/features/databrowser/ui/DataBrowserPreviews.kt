package dev.gaferneira.notificapp.features.databrowser.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import dev.gaferneira.notificapp.core.designsystem.component.GroupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.domain.model.preferences.DataSummarySettings
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.UiState
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.ValueRangeError
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserUiState
import dev.gaferneira.notificapp.features.databrowser.contract.DataViewMode
import dev.gaferneira.notificapp.features.databrowser.contract.FilterOption
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryFieldOption
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

// region Preview data

private const val PREVIEW_NOW = 1_772_460_000_000L
private const val PREVIEW_DAY_MS = 86_400_000L

internal fun previewRecord(index: Int = 0, daysAgo: Int = 0) = DataRecord(
    executionId = "e$index",
    notificationId = "n$index",
    ruleName = "ICA Purchase",
    packageName = "com.ica",
    appName = "ICA",
    createdAt = PREVIEW_NOW - daysAgo * PREVIEW_DAY_MS - index * PREVIEW_HOUR_MS,
    fields = listOf(
        DataRecordField("v1$index", "Merchant", RuleField.FieldType.STRING, "ICA Maxi", null, null),
        DataRecordField("v2$index", "Amount", RuleField.FieldType.CURRENCY, "249.90 kr", 249.9, null, "SEK"),
        DataRecordField("v3$index", "Date", RuleField.FieldType.DATE, null, null, LocalDate.of(2026, 10, 30)),
    ),
)

private const val PREVIEW_HOUR_MS = 3_600_000L

private val previewRecords = listOf(
    previewRecord(index = 0, daysAgo = 0),
    previewRecord(index = 1, daysAgo = 0),
    previewRecord(index = 2, daysAgo = 1),
)

private val previewColumns = persistentListOf("Merchant", "Amount", "Date")

@Composable
private fun previewPaging(): LazyPagingItems<DataRecord> = flowOf(PagingData.from(previewRecords)).collectAsLazyPagingItems()

internal val previewTotals = listOf(
    DataTotal("Amount", RuleField.FieldType.CURRENCY, "SEK", sum = 1240.5, count = 18, min = 12.0, max = 410.0, latest = 89.9),
    DataTotal("Amount", RuleField.FieldType.CURRENCY, "EUR", sum = 80.0, count = 1, min = 80.0, max = 80.0, latest = 80.0),
    DataTotal("Distance", RuleField.FieldType.NUMBER, "km", sum = 42.195, count = 3, min = 10.0, max = 21.1, latest = 11.095),
)

internal val previewTopValues = listOf(
    DataTopValue("Merchant", "ICA", 9),
    DataTopValue("Merchant", "Coop", 5),
    DataTopValue("Merchant", "Lidl", 3),
)

private val previewMetrics = DataSummarySettings.DEFAULT_METRICS + setOf(DataSummaryMetric.MAX, DataSummaryMetric.TOP_VALUES)

private val previewFieldOptions = listOf(
    SummaryFieldOption("Merchant", RuleField.FieldType.STRING, selected = true),
    SummaryFieldOption("Amount", RuleField.FieldType.CURRENCY, selected = true),
    SummaryFieldOption("Distance", RuleField.FieldType.NUMBER, selected = false),
)

// endregion

// region Summary previews

@Composable
private fun SummaryPreview(
    totals: List<DataTotal> = previewTotals,
    metrics: Set<DataSummaryMetric> = previewMetrics,
    expanded: Boolean = false,
) {
    Column(modifier = Modifier.padding(NotificappTheme.tokens.spacing.gutter)) {
        DataSummaryPanel(
            totals = totals,
            topValues = previewTopValues,
            metrics = metrics,
            expanded = expanded,
            onToggleExpanded = {},
            onCustomize = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DataSummaryTwoCurrenciesPreview() {
    NotificappTheme(darkTheme = false) { SummaryPreview(totals = previewTotals.take(2), metrics = DataSummarySettings.DEFAULT_METRICS) }
}

@Preview(showBackground = true)
@Composable
private fun DataSummaryScrollingTilesPreview() {
    NotificappTheme(darkTheme = false) { SummaryPreview() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DataSummaryExpandedDarkPreview() {
    NotificappTheme(darkTheme = true) { SummaryPreview(expanded = true) }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun DataSummaryExpandedLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) { SummaryPreview(expanded = true) }
}

@Preview(showBackground = true)
@Composable
private fun DataSummaryEmptyPreview() {
    NotificappTheme(darkTheme = false) { SummaryPreview(totals = emptyList(), metrics = setOf(DataSummaryMetric.SUM)) }
}

@Preview(showBackground = true)
@Composable
private fun DataSummaryCustomizePreview() {
    NotificappTheme(darkTheme = false) {
        DataSummaryCustomizeContent(
            metrics = DataSummarySettings.DEFAULT_METRICS,
            fieldOptions = previewFieldOptions,
            onToggleMetric = {},
            onToggleField = {},
            onDone = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun DataSummaryCustomizeLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) {
        DataSummaryCustomizeContent(
            metrics = setOf(DataSummaryMetric.SUM),
            fieldOptions = emptyList(),
            onToggleMetric = {},
            onToggleField = {},
            onDone = {},
        )
    }
}

// endregion

// region Previews

@Composable
private fun ScreenPreview(uiState: DataBrowserUiState) {
    DataBrowserScreenContent(
        uiState = uiState,
        records = previewPaging(),
        onEvent = {},
        navigateTo = { _, _ -> },
        navigateBack = {},
    )
}

private val previewRuleOptions = persistentListOf(FilterOption("r1", "ICA Purchase"), FilterOption("r2", "Bank transfer"))

private val previewState = DataBrowserUiState(
    ruleOptions = previewRuleOptions,
    quickRules = previewRuleOptions,
    totals = previewTotals.take(2).toImmutableList(),
    hasSummaryData = true,
)

@Preview(showBackground = true)
@Composable
private fun DataBrowserScreenPreview() {
    NotificappTheme(darkTheme = false) { ScreenPreview(previewState) }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 1.3f)
@Composable
private fun DataBrowserScreenFilteredDarkPreview() {
    NotificappTheme(darkTheme = true) {
        ScreenPreview(
            previewState.copy(
                filter = DataBrowserFilter(
                    ruleIds = listOf("r1", "gone"),
                    packageNames = listOf("com.ica"),
                    fieldTypes = listOf(RuleField.FieldType.CURRENCY),
                    dateFrom = 1_772_323_200_000L,
                    valueMin = 100.0,
                ),
                appOptions = persistentListOf(FilterOption("com.ica", "ICA")),
            ),
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 1.3f)
@Composable
private fun DataBrowserScreenTableDarkPreview() {
    NotificappTheme(darkTheme = true) {
        ScreenPreview(
            previewState.copy(
                filter = DataBrowserFilter(ruleIds = listOf("r1")),
                viewMode = DataViewMode.TABLE,
                tableColumns = previewColumns,
                totals = previewTotals.toImmutableList(),
                topValues = previewTopValues.toImmutableList(),
                summaryExpanded = true,
            ),
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun DataRecordRowLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) {
        Column(modifier = Modifier.padding(NotificappTheme.tokens.spacing.gutter)) {
            DataRecordRow(record = previewRecord(), position = GroupedRowPosition.Single, onClick = {})
        }
    }
}

@Preview(showBackground = true, heightDp = 360)
@Composable
private fun DataRecordTablePreview() {
    NotificappTheme(darkTheme = false) {
        DataRecordTable(records = previewPaging(), baseColumns = previewColumns, onRecordClick = {})
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 1.5f, heightDp = 360)
@Composable
private fun DataRecordTableLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) {
        DataRecordTable(records = previewPaging(), baseColumns = previewColumns, onRecordClick = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun DataLoadingStatePreview() {
    NotificappTheme(darkTheme = false) { DataLoadingState() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun DataListErrorDarkPreview() {
    NotificappTheme(darkTheme = true) { DataListError(onRetry = {}) }
}

@Preview(showBackground = true)
@Composable
private fun NoDataStatePreview() {
    NotificappTheme(darkTheme = false) { NoDataState(onGoToRules = {}) }
}

@Preview(showBackground = true)
@Composable
private fun BulkDeleteConfirmDialogPreview() {
    NotificappTheme(darkTheme = false) {
        BulkDeleteConfirmDialog(count = 12, isFiltered = false, deletesUnmatchedFields = false, onConfirm = {}, onDismiss = {})
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BulkDeleteConfirmDialogValueFilterPreviewDark() {
    NotificappTheme(darkTheme = true) {
        BulkDeleteConfirmDialog(count = 12, isFiltered = true, deletesUnmatchedFields = true, onConfirm = {}, onDismiss = {})
    }
}

// endregion

// region Filter sheet previews

private val previewFilterRules = listOf(FilterOption("r1", "ICA Purchase"), FilterOption("r2", "Bank transfer"))
private val previewFilterApps = listOf(FilterOption("com.ica", "ICA"), FilterOption("com.bank", "Bank"))

@Preview(showBackground = true)
@Composable
private fun DataBrowserFilterSheetPreview() {
    NotificappTheme {
        DataBrowserFilterSheetContent(
            uiState = UiState(
                draft = DataBrowserFilter(
                    ruleIds = listOf("r1"),
                    packageNames = listOf("com.ica"),
                    fieldTypes = listOf(RuleField.FieldType.CURRENCY),
                    dateFrom = 1_772_323_200_000L,
                    dateTo = 1_772_582_399_999L,
                    valueMin = 100.0,
                ),
                matchCount = 12,
                valueMinInput = "100",
            ),
            ruleOptions = previewFilterRules,
            appOptions = previewFilterApps,
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f, heightDp = 640)
@Composable
private fun DataBrowserFilterSheetLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) {
        DataBrowserFilterSheetContent(
            uiState = UiState(valueMinInput = "500", valueMaxInput = "50", rangeError = ValueRangeError.MIN_ABOVE_MAX),
            ruleOptions = previewFilterRules,
            appOptions = previewFilterApps,
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "No extracting rules")
@Composable
private fun DataBrowserFilterSheetEmptyPreview() {
    NotificappTheme {
        DataBrowserFilterSheetContent(uiState = UiState(), ruleOptions = emptyList(), appOptions = emptyList(), onEvent = {})
    }
}

// endregion
