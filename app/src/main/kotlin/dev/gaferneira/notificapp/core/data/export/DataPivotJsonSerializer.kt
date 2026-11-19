package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.ZoneId

/**
 * Streams the records of ONE rule as JSON objects, one per capture:
 * `{capturedAt, app, rule, captureId, notificationId, fields: {name: value}, units: {name: unit}}`.
 * `fields` lists every column of [PivotColumns] in order (missing values are `null`); numeric fields are
 * JSON numbers, dates ISO-8601 `yyyy-MM-dd` strings, everything else strings. `units` only has the
 * numeric fields that carry a unit in that record. Array brackets come from [DataJsonSerializer].
 */
internal object DataPivotJsonSerializer {

    private val json = Json

    /** Append every record of [records]; [isFirstBatch] is true only for the first call after the array start. */
    fun writeRecords(
        writer: Appendable,
        records: List<DataRecord>,
        columns: PivotColumns,
        isFirstBatch: Boolean,
        zone: ZoneId = ZoneId.systemDefault(),
    ) {
        records.forEachIndexed { index, record ->
            if (!isFirstBatch || index != 0) writer.append(",")
            writer.append(json.encodeToString(JsonObject.serializer(), record.toJson(columns, zone)))
        }
    }

    private fun DataRecord.toJson(columns: PivotColumns, zone: ZoneId): JsonObject {
        val byName = fields.byName()
        return buildJsonObject {
            put("capturedAt", formatTimestamp(createdAt, zone))
            put("app", appName)
            put("rule", ruleName)
            put("captureId", executionId)
            put("notificationId", notificationId)
            put("fields", buildJsonObject { columns.fieldNames.forEach { put(it, byName[it].toJsonValue()) } })
            put(
                "units",
                buildJsonObject {
                    columns.fieldNames.forEach { name ->
                        byName[name]?.unit?.takeIf { it.isNotBlank() && byName.getValue(name).type.isNumeric() }?.let { put(name, it) }
                    }
                },
            )
        }
    }

    private fun DataRecordField?.toJsonValue(): JsonElement = when {
        this == null -> JsonNull
        type.isNumeric() && valueNumber != null -> JsonPrimitive(valueNumber)
        valueText != null -> JsonPrimitive(valueText)
        valueNumber != null -> JsonPrimitive(valueNumber)
        valueDate != null -> JsonPrimitive(valueDate.toString())
        else -> JsonNull
    }
}
