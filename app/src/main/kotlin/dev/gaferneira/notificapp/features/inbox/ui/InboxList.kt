package dev.gaferneira.notificapp.features.inbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import dev.gaferneira.notificapp.core.designsystem.component.FilterEmptyState
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.app.AppIcon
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
 * The paged list: a header opening each day, then each run of consecutive same-app notifications under
 * an app header and drawn as one grouped card. Neighbours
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
            key = notifications.itemKey { it.listKey() },
            contentType = notifications.itemContentType { it.listContentType() },
        ) { index ->
            when (val item = notifications[index]) {
                is InboxListItem.DayHeader -> DayHeaderItem(item = item, isFirst = index == 0)
                is InboxListItem.AppRunHeader -> AppRunHeaderItem(
                    item = item,
                    followsRow = index > 0 && notifications.peek(index - 1) is InboxListItem.NotificationRow,
                )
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

/** Opens a run of consecutive notifications from one app: its small icon and name above the run's card. */
@Composable
private fun AppRunHeaderItem(item: InboxListItem.AppRunHeader, followsRow: Boolean, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (followsRow) tokens.spacing.lg else tokens.spacing.none, bottom = tokens.spacing.sm)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(packageName = item.packageName, appName = item.appName, size = tokens.sizes.iconSmall)
        Text(
            text = item.appName,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun InboxListItem.listKey(): String = when (this) {
    is InboxListItem.DayHeader -> "day-$epochDay"
    is InboxListItem.AppRunHeader -> "run-$anchorId"
    is InboxListItem.NotificationRow -> notification.id
}

private fun InboxListItem.listContentType(): String = when (this) {
    is InboxListItem.DayHeader -> "day"
    is InboxListItem.AppRunHeader -> "run"
    is InboxListItem.NotificationRow -> "notification"
}
