package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.core.rulesharing.dto.RULE_EXPORT_SCHEMA_VERSION
import dev.gaferneira.notificapp.core.rulesharing.dto.RuleExportDto
import dev.gaferneira.notificapp.core.rulesharing.dto.extractionMethodFallbackModule
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.remapFieldIds
import dev.gaferneira.notificapp.domain.model.remapFieldReferences
import dev.gaferneira.notificapp.domain.model.withId
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Encodes/decodes a [Rule] to and from the versioned JSON wire format used for rule
 * export/import and the community rules gallery, via the DTO layer in `core/rulesharing/dto/`
 * (the canonical definition of the wire format - see `docs/rule-format.md`). Pure Kotlin, no I/O -
 * reading the source JSON (file, clipboard) and writing the imported [Rule] are the caller's
 * responsibility.
 */
object RuleJsonCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        serializersModule = extractionMethodFallbackModule
    }

    /**
     * Serialize [rule] to its shareable JSON representation.
     */
    fun encode(rule: Rule): String = json.encodeToString(rule.toDto())

    /**
     * Parse [source] into a [RuleImportResult], validating the envelope's schema version and that
     * the rule has a name. Returns [Result.failure] with a typed [RuleImportFailure] on any
     * problem - malformed JSON, an unsupported (newer) schema version, a blank name, or an
     * unrecognized condition/extraction method. Actions this app version doesn't recognize are
     * dropped rather than failing the import - see [RuleImportResult.skippedActions].
     *
     * Pass `requireName = false` to restore an in-progress editor draft, which may legitimately
     * still have a blank name.
     */
    fun decode(source: String, requireName: Boolean = true): Result<RuleImportResult> = runCatching {
        val export = try {
            json.decodeFromString<RuleExportDto>(source)
        } catch (e: SerializationException) {
            throw RuleImportFailure.InvalidFile(e)
        }
        if (export.schemaVersion > RULE_EXPORT_SCHEMA_VERSION) throw RuleImportFailure.UnsupportedSchemaVersion(export.schemaVersion)
        if (requireName && export.rule.name.isBlank()) throw RuleImportFailure.MissingName()
        export.toDomain()
    }

    /**
     * Prepare an imported [Rule] for local persistence: fresh IDs for the rule and every nested
     * condition/field/action (so importing the same file twice doesn't collide with itself),
     * reset timestamps, and force dry-run mode on - the "imported rules start in dry-run mode"
     * import-safety rule. The user reviews matches before trusting an imported rule to act on
     * real notifications.
     */
    fun Rule.withFreshIdentityForImport(): Rule {
        val now = System.currentTimeMillis()
        val fieldIds = actions.flatMap { it.fields }.associate { it.id to UUID.randomUUID().toString() }
        return copy(
            id = UUID.randomUUID().toString(),
            isActive = true,
            isDryRun = true,
            // Fields are re-id'd too, so conditions on extracted values and field tokens in action configs follow them
            conditions = conditions.map { it.remapFieldIds(fieldIds).withId(UUID.randomUUID().toString()) }.toImmutableList(),
            actions = actions.map { action ->
                action.remapFieldReferences(fieldIds).copy(
                    id = UUID.randomUUID().toString(),
                    fields = action.fields.map { it.copy(id = fieldIds.getValue(it.id)) }.toImmutableList(),
                )
            }.toImmutableList(),
            createdAt = now,
            updatedAt = now,
        )
    }
}
