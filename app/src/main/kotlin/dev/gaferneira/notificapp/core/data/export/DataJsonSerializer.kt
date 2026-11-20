package dev.gaferneira.notificapp.core.data.export

import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.ZoneId

/**
 * Streams [DataBrowserRow]s as a single well-formed JSON array to an [Appendable] (typically a
 * `Writer`/`BufferedWriter` wrapping the export sink). Stateless and pure Kotlin: callers write
 * [writeArrayStart], then [writeRows] once per streamed batch, then [writeArrayEnd] - never
 * buffering the full array in memory. Every batch after the first is assumed non-empty (the
 * repository slices a non-empty ID snapshot into fixed-size batches), so inter-batch commas need
 * only the batch index, not per-batch emptiness tracking.
 */
internal object DataJsonSerializer {

    private val json = Json { encodeDefaults = true }

    fun writeArrayStart(writer: Appendable) {
        writer.append("[")
    }

    fun writeArrayEnd(writer: Appendable) {
        writer.append("]")
    }

    /**
     * Append the JSON-object encoding of every row in [rows]. [isFirstBatch] must be true only for
     * the very first call after [writeArrayStart], so the leading element of the array isn't
     * preceded by a comma.
     */
    fun writeRows(
        writer: Appendable,
        rows: List<DataBrowserRow>,
        isFirstBatch: Boolean,
        zone: ZoneId = ZoneId.systemDefault(),
    ) {
        rows.forEachIndexed { index, row ->
            if (!isFirstBatch || index != 0) writer.append(",")
            writer.append(json.encodeToString(row.toDto(zone)))
        }
    }

    private fun DataBrowserRow.toDto(zone: ZoneId) = DataBrowserRowDto(
        valueId = valueId,
        executionId = executionId,
        ruleName = ruleName,
        packageName = packageName,
        appName = appName,
        fieldName = fieldName,
        fieldType = fieldType.name,
        valueText = valueText,
        valueNumber = valueNumber,
        valueDate = valueDate?.toString(),
        unit = unit,
        notificationTitle = notificationTitle,
        notificationContent = notificationContent,
        notificationId = notificationId,
        createdAt = formatTimestamp(createdAt, zone),
    )
}

/**
 * JSON wire shape for one exported row (`valueDate` is an ISO-8601 `yyyy-MM-dd` calendar day; `createdAt` is an ISO-8601 offset date-time). Deliberately separate from the domain [DataBrowserRow] (a
 * plain `String` `fieldType` rather than the enum) so the export file format doesn't silently
 * change if the domain model's shape or enum `@SerialName`s ever change.
 */
@Serializable
private data class DataBrowserRowDto(
    val valueId: String,
    val executionId: String,
    val notificationId: String?,
    val ruleName: String,
    val packageName: String,
    val appName: String,
    val fieldName: String,
    val fieldType: String,
    val valueText: String?,
    val valueNumber: Double?,
    val valueDate: String?,
    val unit: String?,
    val notificationTitle: String?,
    val notificationContent: String?,
    val createdAt: String,
)
