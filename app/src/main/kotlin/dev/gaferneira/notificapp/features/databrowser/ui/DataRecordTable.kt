package dev.gaferneira.notificapp.features.databrowser.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.features.databrowser.contract.tableColumnNames
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Column widths in touch-target units (48 each): the time column is two and a third, each field column three. */
private const val TIME_COLUMN_UNITS = 2.25f
private const val FIELD_COLUMN_UNITS = 3f

/**
 * Compact table of one rule's records: a fixed time column, then one column per field, one row per
 * capture, inside one card. Only the field columns scroll horizontally (one shared scroll state keeps
 * header and rows aligned while the time column stays put). Column widths scale with the font so large text
 * still fits. Rows alternate between the card and tile surfaces. Tapping a row opens the source notification.
 *
 * [baseColumns] are the rule's field names; names only found in loaded records are appended.
 */
@Composable
internal fun DataRecordTable(
    records: LazyPagingItems<DataRecord>,
    baseColumns: List<String>,
    onRecordClick: (DataRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val locale = LocalConfiguration.current.locales[0]
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val itemCount = records.itemCount
    val columns = remember(baseColumns, itemCount) { tableColumnNames(baseColumns, records.itemSnapshotList.items) }
    val horizontalScroll = rememberScrollState()
    val widths = TableWidths(
        time = tokens.sizes.minTouchTarget * TIME_COLUMN_UNITS * scale,
        field = tokens.sizes.minTouchTarget * FIELD_COLUMN_UNITS * scale,
    )
    val shape = RoundedCornerShape(tokens.radius.card)

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .border(tokens.border.hairline, tokens.colors.hairline, shape),
    ) {
        TableRow(
            time = { HeaderCell(stringResource(R.string.data_table_time_header), widths.time) },
            fields = { columns.forEach { HeaderCell(it, widths.field) } },
            scroll = horizontalScroll,
            modifier = Modifier.background(tokens.tileContainer),
        )
        HorizontalDivider(color = tokens.colors.hairline)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(count = itemCount, key = records.itemKey { it.executionId }) { index ->
                val record = records[index]
                if (record != null) {
                    val zebra = if (index % 2 == 0) tokens.colors.card else tokens.colors.canvas
                    DataTableRow(record, columns, widths, horizontalScroll, locale, zebra, onClick = { onRecordClick(record) })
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
    background: Color,
    onClick: () -> Unit,
) {
    val emptyValue = stringResource(R.string.data_row_value_empty)
    val time = remember(record.createdAt, locale) { formatTableTime(record.createdAt, locale) }
    val byName = remember(record) { record.fields.associateBy { it.name } }
    TableRow(
        time = { BodyCell(time, widths.time, TextAlign.Start, muted = true) },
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
        modifier = Modifier.background(background).clickable(onClick = onClick),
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
            .heightIn(min = NotificappTheme.tokens.sizes.minTouchTarget),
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
private fun HeaderCell(text: String, width: Dp) {
    val tokens = NotificappTheme.tokens
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = tokens.colors.textSecondary,
        textAlign = TextAlign.Start,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(tokens.spacing.sm),
    )
}

@Composable
private fun BodyCell(text: String, width: Dp, align: TextAlign, muted: Boolean = false) {
    val tokens = NotificappTheme.tokens
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (muted) tokens.colors.textSecondary else tokens.colors.textPrimary,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(tokens.spacing.sm),
    )
}

private fun DataRecordField?.isNumeric(): Boolean = this?.type == RuleField.FieldType.NUMBER || this?.type == RuleField.FieldType.CURRENCY

/** Day, month and time of day in [locale]; the table has no room for the relative "yesterday" wording. */
private fun formatTableTime(epochMillis: Long, locale: Locale): String = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "dMMMjm"), locale).format(Date(epochMillis))
