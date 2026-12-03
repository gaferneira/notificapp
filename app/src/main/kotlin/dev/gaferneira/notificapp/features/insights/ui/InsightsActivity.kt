package dev.gaferneira.notificapp.features.insights.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.BarChart
import dev.gaferneira.notificapp.core.designsystem.component.DropdownPill
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.currentLocale
import dev.gaferneira.notificapp.core.ui.text.formatCount
import dev.gaferneira.notificapp.core.ui.text.rememberIntegerFormat
import dev.gaferneira.notificapp.domain.model.InsightsSummary
import dev.gaferneira.notificapp.domain.model.TrendMetric
import java.text.NumberFormat

/** The bars are this many 32dp spacing units tall, so the card stays compact. */
private const val CHART_HEIGHT_UNITS = 3

/**
 * The wording that depends on what the chart counts. Kept apart from [InsightsActivityCard] so another
 * metric only needs its own instance.
 */
private data class ChartTexts(
    @StringRes val metricLabel: Int,
    @StringRes val summaryEmpty: Int,
    @StringRes val description: Int,
    @StringRes val descriptionEmpty: Int,
    @PluralsRes val selection: Int,
)

private val NotificationsChartTexts = ChartTexts(
    metricLabel = R.string.insights_chart_metric_notifications,
    summaryEmpty = R.string.insights_chart_summary_empty_notifications,
    description = R.string.insights_chart_description_notifications,
    descriptionEmpty = R.string.insights_chart_description_empty_notifications,
    selection = R.plurals.insights_chart_selection_notifications,
)

private val HandledChartTexts = ChartTexts(
    metricLabel = R.string.insights_chart_metric_handled,
    summaryEmpty = R.string.insights_chart_summary_empty_handled,
    description = R.string.insights_chart_description_handled,
    descriptionEmpty = R.string.insights_chart_description_empty_handled,
    selection = R.plurals.insights_chart_selection_handled,
)

private val RuleRunsChartTexts = ChartTexts(
    metricLabel = R.string.insights_chart_metric_rule_runs,
    summaryEmpty = R.string.insights_chart_summary_empty,
    description = R.string.insights_chart_description,
    descriptionEmpty = R.string.insights_chart_description_empty,
    selection = R.plurals.insights_chart_selection_rule_runs,
)

private val ActionsFailedChartTexts = ChartTexts(
    metricLabel = R.string.insights_chart_metric_actions_failed,
    summaryEmpty = R.string.insights_chart_summary_empty_actions_failed,
    description = R.string.insights_chart_description_actions_failed,
    descriptionEmpty = R.string.insights_chart_description_empty_actions_failed,
    selection = R.plurals.insights_chart_selection_actions_failed,
)

private fun TrendMetric.texts(): ChartTexts = when (this) {
    TrendMetric.NOTIFICATIONS -> NotificationsChartTexts
    TrendMetric.HANDLED -> HandledChartTexts
    TrendMetric.RULE_RUNS -> RuleRunsChartTexts
    TrendMetric.ACTIONS_FAILED -> ActionsFailedChartTexts
}

@Composable
internal fun InsightsActivityCard(
    summary: InsightsSummary,
    metric: TrendMetric,
    onMetricChange: (TrendMetric) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trend = summary.trends[metric]
    if (trend.isNullOrEmpty()) return
    // Labels and chart come from the period the data was computed for, which can lag the toggle while a switch loads.
    val period = summary.period
    val locale = currentLocale()
    val resources = LocalContext.current.resources
    val texts = metric.texts()
    val tokens = NotificappTheme.tokens
    val chart = remember(trend, period, locale) { buildTrendChart(trend, period, locale) }
    val averageFormat = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 } }
    val countFormat = rememberIntegerFormat()
    val description = if (chart.peakDayLabel == null) {
        stringResource(texts.descriptionEmpty, period.dayCount)
    } else {
        stringResource(texts.description, period.dayCount, chart.total, chart.peakCount, chart.peakDayLabel)
    }
    val summaryLine = if (chart.peakDayLabel == null) {
        stringResource(texts.summaryEmpty)
    } else {
        stringResource(
            R.string.insights_chart_summary,
            formatCount(chart.total, countFormat),
            averageFormat.format(chart.average),
            formatCount(chart.peakCount, countFormat),
            chart.peakDayLabel,
        )
    }
    NotificappCard(modifier = modifier) {
        ActivityHeader(metric = metric, onMetricChange = onMetricChange)
        Text(
            text = summaryLine,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textSecondary,
            modifier = Modifier.padding(bottom = tokens.spacing.sm),
        )
        // Keyed on the metric so a bar selected on one series is not carried over to the next.
        key(metric) {
            BarChart(
                entries = chart.entries,
                contentDescription = description,
                maxLabel = if (chart.peakCount > 0) stringResource(R.string.insights_chart_max, formatCount(chart.peakCount, countFormat)) else null,
                selectionLabel = { entry ->
                    resources.getQuantityString(texts.selection, entry.value, entry.value, entry.description)
                },
                chartHeight = tokens.spacing.xxl * CHART_HEIGHT_UNITS,
            )
        }
    }
}

@Composable
private fun ActivityHeader(metric: TrendMetric, onMetricChange: (TrendMetric) -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.insights_section_activity),
            style = MaterialTheme.typography.titleMedium,
            color = NotificappTheme.tokens.colors.textPrimary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        DropdownPill(
            selected = metric,
            options = TrendMetric.entries,
            optionLabel = { stringResource(it.texts().metricLabel) },
            onSelect = onMetricChange,
        )
    }
}
