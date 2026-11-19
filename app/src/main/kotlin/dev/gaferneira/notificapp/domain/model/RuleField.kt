package dev.gaferneira.notificapp.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Field to extract from a notification.
 */
@Immutable
data class RuleField(
    val id: String,
    val name: String,
    /** The type of data this field represents */
    val fieldType: FieldType = FieldType.STRING,
    /** The extraction method to use */
    val method: ExtractionMethod,
    /** Whether this field is required */
    val isRequired: Boolean = false,
    /**
     * Default unit of this field's quantity, e.g. an ISO 4217 code ("SEK") for CURRENCY or "km"/"GB"/"%"
     * for NUMBER. Used when the extracted text carries no unambiguous unit. Null for other types.
     */
    val defaultUnit: String? = null,
    /** Which part of the notification (title, content, or both) this field extracts from */
    val source: ExtractionSource = ExtractionSource.CONTENT,
) {
    /**
     * Enum representing the type of data a field can hold.
     */
    @Serializable
    enum class FieldType {
        @SerialName("string")
        STRING,

        @SerialName("number")
        NUMBER,

        @SerialName("date")
        DATE,

        @SerialName("currency")
        CURRENCY,

        @SerialName("boolean")
        BOOLEAN,
    }

    /**
     * Sealed class representing different extraction methods.
     */
    sealed class ExtractionMethod {
        /**
         * Extract text between two anchor strings.
         */
        data class TextBetweenAnchors(
            val startAnchor: String,
            val endAnchor: String,
            val ignoreCase: Boolean = true,
        ) : ExtractionMethod()

        /**
         * Extract using a regex pattern with capture groups.
         */
        data class RegexPattern(val pattern: String, val captureGroup: Int = 1) : ExtractionMethod()

        /**
         * Extract text after a specific keyword.
         */
        data class TextAfterKeyword(
            val keyword: String,
            val maxLength: Int? = null,
            val ignoreCase: Boolean = true,
        ) : ExtractionMethod()

        /**
         * Extract text before a specific keyword.
         */
        data class TextBeforeKeyword(val keyword: String, val ignoreCase: Boolean = true) : ExtractionMethod()

        /**
         * Extract a specific line by number.
         */
        data class LineExtraction(val lineNumber: Int) : ExtractionMethod()

        /**
         * Split text by delimiter and take the nth part.
         */
        data class SplitByDelimiter(val delimiter: String, val takeIndex: Int) : ExtractionMethod()

        /**
         * Yields "true" when any of [terms] occurs in the text and "false" otherwise (for BOOLEAN
         * fields). Blank terms are ignored.
         */
        data class ContainsText(val terms: List<String>, val ignoreCase: Boolean = true) : ExtractionMethod()

        /**
         * Smart detection for currency amounts. [occurrence] picks which candidate to return: null =
         * Auto (the transaction-amount heuristic), N >= 1 = the Nth in text order, -1 = the last.
         */
        data class SmartAmountDetection(val occurrence: Int? = null) : ExtractionMethod()

        /**
         * Smart detection for dates. [occurrence] as for [SmartAmountDetection].
         */
        data class SmartDateDetection(val occurrence: Int? = null) : ExtractionMethod()

        /**
         * Smart detection for a number followed by a known unit ("4.5 GB", "72%", "-4 °C"); falls back
         * to the first bare number. [occurrence] as for [SmartAmountDetection].
         */
        data class SmartNumberDetection(val occurrence: Int? = null) : ExtractionMethod()

        /**
         * Smart detection for a time of day ("3:30 PM", "15:30", "9pm", "21h30"); the value is the text
         * as written. [occurrence] picks which time: null = the first, N >= 1 the Nth, -1 the last.
         */
        data class SmartTimeDetection(val occurrence: Int? = null) : ExtractionMethod()

        /**
         * Smart detection for one-time / verification codes (OTP, PIN, 2FA codes).
         */
        data object SmartCodeDetection : ExtractionMethod()
    }
}
