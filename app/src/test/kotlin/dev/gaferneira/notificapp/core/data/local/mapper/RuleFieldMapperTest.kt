package dev.gaferneira.notificapp.core.data.local.mapper

import dev.gaferneira.notificapp.core.data.local.entity.RuleFieldEntity
import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test

/**
 * Verifies every [ExtractionMethod] round-trips through the `method_config` column via
 * `ExtractionMethodDto`, stored with the default `type` discriminator.
 */
class RuleFieldMapperTest {

    private val actionId = "action-1"

    private val methods: List<Pair<ExtractionMethod, String>> = listOf(
        ExtractionMethod.TextBetweenAnchors("from ", " to") to "text_between_anchors",
        ExtractionMethod.TextBetweenAnchors("from ", " to", ignoreCase = false) to "text_between_anchors",
        ExtractionMethod.TextBeforeKeyword("EUR", ignoreCase = false) to "text_before_keyword",
        ExtractionMethod.TextAfterKeyword("Total:", maxLength = 5, ignoreCase = false) to "text_after_keyword",
        ExtractionMethod.RegexPattern("(\\d+)", captureGroup = 2) to "regex",
        ExtractionMethod.TextAfterKeyword("Total:", maxLength = 12) to "text_after_keyword",
        ExtractionMethod.TextAfterKeyword("Total:") to "text_after_keyword",
        ExtractionMethod.TextBeforeKeyword("EUR") to "text_before_keyword",
        ExtractionMethod.LineExtraction(3) to "line_extraction",
        ExtractionMethod.SplitByDelimiter("|", 1) to "split_by_delimiter",
        ExtractionMethod.ContainsText(listOf("declined", "rejected"), ignoreCase = false) to "contains_text",
        ExtractionMethod.ContainsText(listOf("declined")) to "contains_text",
        ExtractionMethod.SmartAmountDetection() to "smart_amount",
        ExtractionMethod.SmartDateDetection() to "smart_date",
        ExtractionMethod.SmartCodeDetection to "smart_code",
        ExtractionMethod.SmartNumberDetection() to "smart_number",
        ExtractionMethod.SmartAmountDetection(occurrence = 2) to "smart_amount",
        ExtractionMethod.SmartDateDetection(occurrence = -1) to "smart_date",
        ExtractionMethod.SmartNumberDetection(occurrence = 3) to "smart_number",
        ExtractionMethod.SmartTimeDetection() to "smart_time",
        ExtractionMethod.SmartTimeDetection(occurrence = -1) to "smart_time",
    )

    private fun field(method: ExtractionMethod) = RuleField(
        id = "f1",
        name = "Amount",
        fieldType = RuleField.FieldType.CURRENCY,
        method = method,
        isRequired = true,
    )

    @Test
    fun `every extraction method round-trips through storage`() {
        methods.forEach { (method, _) ->
            val field = field(method)

            val loaded = RuleFieldMapper.toDomain(RuleFieldMapper.toEntity(field, actionId))

            loaded shouldBe field
        }
    }

    @Test
    fun `extraction source round-trips and is stored by name`() {
        ExtractionSource.entries.forEach { source ->
            val field = field(ExtractionMethod.LineExtraction(1)).copy(source = source)

            val entity = RuleFieldMapper.toEntity(field, actionId)

            entity.source shouldBe source.name
            RuleFieldMapper.toDomain(entity) shouldBe field
        }
    }

    @Test
    fun `unknown stored source falls back to CONTENT`() {
        val entity = RuleFieldMapper.toEntity(field(ExtractionMethod.LineExtraction(1)), actionId).copy(source = "BANANA")

        RuleFieldMapper.toDomain(entity).source shouldBe ExtractionSource.CONTENT
    }

    @Test
    fun `stored payload is discriminated by type only, with no classType`() {
        methods.forEach { (method, discriminator) ->
            val entity = RuleFieldMapper.toEntity(field(method), actionId)

            entity.methodConfig shouldContain "\"type\":\"$discriminator\""
            entity.methodConfig shouldNotContain "classType"
            entity.actionId shouldBe actionId
        }
    }

    @Test
    fun `an unknown method type is skipped from the list instead of failing the rule load`() {
        val known = RuleFieldMapper.toEntity(field(ExtractionMethod.RegexPattern("\\d+")), actionId)
        val unknown = known.copy(id = "f-future", methodConfig = """{"type":"from_the_future","x":1}""")
        val malformed = known.copy(id = "f-broken", methodConfig = "not json")

        val loaded = RuleFieldMapper.toDomainList(listOf(unknown, known, malformed))

        loaded.map { it.id } shouldBe listOf("f1")
    }

    @Test
    fun `fields stored with the removed fixed-position and json-path methods are skipped`() {
        val known = RuleFieldMapper.toEntity(field(ExtractionMethod.SmartAmountDetection()), actionId)
        val fixed = known.copy(id = "f-fixed", methodConfig = """{"type":"fixed_position","startIndex":0,"endIndex":5}""")
        val json = known.copy(id = "f-json", methodConfig = """{"type":"json_path","path":"$.a"}""")

        RuleFieldMapper.toDomainList(listOf(fixed, known, json)).map { it.id } shouldBe listOf("f1")
    }

    @Test
    fun `smart methods stored without an occurrence decode as Auto`() {
        val base = RuleFieldMapper.toEntity(field(ExtractionMethod.SmartAmountDetection()), actionId)

        listOf(
            """{"type":"smart_amount"}""" to ExtractionMethod.SmartAmountDetection(),
            """{"type":"smart_date"}""" to ExtractionMethod.SmartDateDetection(),
            """{"type":"smart_number"}""" to ExtractionMethod.SmartNumberDetection(),
            """{"type":"smart_time"}""" to ExtractionMethod.SmartTimeDetection(),
        ).forEach { (stored, expected) ->
            RuleFieldMapper.toDomain(base.copy(methodConfig = stored)).method shouldBe expected
        }
    }

    @Test
    fun `payloads written with unknown extra keys still decode`() {
        val entity = RuleFieldEntity(
            id = "f1",
            actionId = actionId,
            name = "Code",
            fieldType = "STRING",
            methodConfig = """{"type":"regex","pattern":"(\\d+)","captureGroup":1,"extra":true}""",
        )

        RuleFieldMapper.toDomain(entity).method shouldBe ExtractionMethod.RegexPattern("(\\d+)")
    }
}
