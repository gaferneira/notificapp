package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.component.SearchField
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserUiState
import dev.gaferneira.notificapp.features.databrowser.contract.DataFilterChip
import dev.gaferneira.notificapp.features.databrowser.contract.FilterOption
import dev.gaferneira.notificapp.features.databrowser.contract.activeChips

/** Search field and the quick-filter chips; they stay put while the list scrolls. */
@Composable
internal fun DataBrowserHeader(uiState: DataBrowserUiState, onEvent: (DataBrowserEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        SearchField(
            query = uiState.filter.searchQuery,
            onQueryChange = { onEvent(DataBrowserEvent.OnSearchQueryChange(it)) },
            placeholder = stringResource(R.string.data_search_hint),
            clearContentDescription = stringResource(R.string.data_search_clear_cd),
        )
        DataQuickFilterRow(uiState = uiState, onEvent = onEvent)
    }
}

/**
 * One toggle chip per quick rule (most records first) plus any other filtered rule, then one dismissible
 * chip per active app, field type, date range and value range. The chips are shortcuts into the same
 * [DataBrowserFilter] the filter sheet edits, so they always agree with it; removing a chip drops that single value.
 *
 * Stale selections (a rule or app missing from the options) fall back to "Unknown rule" or the package
 * name and stay removable.
 */
@Composable
private fun DataQuickFilterRow(uiState: DataBrowserUiState, onEvent: (DataBrowserEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val filter = uiState.filter
    val unknownRule = stringResource(R.string.data_filter_unknown_rule)
    val ruleChips = quickRuleChips(uiState.quickRules, filter.ruleIds, uiState.ruleOptions, unknownRule)
    val dismissible = filter.activeChips().filter { it !is DataFilterChip.Rule }
    val dateLabel = dateRangeLabel(filter.dateFrom, filter.dateTo)
    val valueLabel = valueRangeLabel(filter.valueMin, filter.valueMax)
    // Rule chips arrive after the first composition; a lazy row keeps the item it showed first, so without
    // this it would stay anchored on a later chip and open scrolled to the end.
    val listState = rememberLazyListState()
    val ruleKeys = ruleChips.map { it.id }
    LaunchedEffect(ruleKeys) { listState.scrollToItem(0) }
    LazyRow(
        state = listState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items = ruleChips, key = { "rule_${it.id}" }) { rule ->
            QuickFilterChip(
                label = rule.label,
                selected = rule.id in filter.ruleIds,
                onClick = { onEvent(DataBrowserEvent.OnFilterChange(filter.toggleRule(rule.id))) },
            )
        }
        items(items = dismissible, key = { it.key() }) { chip ->
            val label = when (chip) {
                is DataFilterChip.App -> uiState.appOptions.firstOrNull { it.id == chip.packageName }?.label ?: chip.packageName
                is DataFilterChip.FieldType -> stringResource(chip.type.dataLabelRes())
                DataFilterChip.DateRange -> dateLabel
                DataFilterChip.ValueRange -> valueLabel
                is DataFilterChip.Rule -> unknownRule
            }
            val removeDescription = stringResource(R.string.rules_filter_chip_remove_cd, label)
            QuickFilterChip(
                label = label,
                selected = true,
                onClick = { onEvent(DataBrowserEvent.OnRemoveFilterChip(chip)) },
                modifier = Modifier.semantics { contentDescription = removeDescription },
                showDismissIcon = true,
                role = Role.Button,
            )
        }
    }
}

/** The quick rules followed by filtered rules they do not cover, so every selected rule has a chip to turn it off. */
private fun quickRuleChips(
    quickRules: List<FilterOption>,
    selectedIds: List<String>,
    ruleOptions: List<FilterOption>,
    unknownRule: String,
): List<FilterOption> {
    val extra = selectedIds
        .filter { id -> quickRules.none { it.id == id } }
        .map { id -> ruleOptions.firstOrNull { it.id == id } ?: FilterOption(id, unknownRule) }
    return quickRules + extra
}

private fun DataBrowserFilter.toggleRule(id: String): DataBrowserFilter = copy(ruleIds = if (id in ruleIds) ruleIds - id else ruleIds + id)

/** A string key: lazy item keys must be saveable, which a data class is not. */
private fun DataFilterChip.key(): String = when (this) {
    is DataFilterChip.Rule -> "rule_$id"
    is DataFilterChip.App -> "app_$packageName"
    is DataFilterChip.FieldType -> "type_$type"
    DataFilterChip.DateRange -> "date"
    DataFilterChip.ValueRange -> "value"
}
