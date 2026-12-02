package dev.gaferneira.notificapp.features.appselection.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.component.SearchField
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.AppFilter
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiEvent
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiState

/** Onboarding has 3 real steps: Value Statement, Permission Explanation, App Selection. */
private const val ONBOARDING_TOTAL_STEPS = 3
private const val ONBOARDING_STEP_APP_SELECTION = 2

/** Back arrow and title, shown when this screen is reached from Settings or a rule health check rather than onboarding. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSelectionTopBar(onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = stringResource(R.string.settings_monitored_apps_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.app_selection_back_cd),
                )
            }
        },
    )
}

/** Step dots, headline and subtitle shown only during initial onboarding setup. */
@Composable
internal fun InitialSetupHeader(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.padding(top = tokens.spacing.lg, bottom = tokens.spacing.md)) {
        StepDots(currentStep = ONBOARDING_STEP_APP_SELECTION, totalSteps = ONBOARDING_TOTAL_STEPS)
        Text(
            text = stringResource(R.string.app_selection_header_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = tokens.colors.textPrimary,
            modifier = Modifier
                .padding(top = tokens.spacing.lg)
                .semantics { heading() },
        )
        Text(
            text = stringResource(R.string.app_selection_header_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            modifier = Modifier.padding(top = tokens.spacing.xs),
        )
    }
}

/**
 * Progress dots reflecting the real onboarding progress; the active step is a longer pill.
 *
 * @param currentStep Zero-based index of the active step.
 * @param totalSteps Total number of steps in the flow.
 */
@Composable
private fun StepDots(currentStep: Int, totalSteps: Int, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(totalSteps) { index ->
            val isActive = index == currentStep
            Box(
                modifier = Modifier
                    .size(
                        width = if (isActive) tokens.spacing.xl else tokens.spacing.sm,
                        height = tokens.spacing.xs,
                    )
                    .clip(CircleShape)
                    .background(if (isActive) tokens.colorScheme.primary else tokens.colors.hairline),
            )
        }
    }
}

/** Search field and the quick-filter chips (All, Selected, one per category present); they stay put while the list scrolls. */
@Composable
internal fun AppSelectionFilters(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        SearchField(
            query = uiState.searchQuery,
            onQueryChange = { onEvent(UiEvent.OnSearchQueryChanged(it)) },
            placeholder = stringResource(R.string.app_selection_search_hint),
            clearContentDescription = stringResource(R.string.app_selection_search_clear),
        )
        FilterChips(uiState = uiState, onEvent = onEvent)
    }
}

private data class FilterChipItem(val key: String, val filter: AppFilter, val label: String, val count: Int)

@Composable
private fun FilterChips(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val chips = buildList {
        add(FilterChipItem("all", AppFilter.All, stringResource(R.string.status_all), uiState.availableApps.size))
        add(FilterChipItem("selected", AppFilter.Selected, stringResource(R.string.app_selection_filter_selected), uiState.selectedCount))
        uiState.categoryCounts.forEach { category ->
            val labelRes = categoryLabelRes(category.key) ?: return@forEach
            add(FilterChipItem("category_${category.key}", AppFilter.Category(category.key), stringResource(labelRes), category.count))
        }
    }
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items = chips, key = { it.key }) { chip ->
            QuickFilterChip(
                label = chip.label,
                count = chip.count,
                selected = uiState.filter == chip.filter,
                onClick = { onEvent(UiEvent.OnFilterSelected(chip.filter)) },
                role = Role.RadioButton,
            )
        }
    }
}
