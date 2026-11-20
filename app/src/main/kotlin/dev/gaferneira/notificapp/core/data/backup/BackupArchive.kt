package dev.gaferneira.notificapp.core.data.backup

import dev.gaferneira.notificapp.core.data.local.entity.RuleActionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleConditionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleFieldEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleTargetAppEntity
import dev.gaferneira.notificapp.core.data.local.entity.SuggestionDismissalEntity
import dev.gaferneira.notificapp.domain.model.preferences.UserPreferences
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.decodeToSequence
import kotlinx.serialization.json.encodeToStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Names and JSON helpers of the backup archive (the zip inside the encryption container). Rows are
 * serialized straight from the Room entities, so a restore reproduces IDs, active/dry-run state and
 * webhook secrets exactly; the manifest's `dbSchemaVersion` guards against entity shape drift.
 *
 * Entry order is part of the format: `manifest.json` first (previewable without reading the rest),
 * then webhooks, rules, selected apps, settings and the optional history entries (notifications
 * before executions before extracted values), which is the order restore inserts in (foreign keys).
 */
internal object BackupArchive {
    const val MANIFEST = "manifest.json"
    const val WEBHOOKS = "webhooks.json"
    const val RULES = "rules.json"
    const val SELECTED_APPS = "selected_apps.json"
    const val SETTINGS = "settings.json"
    const val HISTORY_NOTIFICATIONS = "history/notifications.json"
    const val HISTORY_EXECUTIONS = "history/executions.json"
    const val HISTORY_EXTRACTED_VALUES = "history/extracted_values.json"

    /** Rows per history chunk, both when reading from Room and when inserting on restore. */
    const val CHUNK_SIZE = 500

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}

/** `rules.json`: the rule rows and their child tables. */
@kotlinx.serialization.Serializable
internal data class RulesSection(
    val rules: List<RuleEntity>,
    val targetApps: List<RuleTargetAppEntity>,
    val conditions: List<RuleConditionEntity>,
    val actions: List<RuleActionEntity>,
    val fields: List<RuleFieldEntity>,
)

/** `settings.json`: user preferences plus the dismissed recurring-notification suggestions. */
@kotlinx.serialization.Serializable
internal data class SettingsSection(
    val preferences: UserPreferences,
    val suggestionDismissals: List<SuggestionDismissalEntity>,
)

internal inline fun ZipOutputStream.entry(name: String, write: (OutputStream) -> Unit) {
    putNextEntry(ZipEntry(name))
    write(this)
    closeEntry()
}

internal inline fun <reified T> ZipOutputStream.writeJson(name: String, value: T, serializer: KSerializer<T>) {
    entry(name) { BackupArchive.json.encodeToStream(serializer, value, it) }
}

/** Writes [name] as a JSON array, pulling elements from [nextChunk] (empty list = done) so nothing is held whole. */
internal inline fun <T> ZipOutputStream.writeJsonArray(
    name: String,
    serializer: KSerializer<T>,
    nextChunk: () -> List<T>,
) {
    entry(name) { out ->
        out.write('['.code)
        var first = true
        while (true) {
            val chunk = nextChunk()
            if (chunk.isEmpty()) break
            for (element in chunk) {
                if (!first) out.write(','.code)
                first = false
                BackupArchive.json.encodeToStream(serializer, element, out)
            }
        }
        out.write(']'.code)
    }
}

internal fun <T> ZipInputStream.readJson(serializer: KSerializer<T>): T = BackupArchive.json.decodeFromStream(serializer, this as InputStream)

/** Lazily decodes the current entry as a JSON array. The sequence must be consumed before the next entry is read. */
@OptIn(ExperimentalSerializationApi::class)
internal fun <T> ZipInputStream.readJsonArray(serializer: KSerializer<T>): Sequence<T> = BackupArchive.json.decodeToSequence(this as InputStream, serializer, DecodeSequenceMode.ARRAY_WRAPPED)
