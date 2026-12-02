package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.StatTile
import dev.gaferneira.notificapp.core.designsystem.component.StatTileVariant
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.features.databrowser.contract.NUMERIC_METRIC_ORDER
import java.util.Locale

/** Above this font scale the metric tiles go two to a row instead of three. */
private const val LARGE_FONT_SCALE = 1.3f
private const val METRICS_PER_ROW = 3
private const val METRICS_PER_ROW_LARGE_FONT = 2

/**
 * The expanded summary: per numeric group a tile for every metric the user enabled (the unit is in the
 * group title), then the top values of the text fields. One card, so it reads as the detail of the tiles above.
 */
@Composable
internal fun SummaryDetails(
    totals: List<DataTotal>,
    topValues: List<DataTopValue>,
    metrics: Set<DataSummaryMetric>,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val locale = LocalConfiguration.current.locales[0]
    val numericMetrics = NUMERIC_METRIC_ORDER.filter { it in metrics }
    NotificappCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)) {
            if (numericMetrics.isNotEmpty()) {
                totals.forEach { total -> TotalGroup(total = total, metrics = numericMetrics, locale = locale) }
            }
            if (topValues.isNotEmpty()) TopValuesSection(topValues = topValues)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalGroup(total: DataTotal, metrics: List<DataSummaryMetric>, locale: Locale) {
    val tokens = NotificappTheme.tokens
    val perRow = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) METRICS_PER_ROW_LARGE_FONT else METRICS_PER_ROW
    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Text(
            text = total.groupTitle(),
            style = MaterialTheme.typography.labelLarge,
            color = tokens.colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
            maxItemsInEachRow = perRow,
        ) {
            metrics.forEach { metric ->
                StatTile(
                    value = remember(total, metric, locale) { formatSummaryMetric(total, metric, locale, withUnit = false) },
                    label = stringResource(metric.labelRes()),
                    variant = StatTileVariant.Inset,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One line per text field: "Merchant: ICA (9), Coop (5), Lidl (3)". */
@Composable
private fun TopValuesSection(topValues: List<DataTopValue>) {
    val tokens = NotificappTheme.tokens
    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = stringResource(R.string.data_summary_top_values_title),
            style = MaterialTheme.typography.labelLarge,
            color = tokens.colors.textSecondary,
        )
        val resources = LocalContext.current.resources
        topValues.groupBy { it.fieldName }.forEach { (fieldName, values) ->
            val items = values.joinToString(", ") { resources.getString(R.string.data_summary_top_value_item, it.value, it.count) }
            Text(
                text = stringResource(R.string.data_summary_top_values_line, fieldName, items),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = tokens.colors.textPrimary,
            )
        }
    }
}
