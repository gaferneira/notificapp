package dev.gaferneira.notificapp.features.inbox.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import dev.gaferneira.notificapp.core.designsystem.component.FilterEmptyState
import dev.gaferneira.notificapp.core.designsystem.component.GroupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.dayLabel
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem
import dev.gaferneira.notificapp.features.inbox.viewmodel.RowKind
import dev.gaferneira.notificapp.features.inbox.viewmodel.RowPresentation
import dev.gaferneira.notificapp.features.inbox.viewmodel.presentRow
import dev.gaferneira.notificapp.features.inbox.viewmodel.runNotifications

/** What fills the area under the header: the load state of the paged list decides between list, skeleton, error and empty states. */
@Composable
internal fun InboxBody(
    notifications: LazyPagingItems<InboxListItem>,
    expandedRuns: Set<String>,
    selection: InboxSelectionActions,
    onToggleRun: (String) -> Unit,
    isNotificationListenerActive: Boolean,
    isFilteredOrSearching: Boolean,
    onClearFilters: () -> Unit,
    onEnableAccessClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (notifications.loadState.refresh) {
        LoadState.Loading -> LoadingState(modifier)
        is LoadState.Error -> ErrorState(onRetry = { notifications.retry() }, modifier = modifier)
        is LoadState.NotLoading -> when {
            notifications.itemCount > 0 -> InboxList(
                notifications = notifications,
                expandedRuns = expandedRuns,
                selection = selection,
                onToggleRun = onToggleRun,
                modifier = modifier,
            )
            isFilteredOrSearching -> FilterEmptyState(onClearFilters = onClearFilters, modifier = modifier)
            else -> EmptyState(
                isNotificationListenerActive = isNotificationListenerActive,
                onEnableAccessClick = onEnableAccessClick,
                modifier = modifier,
            )
        }
    }
}

/**
 * The paged list: a header opening each day, then its notifications. Consecutive same-app notifications
 * form a run drawn as one grouped card, collapsed into a summary row until expanded (see [presentRow]). Neighbours
 * are read with `peek`, which never triggers a page load, to pick each row's card position.
 */
@Composable
private fun InboxList(
    notifications: LazyPagingItems<InboxListItem>,
    expandedRuns: Set<String>,
    selection: InboxSelectionActions,
    onToggleRun: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = tokens.spacing.lg),
    ) {
        items(
            count = notifications.itemCount,
            key = notifications.itemKey { it.listKey() },
            contentType = notifications.itemContentType { it.listContentType() },
        ) { index ->
            when (val item = notifications[index]) {
                is InboxListItem.DayHeader -> DayHeaderItem(item = item, isFirst = index == 0)
                is InboxListItem.NotificationRow -> {
                    val peek = { i: Int -> notifications.peek(i) }
                    val presentation = presentRow(index, notifications.itemCount, peek, expandedRuns)
                    RunAwareRow(
                        notification = item.notification,
                        presentation = presentation,
                        runMembers = { runNotifications(presentation, peek) },
                        selection = selection,
                        onToggleRun = onToggleRun,
                    )
                }
                null -> Unit
            }
        }

        when (notifications.loadState.append) {
            LoadState.Loading -> item(key = "append-loading", contentType = "append") { AppendLoading() }
            is LoadState.Error -> item(key = "append-error", contentType = "append") {
                AppendError(onRetry = { notifications.retry() })
            }
            else -> Unit
        }
    }
}

@Composable
private fun DayHeaderItem(item: InboxListItem.DayHeader, isFirst: Boolean, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    SectionHeader(
        title = dayLabel(item.epochDay),
        modifier = modifier.padding(
            top = if (isFirst) tokens.spacing.xs else tokens.spacing.sectionGap,
            bottom = tokens.spacing.headerGap,
        ),
    )
}

private fun InboxListItem.listKey(): String = when (this) {
    is InboxListItem.DayHeader -> "day-$epochDay"
    is InboxListItem.NotificationRow -> notification.id
}

private fun InboxListItem.listContentType(): String = when (this) {
    is InboxListItem.DayHeader -> "day"
    is InboxListItem.NotificationRow -> "notification"
}

/** What the list needs to draw and drive multi-select: the selected ids and the actions that change them. */
internal data class InboxSelectionActions(
    val selectedIds: Set<String>,
    val isSelecting: Boolean,
    val onClick: (NotificationItem) -> Unit,
    val onLongClick: (NotificationItem) -> Unit,
    val onRunSelectionToggled: (List<NotificationItem>) -> Unit,
)

/**
 * Draws one list row according to its [RowPresentation]; hidden rows of a collapsed run take no space.
 * [runMembers] lazily lists the whole run, for selecting it from its summary row.
 */
@Composable
private fun RunAwareRow(
    notification: NotificationItem,
    presentation: RowPresentation,
    runMembers: () -> List<NotificationItem>,
    selection: InboxSelectionActions,
    onToggleRun: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    if (presentation.kind == RowKind.HIDDEN) return
    val spaced = modifier.padding(top = if (presentation.gapAbove) tokens.spacing.lg else tokens.spacing.none)
    val position = groupedRowPosition(presentation.hasRowAbove, presentation.hasRowBelow)
    val summaryPosition = groupedRowPosition(hasRowAbove = false, hasRowBelow = presentation.kind == RowKind.EXPANDED_FIRST)
    Column(modifier = spaced) {
        if (presentation.kind == RowKind.SUMMARY || presentation.kind == RowKind.EXPANDED_FIRST) {
            RunSummaryRow(
                latest = notification,
                earliest = presentation.earliest ?: notification,
                count = presentation.runCount,
                expanded = presentation.kind == RowKind.EXPANDED_FIRST,
                position = summaryPosition,
                onClick = {
                    if (selection.isSelecting) selection.onRunSelectionToggled(runMembers()) else onToggleRun(presentation.anchorId)
                },
                onLongClick = { selection.onRunSelectionToggled(runMembers()) },
                selected = if (selection.isSelecting) runMembers().all { it.id in selection.selectedIds } else null,
            )
        }
        if (presentation.kind != RowKind.SUMMARY) {
            InboxRow(
                notification = notification,
                position = if (presentation.kind == RowKind.PLAIN) GroupedRowPosition.Single else position,
                onClick = { selection.onClick(notification) },
                onLongClick = { selection.onLongClick(notification) },
                selected = if (selection.isSelecting) notification.id in selection.selectedIds else null,
            )
        }
    }
}
