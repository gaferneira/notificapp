package dev.gaferneira.notificapp.core.rulesharing.dto

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * Wire representation of the `RuleField` domain model. [fieldType] crosses the wire as a raw
 * string, same reasoning as [ConditionDto].
 */
@Serializable
data class FieldDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("fieldType") val fieldType: String,
    @SerialName("isRequired") val isRequired: Boolean = false,
    @SerialName("method") val method: ExtractionMethodDto,
    @SerialName("unit") val unit: String? = null,
    @SerialName("source") val source: String? = null,
)

/**
 * Wire representation of `RuleField.ExtractionMethod`. Each variant declares only its own fields
 * (no redundant `type` property) - the sealed class's `type` discriminator alone tags the variant
 * on the wire. Domain `ExtractionMethod` subtypes redeclare `type` as a real property, which
 * collides with kotlinx's default JSON class discriminator and made `RuleJsonCodec.encode()`
 * throw for every extraction method except the two zero-argument "smart" ones - undetected because
 * no existing test encoded a field using any other method. This DTO layer fixes that.
 */
@Serializable
sealed class ExtractionMethodDto {

    @Serializable
    @SerialName("text_between_anchors")
    data class TextBetweenAnchors(
        @SerialName("startAnchor") val startAnchor: String,
        @SerialName("endAnchor") val endAnchor: String,
        @SerialName("ignoreCase") val ignoreCase: Boolean = true,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("regex")
    data class RegexPattern(
        @SerialName("pattern") val pattern: String,
        @SerialName("captureGroup") val captureGroup: Int = 1,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("text_after_keyword")
    data class TextAfterKeyword(
        @SerialName("keyword") val keyword: String,
        @SerialName("maxLength") val maxLength: Int? = null,
        @SerialName("ignoreCase") val ignoreCase: Boolean = true,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("text_before_keyword")
    data class TextBeforeKeyword(
        @SerialName("keyword") val keyword: String,
        @SerialName("ignoreCase") val ignoreCase: Boolean = true,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("line_extraction")
    data class LineExtraction(
        @SerialName("lineNumber") val lineNumber: Int,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("split_by_delimiter")
    data class SplitByDelimiter(
        @SerialName("delimiter") val delimiter: String,
        @SerialName("takeIndex") val takeIndex: Int,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("contains_text")
    data class ContainsText(
        @SerialName("terms") val terms: List<String>,
        @SerialName("ignoreCase") val ignoreCase: Boolean = true,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("smart_amount")
    data class SmartAmountDetection(
        @SerialName("occurrence") val occurrence: Int? = null,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("smart_date")
    data class SmartDateDetection(
        @SerialName("occurrence") val occurrence: Int? = null,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("smart_number")
    data class SmartNumberDetection(
        @SerialName("occurrence") val occurrence: Int? = null,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("smart_time")
    data class SmartTimeDetection(
        @SerialName("occurrence") val occurrence: Int? = null,
    ) : ExtractionMethodDto()

    @Serializable
    @SerialName("smart_code")
    data object SmartCodeDetection : ExtractionMethodDto()

    /**
     * Stand-in for any `type` this build cannot decode: a removed method (`fixed_position`,
     * `json_path`) or one from a newer app. [UnsupportedExtractionMethodSerializer] produces it for
     * every unrecognized `type`; the wire mapper then drops the field instead of failing the import.
     */
    @Serializable
    @SerialName("unsupported")
    data object Unsupported : ExtractionMethodDto()
}

/** Maps every unrecognized method `type` to [ExtractionMethodDto.Unsupported], discarding its payload. */
internal object UnsupportedExtractionMethodSerializer : DeserializationStrategy<ExtractionMethodDto> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("UnsupportedExtractionMethod")

    override fun deserialize(decoder: Decoder): ExtractionMethodDto {
        (decoder as? JsonDecoder)?.decodeJsonElement()
        return ExtractionMethodDto.Unsupported
    }
}

/** Json module that makes unknown extraction method types decode as [ExtractionMethodDto.Unsupported]. */
internal val extractionMethodFallbackModule = SerializersModule {
    polymorphic(ExtractionMethodDto::class) {
        defaultDeserializer { UnsupportedExtractionMethodSerializer }
    }
}
