package dev.gaferneira.notificapp.features.rules.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChipTone
import dev.gaferneira.notificapp.core.designsystem.component.SearchField
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.rules.contract.RuleFilter
import dev.gaferneira.notificapp.features.rules.contract.RuleQuickFilters
import dev.gaferneira.notificapp.features.rules.contract.RulesEvent

/** The chip row needs at least two rules to be worth showing: with one rule there is nothing to narrow down. */
private const val MIN_RULES_FOR_QUICK_FILTERS = 2

/** Search field plus the quick-filter chip row; both sit above the list and stay put while it scrolls. */
@Composable
internal fun RulesHeader(
    searchQuery: String,
    filter: RuleFilter,
    quickFilters: RuleQuickFilters,
    onEvent: (RulesEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        SearchField(
            query = searchQuery,
            onQueryChange = { onEvent(RulesEvent.OnSearchQueryChange(it)) },
            placeholder = stringResource(R.string.rules_search_placeholder),
            clearContentDescription = stringResource(R.string.rules_search_clear),
        )
        if (quickFilters.allCount >= MIN_RULES_FOR_QUICK_FILTERS) {
            RulesQuickFilterRow(filter = filter, quickFilters = quickFilters, onEvent = onEvent)
        }
    }
}

/**
 * Status chips (single-select) | category chips (toggles) | a dismissible "N apps" chip when an app
 * filter is active. The chips are shortcuts into [RuleFilter], so they always agree with the filter sheet.
 */
@Composable
private fun RulesQuickFilterRow(
    filter: RuleFilter,
    quickFilters: RuleQuickFilters,
    onEvent: (RulesEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val statuses = listOf(
        QuickStatus(RuleFilter.Status.ALL, stringResource(R.string.status_all), quickFilters.allCount),
        QuickStatus(RuleFilter.Status.ENABLED, stringResource(R.string.rules_quick_status_active), quickFilters.enabledCount),
        QuickStatus(RuleFilter.Status.DRY_RUN, stringResource(R.string.status_dry_run), quickFilters.dryRunCount),
        QuickStatus(RuleFilter.Status.DISABLED, stringResource(R.string.rules_quick_status_off), quickFilters.disabledCount),
    )
    val hasCategories = quickFilters.categories.isNotEmpty() || quickFilters.uncategorizedCount > 0
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items = statuses, key = { "status_${it.status}" }) { item ->
            QuickFilterChip(
                label = item.label,
                count = item.count,
                selected = filter.status == item.status,
                onClick = { onEvent(RulesEvent.OnQuickStatusSelected(item.status)) },
                role = Role.RadioButton,
            )
        }
        if (hasCategories) {
            item(key = "divider") { ChipGroupDivider() }
        }
        items(items = quickFilters.categories, key = { "category_${it.name}" }) { category ->
            QuickFilterChip(
                label = category.name,
                count = category.count,
                selected = category.name in filter.selectedCategories,
                onClick = { onEvent(RulesEvent.OnQuickCategoryToggled(category.name)) },
                tone = QuickFilterChipTone.Accent,
            )
        }
        if (quickFilters.uncategorizedCount > 0) {
            item(key = "uncategorized") {
                QuickFilterChip(
                    label = stringResource(R.string.rules_group_uncategorized),
                    count = quickFilters.uncategorizedCount,
                    selected = filter.includeUncategorized,
                    onClick = { onEvent(RulesEvent.OnQuickCategoryToggled(null)) },
                    tone = QuickFilterChipTone.Accent,
                )
            }
        }
        if (filter.selectedApps.isNotEmpty()) {
            item(key = "apps") { AppFilterChip(appCount = filter.selectedApps.size, onClear = { onEvent(RulesEvent.OnClearAppFilter) }) }
        }
    }
}

/** The dismissible chip for the app filter, which has no chip of its own to toggle: tapping it clears the filter. */
@Composable
private fun AppFilterChip(appCount: Int, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val label = pluralStringResource(R.plurals.rules_quick_apps_chip, appCount, appCount)
    val clearDescription = stringResource(R.string.rules_quick_apps_clear_cd)
    QuickFilterChip(
        label = label,
        selected = true,
        onClick = onClear,
        modifier = modifier.semantics { contentDescription = "$label. $clearDescription" },
        showDismissIcon = true,
        role = Role.Button,
    )
}

private data class QuickStatus(val status: RuleFilter.Status, val label: String, val count: Int)

@Composable
private fun ChipGroupDivider() {
    val tokens = NotificappTheme.tokens
    Box(
        modifier = Modifier
            .width(tokens.border.hairline)
            .height(tokens.sizes.iconBadgeSmall)
            .background(tokens.colors.hairline),
    )
}
