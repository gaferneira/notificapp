package dev.gaferneira.notificapp.features.insights.ui

import android.content.res.Configuration
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.ActionBreakdownRow
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.AppActivity
import dev.gaferneira.notificapp.domain.model.AttentionItem
import dev.gaferneira.notificapp.domain.model.FieldTotal
import dev.gaferneira.notificapp.domain.model.InsightsPeriod
import dev.gaferneira.notificapp.domain.model.InsightsSummary
import dev.gaferneira.notificapp.domain.model.OutcomeCounts
import dev.gaferneira.notificapp.domain.model.RuleActivity
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.TrendMetric
import dev.gaferneira.notificapp.domain.model.TrendPoint
import dev.gaferneira.notificapp.domain.model.WebhookDeliveryStatus
import dev.gaferneira.notificapp.domain.model.WebhookHealth
import dev.gaferneira.notificapp.features.insights.contract.ActionBreakdownUiState
import dev.gaferneira.notificapp.features.insights.contract.InsightsBreakdownTab
import dev.gaferneira.notificapp.features.insights.contract.InsightsUiState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate

private val sampleCounts = listOf(3, 5, 2, 8, 4, 0, 1)

private fun sampleTrend(counts: List<Int>) = counts.mapIndexed { i, count ->
    TrendPoint(LocalDate.of(2026, 10, 5).plusDays(i.toLong()).toString(), count)
}.toImmutableList()

private fun sampleBreakdown() = ActionBreakdownUiState(
    type = null,
    isLoading = false,
    rows = persistentListOf(
        ActionBreakdownRow(ActionType.DISMISS_NOTIFICATION, "r1", "ICA Purchase", OutcomeCounts(success = 6, failed = 3)),
        ActionBreakdownRow(ActionType.SAVE_DATA, "r1", "ICA Purchase", OutcomeCounts(success = 12, skipped = 2)),
        ActionBreakdownRow(ActionType.SAVE_DATA, null, "Deleted rule", OutcomeCounts(success = 4)),
    ),
)

private fun sampleSummary() = InsightsSummary(
    period = InsightsPeriod.DAYS_7,
    windowStart = 1_791_158_400_000L, // 2026-10-05, the first trend day
    windowEnd = 1_791_763_200_000L,
    capturedCount = 128,
    handledCount = sampleCounts.sum(),
    actionsRunCount = 42,
    actionsFailedCount = 3,
    valuesExtractedCount = 57,
    trends = persistentMapOf(
        TrendMetric.NOTIFICATIONS to sampleTrend(sampleCounts.map { it * 4 }),
        TrendMetric.HANDLED to sampleTrend(sampleCounts),
        TrendMetric.RULE_RUNS to sampleTrend(sampleCounts.map { it * 2 }),
        TrendMetric.ACTIONS_FAILED to sampleTrend(listOf(0, 1, 0, 2, 0, 0, 0)),
    ),
    fieldTotals = persistentListOf(
        FieldTotal("r1", "ICA Purchase", "f1", "Amount", RuleField.FieldType.CURRENCY, 2340.0, 12, "SEK"),
        FieldTotal("r2", "Gym visits", "f2", "Minutes", RuleField.FieldType.NUMBER, 540.0, 9, "min"),
    ),
    topRules = persistentListOf(
        RuleActivity("r1", "ICA Purchase", 12),
        RuleActivity("r2", "Gym visits", 9),
        RuleActivity("r4", "Bank transfers", 7),
        RuleActivity("r5", "Parking", 4),
        RuleActivity("r6", "Newsletters", 2),
    ),
    attentionItems = persistentListOf(AttentionItem.QuietRule("r3", "Parcel delivered", 12)),
    mutedItems = persistentListOf(),
    actionOutcomes = persistentMapOf(
        ActionType.SAVE_DATA to OutcomeCounts(success = 30, failed = 0, skipped = 2),
        ActionType.DISMISS_NOTIFICATION to OutcomeCounts(success = 9, failed = 3, skipped = 0),
    ),
    webhooks = persistentListOf(
        WebhookHealth("w1", "Budget sheet", WebhookDeliveryStatus.DELIVERED, System.currentTimeMillis() - 3_600_000L, 0),
        WebhookHealth("w2", "Home server", WebhookDeliveryStatus.UNREACHABLE, System.currentTimeMillis() - 86_400_000L, 2),
    ),
    topApps = persistentListOf(
        AppActivity("se.swish", "Swish", 40),
        AppActivity("se.ica", "ICA", 31),
        AppActivity("se.bank", "Bank", 12),
        AppActivity("se.parking", "Parking", 8),
        AppActivity("se.mail", "Mail", 3),
    ),
    hasAnyRules = true,
)

/** A healthy summary: nothing failing, no quiet rules, so the attention row is hidden. */
private fun healthySummary() = sampleSummary().copy(
    actionsFailedCount = 0,
    attentionItems = persistentListOf(),
    mutedItems = persistentListOf(),
    actionOutcomes = persistentMapOf(ActionType.SAVE_DATA to OutcomeCounts(success = 30, skipped = 2)),
    webhooks = persistentListOf(
        WebhookHealth("w1", "Budget sheet", WebhookDeliveryStatus.DELIVERED, System.currentTimeMillis() - 3_600_000L, 0),
    ),
)

private fun nothingYetSummary() = InsightsSummary(
    period = InsightsPeriod.DAYS_7,
    windowStart = 1_791_158_400_000L,
    windowEnd = 1_791_763_200_000L,
    capturedCount = 0,
    handledCount = 0,
    actionsRunCount = 0,
    actionsFailedCount = 0,
    valuesExtractedCount = 0,
    trends = persistentMapOf(),
    fieldTotals = persistentListOf(),
    topRules = persistentListOf(),
    attentionItems = persistentListOf(),
    mutedItems = persistentListOf(),
    actionOutcomes = persistentMapOf(),
    webhooks = persistentListOf(),
    topApps = persistentListOf(),
    hasAnyRules = false,
)

@Composable
private fun InsightsPreviewContent(summary: InsightsSummary, tab: InsightsBreakdownTab = InsightsBreakdownTab.RULES) {
    NotificappTheme {
        InsightsScreenContent(
            uiState = InsightsUiState(
                period = InsightsPeriod.DAYS_7,
                summary = summary,
                isLoading = false,
                selectedBreakdownTab = tab,
            ),
            onEvent = {},
            navigateTo = { _, _ -> },
        )
    }
}

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsWithIssuesPreview() = InsightsPreviewContent(sampleSummary())

@Preview(showBackground = true, heightDp = 760, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InsightsWithIssuesPreviewDark() = InsightsPreviewContent(sampleSummary())

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsNoIssuesPreview() = InsightsPreviewContent(healthySummary(), InsightsBreakdownTab.ACTIONS)

@Preview(showBackground = true, heightDp = 760, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InsightsNoIssuesPreviewDark() = InsightsPreviewContent(healthySummary(), InsightsBreakdownTab.VALUES)

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsRefreshingPreview() = InsightsStatePreviewContent(InsightsUiState(summary = sampleSummary(), isLoading = true))

@Preview(showBackground = true, heightDp = 760, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InsightsRefreshingPreviewDark() = InsightsStatePreviewContent(InsightsUiState(summary = sampleSummary(), isLoading = true))

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsEmptyPreview() = InsightsStatePreviewContent(InsightsUiState(summary = nothingYetSummary(), isLoading = false))

@Preview(showBackground = true, heightDp = 760, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InsightsEmptyPreviewDark() = InsightsStatePreviewContent(InsightsUiState(summary = nothingYetSummary(), isLoading = false))

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsErrorPreview() = InsightsStatePreviewContent(InsightsUiState(isLoading = false, error = UiText.StringResource(R.string.insights_error_message)))

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsRetryingPreview() = InsightsStatePreviewContent(InsightsUiState(isLoading = true, error = UiText.StringResource(R.string.insights_error_message)))

@Composable
private fun InsightsStatePreviewContent(uiState: InsightsUiState) {
    NotificappTheme { InsightsScreenContent(uiState = uiState, onEvent = {}, navigateTo = { _, _ -> }) }
}

@Preview(showBackground = true, heightDp = 760, widthDp = 360)
@Composable
private fun InsightsLoadingPreview() = InsightsStatePreviewContent(InsightsUiState())

@Preview(showBackground = true, heightDp = 760, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InsightsErrorPreviewDark() = InsightsStatePreviewContent(InsightsUiState(isLoading = false, error = UiText.StringResource(R.string.insights_error_message)))

@Composable
private fun ActionBreakdownPreviewContent() {
    NotificappTheme {
        Surface { ActionBreakdownContent(state = sampleBreakdown(), onRuleClick = {}) }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActionBreakdownPreview() = ActionBreakdownPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ActionBreakdownPreviewDark() = ActionBreakdownPreviewContent()
