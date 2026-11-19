package dev.gaferneira.notificapp.features.databrowser.ui

import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.features.databrowser.contract.tableColumnNames
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TimeColumnWidth = 104.dp
private val FieldColumnWidth = 128.dp
private val CellPadding = 8.dp
private val MinRowHeight = 48.dp

/**
 * Compact table of one rule's records: a fixed time column, then one column per field, one row per
 * capture. Only the field columns scroll horizontally (one shared scroll state keeps header and rows
 * aligned while the time column stays put). Column widths scale with the font so large text still fits.
 * Tapping a row opens the source notification.
 *
 * [baseColumns] are the rule's field names; names only found in loaded records are appended.
 */
@Composable
fun DataRecordTable(
    records: LazyPagingItems<DataRecord>,
    baseColumns: List<String>,
    onRecordClick: (DataRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val itemCount = records.itemCount
    val columns = remember(baseColumns, itemCount) { tableColumnNames(baseColumns, records.itemSnapshotList.items) }
    val horizontalScroll = rememberScrollState()
    val widths = TableWidths(time = TimeColumnWidth * scale, field = FieldColumnWidth * scale)

    Column(modifier = modifier.fillMaxSize()) {
        TableRow(
            time = {
                HeaderCell(stringResource(R.string.data_table_time_header), widths.time, TextAlign.Start)
            },
            fields = { columns.forEach { HeaderCell(it, widths.field, TextAlign.Start) } },
            scroll = horizontalScroll,
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        )
        HorizontalDivider()
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(count = itemCount, key = records.itemKey { it.executionId }) { index ->
                val record = records[index]
                if (record != null) {
                    DataTableRow(record, columns, widths, horizontalScroll, locale, onClick = { onRecordClick(record) })
                    HorizontalDivider()
                }
            }
        }
    }
}

private data class TableWidths(val time: Dp, val field: Dp)

@Composable
private fun DataTableRow(
    record: DataRecord,
    columns: List<String>,
    widths: TableWidths,
    scroll: ScrollState,
    locale: Locale,
    onClick: () -> Unit,
) {
    val emptyValue = stringResource(R.string.data_row_value_empty)
    val time = remember(record.createdAt, locale) { formatTableTime(record.createdAt, locale) }
    val byName = remember(record) { record.fields.associateBy { it.name } }
    TableRow(
        time = { BodyCell(time, widths.time, TextAlign.Start) },
        fields = {
            columns.forEach { name ->
                val field = byName[name]
                BodyCell(
                    text = field?.let { formatDataValue(it, locale) } ?: emptyValue,
                    width = widths.field,
                    align = if (field.isNumeric()) TextAlign.End else TextAlign.Start,
                )
            }
        },
        scroll = scroll,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun TableRow(
    time: @Composable () -> Unit,
    fields: @Composable () -> Unit,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinRowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        time()
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scroll),
            verticalAlignment = Alignment.CenterVertically,
        ) { fields() }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(CellPadding),
    )
}

@Composable
private fun BodyCell(text: String, width: Dp, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(CellPadding),
    )
}

private fun DataRecordField?.isNumeric(): Boolean = this?.type == RuleField.FieldType.NUMBER || this?.type == RuleField.FieldType.CURRENCY

/** Day, month and time of day in [locale]; the table has no room for the relative "yesterday" wording. */
private fun formatTableTime(epochMillis: Long, locale: Locale): String = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "dMMMjm"), locale).format(Date(epochMillis))

private val previewColumns = listOf("Merchant", "Amount", "Date")

@Composable
private fun PreviewTable() {
    val records = flowOf(PagingData.from(listOf(previewRecord(), previewRecord().copy(executionId = "e2")))).collectAsLazyPagingItems()
    DataRecordTable(records = records, baseColumns = previewColumns, onRecordClick = {})
}

@Preview(showBackground = true, heightDp = 320)
@Composable
private fun DataRecordTablePreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) { PreviewTable() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 1.5f, heightDp = 320)
@Composable
private fun DataRecordTablePreviewDark() {
    NotificappTheme(darkTheme = true, dynamicColor = false) { PreviewTable() }
}
