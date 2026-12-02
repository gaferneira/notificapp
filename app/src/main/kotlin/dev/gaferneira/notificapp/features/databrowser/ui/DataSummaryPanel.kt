package dev.gaferneira.notificapp.features.databrowser.ui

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.StatTile
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryTile
import dev.gaferneira.notificapp.features.databrowser.contract.summaryTiles

/** Expand/collapse durations; collapsing is faster since the user is dismissing content. */
private const val EXPAND_MS = 250
private const val COLLAPSE_MS = 150

/** Collapsed tiles beyond two scroll sideways; each takes this share of the row so the next one peeks in. */
private const val SCROLLING_TILE_WIDTH_FRACTION = 0.45f

/**
 * Summary of the records matching the current filter. Collapsed it is one [StatTile] per numeric group
 * (every currency and unit has its own, side by side; they scroll sideways past two) plus one per text
 * field. The header toggles [expanded], which adds the metric grid per group and the top values, and
 * offers [onCustomize] (a separate button, never the row tap).
 *
 * [totals] and [topValues] are already narrowed to the summarized fields; [topValues] is empty while the
 * Top values metric is off. With nothing left to show it renders the title, a hint and the customize button.
 */
@Composable
internal fun DataSummaryPanel(
    totals: List<DataTotal>,
    topValues: List<DataTopValue>,
    metrics: Set<DataSummaryMetric>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val tiles = remember(totals, topValues, metrics) { summaryTiles(totals, topValues, metrics) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        SummaryHeader(
            expanded = expanded,
            canExpand = tiles.isNotEmpty(),
            onToggleExpanded = onToggleExpanded,
            onCustomize = onCustomize,
        )
        if (tiles.isEmpty()) {
            Text(
                text = stringResource(R.string.data_summary_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
            )
        } else {
            SummaryTiles(tiles = tiles)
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

/** Title row: the toggle area (title and chevron) and the customize button. */
@Composable
private fun SummaryHeader(expanded: Boolean, canExpand: Boolean, onToggleExpanded: () -> Unit, onCustomize: () -> Unit) {
    val tokens = NotificappTheme.tokens
    val expandedState = stringResource(R.string.data_summary_state_expanded)
    val collapsedState = stringResource(R.string.data_summary_state_collapsed)
    val toggleLabel = stringResource(if (expanded) R.string.data_summary_collapse_cd else R.string.data_summary_expand_cd)
    Row(verticalAlignment = Alignment.CenterVertically) {
        val toggleModifier = if (canExpand) {
            Modifier
                .clickable(role = Role.Button, onClickLabel = toggleLabel, onClick = onToggleExpanded)
                .semantics { stateDescription = if (expanded) expandedState else collapsedState }
        } else {
            Modifier
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = tokens.sizes.minTouchTarget)
                .then(toggleModifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
        ) {
            SectionHeader(title = stringResource(R.string.data_summary_title))
            if (canExpand) {
                val rotation by animateFloatAsState(
                    targetValue = if (expanded) EXPANDED_ROTATION else 0f,
                    animationSpec = tween(if (expanded) EXPAND_MS else COLLAPSE_MS),
                    label = "summaryChevron",
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier.rotate(rotation).clearAndSetSemantics { },
                )
            }
        }
        IconButton(onClick = onCustomize) {
            Icon(imageVector = Icons.Default.Tune, contentDescription = stringResource(R.string.data_summary_customize_cd))
        }
    }
}

private const val EXPANDED_ROTATION = 180f

/** Two tiles or fewer share the row; more scroll sideways so no currency or unit is ever folded away. */
@Composable
private fun SummaryTiles(tiles: List<SummaryTile>, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    if (tiles.size <= 2) {
        Row(
            modifier = modifier.height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            tiles.forEach { tile -> SummaryStatTile(tile = tile, modifier = Modifier.weight(1f).fillMaxHeight()) }
        }
    } else {
        LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            items(items = tiles, key = { it.tileKey() }) { tile ->
                SummaryStatTile(tile = tile, modifier = Modifier.fillParentMaxWidth(SCROLLING_TILE_WIDTH_FRACTION))
            }
        }
    }
}

/** The value (a sum, or the chosen metric) over "Field · unit", with how many records it covers. */
@Composable
private fun SummaryStatTile(tile: SummaryTile, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val value = when (tile) {
        // The unit is part of the label, so the number stays short enough for a half-width tile.
        is SummaryTile.Numeric -> remember(tile, locale) { formatSummaryMetric(tile.total, tile.metric, locale, withUnit = false) }
        is SummaryTile.Text -> tile.topValue.value
    }
    StatTile(
        value = value,
        label = tile.label(),
        supportingText = pluralStringResource(R.plurals.data_summary_records, tile.count, tile.count),
        valueStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        modifier = modifier,
    )
}

@Composable
private fun SummaryTile.label(): String = when (this) {
    is SummaryTile.Numeric -> {
        val group = total.groupTitle()
        if (metric == DataSummaryMetric.SUM) group else stringResource(R.string.data_summary_hero_field_metric, group, stringResource(metric.labelRes()))
    }
    is SummaryTile.Text -> topValue.fieldName
}

/** "Amount · SEK", or just the field name when the group has no unit. */
@Composable
internal fun DataTotal.groupTitle(): String = if (unit.isNullOrBlank()) fieldName else stringResource(R.string.data_summary_group_title, fieldName, unit)

private fun SummaryTile.tileKey(): String = when (this) {
    is SummaryTile.Numeric -> "numeric_${total.fieldName}_${total.type}_${total.unit}"
    is SummaryTile.Text -> "text_$fieldName"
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
