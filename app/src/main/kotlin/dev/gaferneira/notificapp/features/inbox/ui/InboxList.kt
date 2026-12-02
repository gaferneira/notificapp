package dev.gaferneira.notificapp.features.inbox.ui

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
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.dayLabel
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem

/** What fills the area under the header: the load state of the paged list decides between list, skeleton, error and empty states. */
@Composable
internal fun InboxBody(
    notifications: LazyPagingItems<InboxListItem>,
    isNotificationListenerActive: Boolean,
    isFilteredOrSearching: Boolean,
    onClearFilters: () -> Unit,
    onNotificationClick: (String) -> Unit,
    onEnableAccessClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (notifications.loadState.refresh) {
        LoadState.Loading -> LoadingState(modifier)
        is LoadState.Error -> ErrorState(onRetry = { notifications.retry() }, modifier = modifier)
        is LoadState.NotLoading -> when {
            notifications.itemCount > 0 -> InboxList(
                notifications = notifications,
                onNotificationClick = onNotificationClick,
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
 * The paged list: a header opening each day and that day's rows drawn as one grouped card. Neighbours
 * are read with `peek`, which never triggers a page load, to pick each row's card position.
 */
@Composable
private fun InboxList(
    notifications: LazyPagingItems<InboxListItem>,
    onNotificationClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = tokens.spacing.lg),
    ) {
        items(
            count = notifications.itemCount,
            key = notifications.itemKey {
                when (it) {
                    is InboxListItem.DayHeader -> "day-${it.epochDay}"
                    is InboxListItem.NotificationRow -> it.notification.id
                }
            },
            contentType = notifications.itemContentType {
                when (it) {
                    is InboxListItem.DayHeader -> "day"
                    is InboxListItem.NotificationRow -> "notification"
                }
            },
        ) { index ->
            when (val item = notifications[index]) {
                is InboxListItem.DayHeader -> DayHeaderItem(item = item, isFirst = index == 0)
                is InboxListItem.NotificationRow -> InboxRow(
                    notification = item.notification,
                    position = groupedRowPosition(
                        hasRowAbove = index > 0 && notifications.peek(index - 1) is InboxListItem.NotificationRow,
                        hasRowBelow = index + 1 < notifications.itemCount && notifications.peek(index + 1) is InboxListItem.NotificationRow,
                    ),
                    onClick = { onNotificationClick(item.notification.id) },
                )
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
