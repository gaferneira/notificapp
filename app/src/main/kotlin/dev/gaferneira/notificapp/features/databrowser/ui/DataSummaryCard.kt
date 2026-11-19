package dev.gaferneira.notificapp.features.databrowser.ui

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.style.MutableStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.components.TonalCard
import dev.gaferneira.notificapp.core.ui.theme.NotificappStyles
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.domain.model.preferences.DataSummarySettings
import dev.gaferneira.notificapp.features.databrowser.contract.NUMERIC_METRIC_ORDER
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryHero
import dev.gaferneira.notificapp.features.databrowser.contract.summaryHero
import java.util.Locale

/** Expand/collapse durations; collapsing is faster since the user is dismissing content. */
private const val EXPAND_MS = 250
private const val COLLAPSE_MS = 150

/**
 * Summary of the records matching the current filter. Collapsed it is one headline (the primary metric
 * large, then "18 records · Amount" and a "+N more" hint); the whole headline toggles [expanded]. Expanded
 * it lists, per numeric field group, a tile per enabled metric in [metrics], then the top values of the
 * text fields, and offers [onCustomize] (a separate button, never the row tap).
 *
 * [totals] and [topValues] are already narrowed to the summarized fields; [topValues] is empty while the
 * Top values metric is off. With nothing left to show it renders the title, a hint and the customize button.
 */
@Composable
fun DataSummaryCard(
    totals: List<DataTotal>,
    topValues: List<DataTopValue>,
    metrics: Set<DataSummaryMetric>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hero = remember(totals, topValues, metrics) { summaryHero(totals, topValues, metrics) }
    TonalCard(modifier = modifier.padding(bottom = 8.dp)) {
        Column {
            if (hero == null) {
                EmptySummaryHeader(onCustomize = onCustomize)
            } else {
                SummaryHeader(
                    hero = hero,
                    expanded = expanded,
                    onToggleExpanded = onToggleExpanded,
                    onCustomize = onCustomize,
                )
                // The only size animation: a parent animateContentSize would replay the same change after it.
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(tween(EXPAND_MS)) + fadeIn(tween(EXPAND_MS)),
                    exit = shrinkVertically(tween(COLLAPSE_MS)) + fadeOut(tween(COLLAPSE_MS)),
                ) {
                    SummaryDetails(totals = totals, topValues = topValues, metrics = metrics)
                }
            }
        }
    }
}

@Composable
private fun EmptySummaryHeader(onCustomize: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.data_summary_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        CustomizeButton(onClick = onCustomize)
    }
    Text(
        text = stringResource(R.string.data_summary_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Headline row: the toggle area (hero or title), the customize button while expanded, and the chevron. */
@Composable
private fun SummaryHeader(
    hero: SummaryHero,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCustomize: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val expandedState = stringResource(R.string.data_summary_state_expanded)
    val collapsedState = stringResource(R.string.data_summary_state_collapsed)
    val toggleLabel = stringResource(if (expanded) R.string.data_summary_collapse_cd else R.string.data_summary_expand_cd)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = toggleLabel, onClick = onToggleExpanded)
                .semantics { stateDescription = if (expanded) expandedState else collapsedState },
            verticalArrangement = Arrangement.Center,
        ) {
            if (expanded) {
                Text(
                    text = stringResource(R.string.data_summary_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                HeroText(hero = hero, locale = locale)
            }
        }
        if (expanded) CustomizeButton(onClick = onCustomize)
        // Same action as the headline; hidden from accessibility so the toggle is announced once.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(onClick = onToggleExpanded)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = tween(if (expanded) EXPAND_MS else COLLAPSE_MS),
                label = "summaryChevron",
            )
            Icon(imageVector = Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.rotate(rotation))
        }
    }
}

@Composable
private fun HeroText(hero: SummaryHero, locale: Locale) {
    val numeric = hero as? SummaryHero.Numeric
    val formatted = remember(hero, locale) { numeric?.let { formatSummaryMetric(it.total, it.metric, locale) } }
    val value = formatted ?: (hero as SummaryHero.Text).topValue.value
    val (count, fieldName) = when (hero) {
        is SummaryHero.Numeric -> hero.total.count to hero.total.fieldName
        is SummaryHero.Text -> hero.topValue.count to hero.topValue.fieldName
    }
    val field = if (numeric != null && numeric.metric != DataSummaryMetric.SUM) {
        stringResource(R.string.data_summary_hero_field_metric, fieldName, stringResource(numeric.metric.labelRes()))
    } else {
        fieldName
    }
    Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    val secondary = stringResource(
        R.string.data_summary_hero_secondary,
        pluralStringResource(R.plurals.data_summary_records, count, count),
        field,
    )
    val more = if (hero.moreCount > 0) stringResource(R.string.data_summary_more, hero.moreCount) else null
    Text(
        text = if (more == null) secondary else "$secondary  $more",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun CustomizeButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(imageVector = Icons.Default.Tune, contentDescription = stringResource(R.string.data_summary_customize_cd))
    }
}

@Composable
private fun SummaryDetails(totals: List<DataTotal>, topValues: List<DataTopValue>, metrics: Set<DataSummaryMetric>) {
    val locale = LocalConfiguration.current.locales[0]
    val numericMetrics = NUMERIC_METRIC_ORDER.filter { it in metrics }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
        if (numericMetrics.isNotEmpty()) {
            totals.forEach { total -> TotalGroup(total = total, metrics = numericMetrics, locale = locale) }
        }
        if (topValues.isNotEmpty()) TopValuesSection(topValues = topValues)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalGroup(total: DataTotal, metrics: List<DataSummaryMetric>, locale: Locale) {
    val title = if (total.unit.isNullOrBlank()) {
        total.fieldName
    } else {
        stringResource(R.string.data_summary_group_title, total.fieldName, total.unit)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.forEach { metric ->
                MetricTile(
                    label = stringResource(metric.labelRes()),
                    value = remember(total, metric, locale) { formatSummaryMetric(total, metric, locale) },
                )
            }
        }
    }
}

/** A metric value (large) over its label (small), on an inner panel. */
@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val styleState = remember { MutableStyleState(null) }
    Column(
        modifier = modifier
            .widthIn(min = 96.dp)
            .styleable(styleState, NotificappStyles.innerPanelStyle),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One line per text field: "Merchant: ICA (9), Coop (5), Lidl (3)". */
@Composable
private fun TopValuesSection(topValues: List<DataTopValue>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.data_summary_top_values_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val resources = LocalContext.current.resources
        topValues.groupBy { it.fieldName }.forEach { (fieldName, values) ->
            val items = values.joinToString(", ") { resources.getString(R.string.data_summary_top_value_item, it.value, it.count) }
            Text(
                text = stringResource(R.string.data_summary_top_values_line, fieldName, items),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@StringRes
internal fun DataSummaryMetric.labelRes(): Int = when (this) {
    DataSummaryMetric.SUM -> R.string.data_summary_metric_sum
    DataSummaryMetric.COUNT -> R.string.data_summary_metric_count
    DataSummaryMetric.AVERAGE -> R.string.data_summary_metric_average
    DataSummaryMetric.MIN -> R.string.data_summary_metric_min
    DataSummaryMetric.MAX -> R.string.data_summary_metric_max
    DataSummaryMetric.LATEST -> R.string.data_summary_metric_latest
    DataSummaryMetric.TOP_VALUES -> R.string.data_summary_metric_top_values
}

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

@Preview(showBackground = true)
@Composable
private fun DataSummaryCardCollapsedPreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) {
        DataSummaryCard(
            totals = previewTotals,
            topValues = previewTopValues,
            metrics = DataSummarySettings.DEFAULT_METRICS,
            expanded = false,
            onToggleExpanded = {},
            onCustomize = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DataSummaryCardExpandedDarkPreview() {
    NotificappTheme(darkTheme = true, dynamicColor = false) {
        DataSummaryCard(
            totals = previewTotals,
            topValues = previewTopValues,
            metrics = previewMetrics,
            expanded = true,
            onToggleExpanded = {},
            onCustomize = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun DataSummaryCardExpandedLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true, dynamicColor = false) {
        DataSummaryCard(
            totals = previewTotals,
            topValues = previewTopValues,
            metrics = previewMetrics,
            expanded = true,
            onToggleExpanded = {},
            onCustomize = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DataSummaryCardEmptyPreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) {
        DataSummaryCard(
            totals = emptyList(),
            topValues = emptyList(),
            metrics = DataSummarySettings.DEFAULT_METRICS,
            expanded = false,
            onToggleExpanded = {},
            onCustomize = {},
        )
    }
}
