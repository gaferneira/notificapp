package dev.gaferneira.notificapp.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Which part of a notification a [RuleField] extracts from.
 *
 * The same source drives runtime extraction and the rule editor preview, so a field behaves
 * identically in both.
 */
@Serializable
enum class ExtractionSource {
    /** The notification title only. */
    @SerialName("title")
    TITLE,

    /** The notification content (body) only. This is the default. */
    @SerialName("content")
    CONTENT,

    /** Title on the first line, content below it. Blank parts are omitted. */
    @SerialName("title_and_content")
    TITLE_AND_CONTENT,
}
