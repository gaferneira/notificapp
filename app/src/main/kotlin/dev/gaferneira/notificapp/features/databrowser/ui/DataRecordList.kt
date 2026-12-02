package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.FilterEmptyState
import dev.gaferneira.notificapp.core.designsystem.component.GroupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.dayLabel
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.features.databrowser.contract.DataListContent
import dev.gaferneira.notificapp.features.databrowser.contract.dataListContent
import dev.gaferneira.notificapp.features.databrowser.contract.epochDay
import dev.gaferneira.notificapp.features.databrowser.contract.groupsByDay
import dev.gaferneira.notificapp.features.databrowser.contract.recordGroupEdges
import timber.log.Timber
import java.time.ZoneId

/** What fills the area under the summary: the paging state decides between skeleton, error, empty states, cards and table. */
@Composable
internal fun DataRecordList(
    records: LazyPagingItems<DataRecord>,
    filter: DataBrowserFilter,
    tableColumns: List<String>?,
    onRecordClick: (DataRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onClearFilters: () -> Unit,
    onGoToRules: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val refresh = records.loadState.refresh
    when (dataListContent(refresh, records.itemCount, filter)) {
        DataListContent.Loading -> DataLoadingState(modifier)
        DataListContent.Error -> {
            (refresh as? LoadState.Error)?.error?.let { Timber.e(it, "Failed to load data records") }
            DataListError(onRetry = { records.retry() }, modifier = modifier)
        }
        DataListContent.FilterEmpty -> FilterEmptyState(onClearFilters = onClearFilters, modifier = modifier)
        DataListContent.NoData -> NoDataState(onGoToRules = onGoToRules, modifier = modifier)
        DataListContent.Records -> if (tableColumns != null) {
            DataRecordTable(records = records, baseColumns = tableColumns, onRecordClick = onRecordClick, modifier = modifier)
        } else {
            DataRecordCards(
                records = records,
                groupByDay = filter.sort.groupsByDay(),
                onRecordClick = onRecordClick,
                onDeleteRecord = onDeleteRecord,
                modifier = modifier,
            )
        }
    }
}

/**
 * The records as cards: under a date sort a header opens each day and that day's records are drawn as one
 * grouped card; under any other sort the records form a single group. Neighbours are read with `peek`, which
 * never triggers a page load, to pick each row's card position.
 */
@Composable
private fun DataRecordCards(
    records: LazyPagingItems<DataRecord>,
    groupByDay: Boolean,
    onRecordClick: (DataRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val zone = remember { ZoneId.systemDefault() }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = tokens.spacing.lg),
    ) {
        items(count = records.itemCount, key = records.itemKey { it.executionId }) { index ->
            val record = records[index]
            if (record != null) {
                val day = record.epochDay(zone)
                val edges = recordGroupEdges(
                    previousDay = if (index > 0) records.peek(index - 1)?.epochDay(zone) else null,
                    day = day,
                    nextDay = if (index + 1 < records.itemCount) records.peek(index + 1)?.epochDay(zone) else null,
                    groupByDay = groupByDay,
                )
                Column {
                    if (edges.startsDay) DayHeaderItem(epochDay = day, isFirst = index == 0)
                    DataRecordItem(
                        record = record,
                        position = groupedRowPosition(edges.hasRowAbove, edges.hasRowBelow),
                        onClick = { onRecordClick(record) },
                        onDelete = { onDeleteRecord(record.executionId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayHeaderItem(epochDay: Long, isFirst: Boolean, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    SectionHeader(
        title = dayLabel(epochDay),
        modifier = modifier.padding(
            top = if (isFirst) tokens.spacing.xs else tokens.spacing.sectionGap,
            bottom = tokens.spacing.headerGap,
        ),
    )
}

/**
 * A record that deletes (all of its values) on end-to-start swipe. Swiping isn't reachable with
 * assistive tech, so the same delete is also exposed as a custom accessibility action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DataRecordItem(record: DataRecord, position: GroupedRowPosition, onClick: () -> Unit, onDelete: () -> Unit) {
    val deleteLabel = stringResource(R.string.data_row_delete_cd)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (target == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(deleteLabel) {
                    onDelete()
                    true
                },
            )
        },
        enableDismissFromStartToEnd = false,
        backgroundContent = { SwipeDeleteBackground(dismissState) },
    ) {
        DataRecordRow(record = record, position = position, onClick = onClick)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeDeleteBackground(state: SwipeToDismissBoxState) {
    if (state.dismissDirection != SwipeToDismissBoxValue.EndToStart) return
    val tokens = NotificappTheme.tokens
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = tokens.spacing.xl),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}
