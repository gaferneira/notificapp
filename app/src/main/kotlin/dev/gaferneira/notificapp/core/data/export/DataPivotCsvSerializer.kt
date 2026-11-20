package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.core.data.export.DataCsvSerializer.CRLF
import dev.gaferneira.notificapp.core.data.export.DataCsvSerializer.escape
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import java.time.ZoneId

/**
 * Streams the records of ONE rule as a pivoted RFC-4180 CSV: one row per capture, one column per field.
 * Columns are `Timestamp, App, <field>[, <field> unit]..., Capture ID, Notification ID`. Numeric fields
 * (NUMBER/CURRENCY) are written as plain numbers so spreadsheets can sum them; their unit goes in a
 * separate column. Stateless and pure Kotlin like [DataCsvSerializer]: write the header once, then call
 * [writeRecords] per streamed batch. Cells share the long format's formula-injection escaping.
 */
internal object DataPivotCsvSerializer {

    fun writeHeader(writer: Appendable, columns: PivotColumns) {
        val header = buildList {
            add("Timestamp")
            add("App")
            columns.fieldNames.forEach { name ->
                add(name)
                if (name in columns.unitFields) add(unitColumnHeader(name))
            }
            add("Capture ID")
            add("Notification ID")
        }
        writer.append(header.joinToString(",") { escape(it) }).append(CRLF)
    }

    fun writeRecords(writer: Appendable, records: List<DataRecord>, columns: PivotColumns, zone: ZoneId = ZoneId.systemDefault()) {
        records.forEach { record ->
            val byName = record.fields.byName()
            val cells = buildList {
                add(formatTimestamp(record.createdAt, zone))
                add(record.appName)
                columns.fieldNames.forEach { name ->
                    val field = byName[name]
                    add(field?.cellText().orEmpty())
                    if (name in columns.unitFields) add(field?.unit.orEmpty())
                }
                add(record.executionId)
                add(record.notificationId.orEmpty())
            }
            writer.append(cells.joinToString(",") { escape(it) }).append(CRLF)
        }
    }

    private fun DataRecordField.cellText(): String = if (type.isNumeric() && valueNumber != null) {
        plainNumber(valueNumber)
    } else {
        valueText ?: valueNumber?.let(::plainNumber) ?: valueDate?.toString() ?: ""
    }
}
