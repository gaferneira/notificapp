package dev.gaferneira.notificapp.features.inbox.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.FilterEmptyState
import dev.gaferneira.notificapp.features.inbox.contract.InboxListItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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

/** "Today", "Yesterday", or a locale-aware "Mon, 30 Nov" (with the year when it is not this one). */
@Composable
private fun dayLabel(epochDay: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    val today = remember { LocalDate.now() }
    val day = LocalDate.ofEpochDay(epochDay)
    val todayLabel = stringResource(R.string.inbox_day_today)
    val yesterdayLabel = stringResource(R.string.inbox_day_yesterday)
    return remember(epochDay, locale, todayLabel, yesterdayLabel) { formatDayLabel(day, today, locale, todayLabel, yesterdayLabel) }
}

internal fun formatDayLabel(day: LocalDate, today: LocalDate, locale: Locale, todayLabel: String, yesterdayLabel: String): String = when (day) {
    today -> todayLabel
    today.minusDays(1) -> yesterdayLabel
    else -> {
        val skeleton = if (day.year == today.year) "EEEd MMM" else "EEEd MMM y"
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(day)
    }
}
