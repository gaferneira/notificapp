package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.StatStrip
import dev.gaferneira.notificapp.core.designsystem.component.StatStripItem
import dev.gaferneira.notificapp.core.ui.text.currentLocale
import dev.gaferneira.notificapp.core.ui.text.formatCount
import dev.gaferneira.notificapp.core.ui.text.rememberIntegerFormat
import dev.gaferneira.notificapp.domain.model.InsightsSummary
import dev.gaferneira.notificapp.features.insights.contract.InsightsEvent

/**
 * The four headline figures in one card. Big numbers are compact ("12.5k") with the full value as
 * the accessibility description. "Actions" is tappable only when something ran.
 */
@Composable
internal fun InsightsStatStrip(summary: InsightsSummary, onEvent: (InsightsEvent) -> Unit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    val fullFormat = rememberIntegerFormat()
    val capturedLabel = stringResource(R.string.insights_tile_captured)
    val handledLabel = stringResource(R.string.insights_tile_handled)
    val actionsLabel = stringResource(R.string.insights_tile_actions_run)
    val valuesLabel = stringResource(R.string.insights_tile_values_extracted)
    val items = remember(summary, locale, capturedLabel, handledLabel, actionsLabel, valuesLabel, onEvent) {
        fun item(count: Int, label: String, onClick: (() -> Unit)?) = StatStripItem(
            value = formatCompactCount(count, locale),
            label = label,
            contentDescription = formatCount(count, fullFormat),
            onClick = onClick,
        )
        listOf(
            item(summary.capturedCount, capturedLabel) { onEvent(InsightsEvent.OnCapturedClick) },
            item(summary.handledCount, handledLabel) { onEvent(InsightsEvent.OnHandledClick) },
            item(summary.actionsRunCount, actionsLabel, if (summary.actionsRunCount > 0) ({ onEvent(InsightsEvent.OnActionsRunTileClick) }) else null),
            item(summary.valuesExtractedCount, valuesLabel) { onEvent(InsightsEvent.OnValuesExtractedClick) },
        )
    }
    StatStrip(items = items, modifier = modifier)
}
