package dev.gaferneira.notificapp.features.inbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.FilterSectionTitle
import dev.gaferneira.notificapp.core.designsystem.component.FilterSheetFooter
import dev.gaferneira.notificapp.core.designsystem.component.SheetOptionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.app.AppFilterSection
import dev.gaferneira.notificapp.core.ui.app.AppPickerGroup
import dev.gaferneira.notificapp.core.ui.app.AppPickerOption
import dev.gaferneira.notificapp.core.ui.app.AppPickerSheet
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilter
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilterContract
import dev.gaferneira.notificapp.features.inbox.contract.InboxFilterContract.AppOption
import dev.gaferneira.notificapp.features.inbox.viewmodel.InboxFilterBottomSheetViewModel
import dev.gaferneira.notificapp.features.inbox.viewmodel.sinceFromPickerMillis
import dev.gaferneira.notificapp.features.inbox.viewmodel.sinceToPickerMillis
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import dev.gaferneira.notificapp.domain.model.preferences.NotificationStatusFilter as Status

/**
 * Filter bottom sheet for the Inbox.
 *
 * The body scrolls and the Clear all / Show N notifications footer is pinned, so both stay
 * reachable at any font scale. Edits go to an unapplied draft in
 * [InboxFilterBottomSheetViewModel]; the parent only receives a filter on Apply.
 *
 * @param currentFilter Currently applied filter (hydrates the draft once per opening)
 * @param onFilterApplied Called when the user applies the draft
 * @param onDismiss Called when the sheet should be dismissed
 * @param searchQuery Inbox search text, so the live count matches what the list will show
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxFilterBottomSheet(
    currentFilter: InboxFilter,
    onFilterApplied: (InboxFilter) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    viewModel: InboxFilterBottomSheetViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // The ViewModel only hydrates the draft on the first Init per opening, so unapplied edits
    // survive a re-sent Init.
    LaunchedEffect(currentFilter, searchQuery) {
        viewModel.onEvent(InboxFilterContract.UiEvent.Init(currentFilter, searchQuery))
    }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is InboxFilterContract.UiEffect.ApplyFilter -> onFilterApplied(effect.filter)
            is InboxFilterContract.UiEffect.Dismiss -> onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.onEvent(InboxFilterContract.UiEvent.OnDismiss) },
        sheetState = sheetState,
        modifier = modifier,
    ) {
        InboxFilterSheetContent(uiState = uiState, onEvent = viewModel::onEvent)
    }
}

@Composable
internal fun InboxFilterSheetContent(
    uiState: InboxFilterContract.UiState,
    onEvent: (InboxFilterContract.UiEvent) -> Unit,
) {
    val tokens = NotificappTheme.tokens
    var showAppPicker by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = tokens.spacing.xl, vertical = tokens.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.filter_inbox_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            StatusSection(status = uiState.draft.status, onEvent = onEvent)
            SinceSection(since = uiState.draft.since, onEvent = onEvent)
            if (uiState.hasAppOptions) {
                AppsSection(uiState = uiState, onEvent = onEvent, onChooseApps = { showAppPicker = true })
            } else {
                Text(
                    text = stringResource(R.string.inbox_filter_no_apps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                )
            }
        }
        InboxFilterFooter(uiState = uiState, onEvent = onEvent)
    }

    if (showAppPicker) {
        AppPickerSheet(
            groups = uiState.toPickerGroups(),
            selectedPackages = uiState.draft.selectedApps,
            searchQuery = uiState.appSearchQuery,
            onSearchQueryChange = { onEvent(InboxFilterContract.UiEvent.OnAppSearchChange(it)) },
            onToggleApp = { onEvent(InboxFilterContract.UiEvent.OnAppToggle(it)) },
            onDismiss = {
                showAppPicker = false
                onEvent(InboxFilterContract.UiEvent.OnAppSearchChange(""))
            },
        )
    }
}

/** Single-choice status list: one [SheetOptionRow] per [Status], announced as radio buttons. */
@Composable
private fun StatusSection(
    status: Status,
    onEvent: (InboxFilterContract.UiEvent) -> Unit,
) {
    val options = listOf(
        StatusOption(Status.ALL, Icons.Outlined.Inbox, stringResource(R.string.status_all)),
        StatusOption(Status.PROCESSED, Icons.Outlined.CheckCircle, stringResource(R.string.inbox_quick_handled)),
        StatusOption(Status.UNPROCESSED, Icons.Outlined.NotificationsNone, stringResource(R.string.inbox_quick_not_handled)),
    )
    Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs)) {
        FilterSectionTitle(stringResource(R.string.inbox_filter_section_status))
        Column(modifier = Modifier.selectableGroup()) {
            options.forEach { option ->
                SheetOptionRow(
                    icon = option.icon,
                    title = option.label,
                    supportingText = null,
                    onClick = { onEvent(InboxFilterContract.UiEvent.OnStatusChange(option.status)) },
                    selected = status == option.status,
                )
            }
        }
    }
}

/** The lower date bound: its current value, a picker to change it and a way to remove it. */
@Composable
private fun SinceSection(
    since: Long?,
    onEvent: (InboxFilterContract.UiEvent) -> Unit,
) {
    val tokens = NotificappTheme.tokens
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val zone = remember { ZoneId.systemDefault() }
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
        FilterSectionTitle(stringResource(R.string.inbox_filter_section_since))
        Text(
            text = since?.let { stringResource(R.string.inbox_filter_chip_since, formatter.format(Instant.ofEpochMilli(it).atZone(zone))) }
                ?: stringResource(R.string.inbox_filter_since_any),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showPicker = true }) {
                Text(stringResource(R.string.inbox_filter_since_choose))
            }
            if (since != null) {
                TextButton(onClick = { onEvent(InboxFilterContract.UiEvent.OnSinceChange(null)) }) {
                    Text(stringResource(R.string.inbox_filter_since_clear))
                }
            }
        }
    }

    if (showPicker) {
        SinceDatePickerDialog(
            since = since,
            zone = zone,
            onConfirm = {
                onEvent(InboxFilterContract.UiEvent.OnSinceChange(it))
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SinceDatePickerDialog(
    since: Long?,
    zone: ZoneId,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = since?.let { sinceToPickerMillis(it, zone) })
    val picked = state.selectedDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = picked != null, onClick = { picked?.let { onConfirm(sinceFromPickerMillis(it, zone)) } }) {
                Text(stringResource(R.string.rules_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.rules_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

private data class StatusOption(val status: Status, val icon: ImageVector, val label: String)

@Composable
private fun AppsSection(
    uiState: InboxFilterContract.UiState,
    onEvent: (InboxFilterContract.UiEvent) -> Unit,
    onChooseApps: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.md)) {
        FilterSectionTitle(stringResource(R.string.inbox_filter_section_apps))
        AppFilterSection(
            selectedApps = uiState.selectedApps.map { AppPickerOption(it.packageName, it.name) },
            emptyText = stringResource(R.string.inbox_filter_apps_any),
            onRemoveApp = { onEvent(InboxFilterContract.UiEvent.OnAppToggle(it)) },
            onChooseApps = onChooseApps,
        )
    }
}

@Composable
private fun InboxFilterFooter(
    uiState: InboxFilterContract.UiState,
    onEvent: (InboxFilterContract.UiEvent) -> Unit,
) {
    FilterSheetFooter(
        clearEnabled = uiState.hasActiveFilters,
        onClearAll = { onEvent(InboxFilterContract.UiEvent.OnClearAll) },
        applyLabel = pluralStringResource(R.plurals.inbox_filter_show_notifications, uiState.matchCount, uiState.matchCount),
        onApply = { onEvent(InboxFilterContract.UiEvent.OnApply) },
    )
}

@Composable
private fun InboxFilterContract.UiState.toPickerGroups(): List<AppPickerGroup> = listOf(
    AppPickerGroup(stringResource(R.string.inbox_filter_apps_group_with), withNotificationsApps.map { it.toPickerOption() }),
    AppPickerGroup(stringResource(R.string.inbox_filter_apps_group_without), withoutNotificationsApps.map { it.toPickerOption() }),
)

@Composable
private fun AppOption.toPickerOption() = AppPickerOption(
    packageName = packageName,
    name = name,
    supportingText = pluralStringResource(R.plurals.inbox_filter_notification_count, notificationCount, notificationCount),
)
