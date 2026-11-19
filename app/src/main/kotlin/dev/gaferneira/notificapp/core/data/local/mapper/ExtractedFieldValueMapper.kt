package dev.gaferneira.notificapp.core.data.local.mapper

import dev.gaferneira.notificapp.core.data.local.entity.ExtractedFieldValueEntity
import dev.gaferneira.notificapp.core.extraction.ExtractedValueParser
import dev.gaferneira.notificapp.core.extraction.UnitResolver
import dev.gaferneira.notificapp.domain.model.ExtractedFieldValue
import dev.gaferneira.notificapp.domain.model.RuleField
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Mapper functions for converting between ExtractedFieldValue domain models and database entities.
 *
 * Decoding policy: the `field_type` snapshot of a stored value with an unknown name falls back to
 * [RuleField.FieldType.STRING] (the value text is still shown).
 */
internal object ExtractedFieldValueMapper {

    /**
     * Convert an ExtractedFieldValue domain model to an entity.
     *
     * @param domain The domain model
     * @return The database entity
     */
    fun toEntity(domain: ExtractedFieldValue): ExtractedFieldValueEntity = ExtractedFieldValueEntity(
        id = domain.id,
        ruleExecutionId = domain.ruleExecutionId,
        ruleFieldId = domain.ruleFieldId,
        fieldName = domain.fieldName,
        fieldType = domain.fieldType.name,
        valueText = domain.valueText,
        valueNumber = domain.valueNumber,
        valueEpochDay = domain.valueDate?.toEpochDay(),
        valueUnit = domain.unit,
    )

    /**
     * Convert an ExtractedFieldValueEntity to a domain model.
     *
     * @param entity The database entity
     * @return The domain model
     */
    fun toDomain(entity: ExtractedFieldValueEntity): ExtractedFieldValue = ExtractedFieldValue(
        id = entity.id,
        ruleExecutionId = entity.ruleExecutionId,
        ruleFieldId = entity.ruleFieldId,
        fieldName = entity.fieldName,
        fieldType = RuleFieldMapper.fieldTypeFromStorage(entity.fieldType),
        valueText = entity.valueText,
        valueNumber = entity.valueNumber,
        valueDate = entity.valueEpochDay?.let(LocalDate::ofEpochDay),
        unit = entity.valueUnit,
    )

    /**
     * Convert extracted data from a rule execution into typed field value entities.
     *
     * @param executionId The rule execution ID
     * @param extractedData Map of field IDs to extracted string values
     * @param fields List of field definitions with their types
     * @param referenceMillis When the notification was captured; used to infer the year of yearless dates (defaults to now)
     * @param zone Zone used only to read an epoch-millis input as a calendar day; parsed date strings are zone-independent
     * @return List of entities with properly typed values
     */
    fun fromExtractedData(
        executionId: String,
        extractedData: Map<String, String>,
        fields: List<RuleField>,
        zone: ZoneId = ZoneId.systemDefault(),
        referenceMillis: Long? = null,
    ): List<ExtractedFieldValueEntity> {
        val referenceDate = referenceMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: LocalDate.now(zone)
        return extractedData.mapNotNull { (fieldId, stringValue) ->
            val field = fields.find { it.id == fieldId } ?: return@mapNotNull null
            createEntity(executionId, field, stringValue, zone, referenceDate)
        }
    }

    /**
     * Create a single entity with properly typed value based on field type.
     */
    private fun createEntity(
        executionId: String,
        field: RuleField,
        stringValue: String,
        zone: ZoneId,
        referenceDate: LocalDate,
    ): ExtractedFieldValueEntity = when (field.fieldType) {
        RuleField.FieldType.NUMBER -> {
            val unit = UnitResolver.resolveUnit(field, stringValue)
            // A measurement ("12.345 km") reads a single dot as a decimal point; counters ("1.250 steps") as thousands
            val number = ExtractedValueParser.parseNumber(stringValue, ExtractedValueParser.dotIsDecimal(unit))
            ExtractedFieldValueEntity(
                id = UUID.randomUUID().toString(),
                ruleExecutionId = executionId,
                ruleFieldId = field.id,
                fieldName = field.name,
                fieldType = field.fieldType.name,
                valueText = stringValue,
                valueNumber = number,
                valueEpochDay = null,
                valueUnit = unit,
            )
        }

        RuleField.FieldType.DATE -> {
            // Epoch millis (read in [zone]), or a detected date string; stored as a zone-independent epoch day, otherwise text only
            val date = ExtractedValueParser.parseDate(stringValue, zone, referenceDate)
            ExtractedFieldValueEntity(
                id = UUID.randomUUID().toString(),
                ruleExecutionId = executionId,
                ruleFieldId = field.id,
                fieldName = field.name,
                fieldType = field.fieldType.name,
                valueText = stringValue,
                valueNumber = null,
                valueEpochDay = date?.toEpochDay(),
            )
        }

        RuleField.FieldType.CURRENCY -> {
            // Extract numeric value from currency string (e.g., "153.50 kr" -> 153.50)
            val number = ExtractedValueParser.parseNumber(stringValue)
            ExtractedFieldValueEntity(
                id = UUID.randomUUID().toString(),
                ruleExecutionId = executionId,
                ruleFieldId = field.id,
                fieldName = field.name,
                fieldType = field.fieldType.name,
                valueText = stringValue,
                valueNumber = number,
                valueEpochDay = null,
                valueUnit = UnitResolver.resolveUnit(field, stringValue),
            )
        }

        else -> { // STRING, BOOLEAN
            ExtractedFieldValueEntity(
                id = UUID.randomUUID().toString(),
                ruleExecutionId = executionId,
                ruleFieldId = field.id,
                fieldName = field.name,
                fieldType = field.fieldType.name,
                valueText = stringValue,
                valueNumber = null,
                valueEpochDay = null,
            )
        }
    }

    /**
     * Convert a list of domain models to entities.
     */
    fun toEntityList(domains: List<ExtractedFieldValue>): List<ExtractedFieldValueEntity> = domains.map { toEntity(it) }

    /**
     * Convert a list of entities to domain models.
     */
    fun toDomainList(entities: List<ExtractedFieldValueEntity>): List<ExtractedFieldValue> = entities.map { toDomain(it) }
}
