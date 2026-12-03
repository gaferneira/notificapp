package dev.gaferneira.notificapp.core.data.repository

import android.database.SQLException
import androidx.room.withTransaction
import dev.gaferneira.notificapp.core.backup.BackupCrypto
import dev.gaferneira.notificapp.core.backup.BackupFailure
import dev.gaferneira.notificapp.core.common.asResult
import dev.gaferneira.notificapp.core.common.toFailureResult
import dev.gaferneira.notificapp.core.data.backup.BackupArchive
import dev.gaferneira.notificapp.core.data.backup.RulesSection
import dev.gaferneira.notificapp.core.data.backup.SettingsSection
import dev.gaferneira.notificapp.core.data.backup.readJson
import dev.gaferneira.notificapp.core.data.backup.readJsonArray
import dev.gaferneira.notificapp.core.data.backup.writeJson
import dev.gaferneira.notificapp.core.data.backup.writeJsonArray
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.dao.BackupDao
import dev.gaferneira.notificapp.core.data.local.entity.ExtractedFieldValueEntity
import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleExecutionEntity
import dev.gaferneira.notificapp.core.data.local.entity.SelectedAppEntity
import dev.gaferneira.notificapp.core.data.local.entity.WebhookEntity
import dev.gaferneira.notificapp.core.data.preferences.UserPreferencesLocalDataSource
import dev.gaferneira.notificapp.core.di.AppVersionName
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.domain.model.BackupEnvelope
import dev.gaferneira.notificapp.domain.model.BackupHint
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.domain.model.BackupProgress
import dev.gaferneira.notificapp.domain.model.BackupProtection
import dev.gaferneira.notificapp.domain.model.BackupSection
import dev.gaferneira.notificapp.domain.repository.BackupRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer
import timber.log.Timber
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject

/**
 * [BackupRepository] over Room + DataStore. The archive is a zip (see [BackupArchive]) written
 * through [BackupCrypto], so plaintext never touches disk. Restore wipes and refills the database
 * inside one Room transaction: any failure (bad entry, constraint violation, GCM authentication
 * error in a later chunk) rolls everything back.
 */
internal class BackupRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val dao: BackupDao,
    private val preferences: UserPreferencesLocalDataSource,
    private val crypto: BackupCrypto,
    @AppVersionName private val appVersionName: String,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun estimateHistory(): Result<BackupHistoryEstimate> = withContext(ioDispatcher) {
        dbCatching("Failed to estimate backup history") {
            val notifications = dao.notificationCount()
            val executions = dao.executionCount()
            val values = dao.extractedValueCount()
            BackupHistoryEstimate(
                notifications = notifications,
                executions = executions,
                extractedValues = values,
                approximateBytes = notifications * BYTES_PER_NOTIFICATION + executions * BYTES_PER_EXECUTION + values * BYTES_PER_VALUE,
            )
        }
    }

    override suspend fun createBackup(
        output: OutputStream,
        protection: BackupProtection,
        includeHistory: Boolean,
        onProgress: (BackupProgress) -> Unit,
    ): Result<BackupManifest> = withContext(ioDispatcher) {
        backupCatching("Failed to create backup") {
            val stream = openOutputStream(output, protection)
            val manifest = buildManifest(includeHistory)
            val progress = ProgressTracker(manifest.counts.values.sumOf { it.toLong() }, onProgress)
            ZipOutputStream(stream).use { zip ->
                zip.writeJson(BackupArchive.MANIFEST, manifest, BackupManifest.serializer())
                writeConfiguration(zip, progress)
                if (includeHistory) writeHistory(zip, progress)
            }
            manifest
        }
    }

    override suspend fun readEnvelope(input: InputStream): Result<BackupEnvelope> = withContext(ioDispatcher) {
        backupCatching("Failed to read backup header") { crypto.readEnvelope(input) }
    }

    override suspend fun inspectBackup(input: InputStream, password: String?): Result<BackupManifest> = withContext(ioDispatcher) {
        backupCatching("Failed to inspect backup") {
            withArchive(input, password) { _, zip -> readManifest(zip) }
        }
    }

    override suspend fun restoreBackup(
        input: InputStream,
        password: String?,
        restoreHistory: Boolean,
        onProgress: (BackupProgress) -> Unit,
    ): Result<BackupManifest> = withContext(ioDispatcher) {
        backupCatching("Failed to restore backup") {
            withArchive(input, password) { plain, zip ->
                val manifest = readManifest(zip)
                val withHistory = restoreHistory && manifest.includesHistory
                val progress = ProgressTracker(expectedRows(manifest, withHistory), onProgress)
                var restoredPreferences: SettingsSection? = null
                database.withTransaction {
                    wipe()
                    restoredPreferences = readEntries(zip, withHistory, progress)
                    // The zip reader can stop before the last chunk; read to the end so every chunk's tag is verified before commit.
                    plain.drain()
                }
                restoredPreferences?.let { applyPreferences(it) }
                manifest
            }
        }
    }

    // --- create ---

    /** Validates the hint first so nothing is written for a rejected one; the caller deletes the half-written file otherwise. */
    private fun openOutputStream(output: OutputStream, protection: BackupProtection): OutputStream = when (protection) {
        BackupProtection.None -> crypto.plainStream(output)
        is BackupProtection.Password -> {
            BackupHint.validate(protection.hint, protection.password)?.let {
                output.close()
                throw BackupFailure.InvalidHint(it)
            }
            crypto.encryptingStream(output, protection.password.toCharArray(), BackupHint.normalize(protection.hint))
        }
    }

    private suspend fun buildManifest(includeHistory: Boolean): BackupManifest {
        val counts = mutableMapOf(
            BackupSection.RULES.key to dao.ruleCount(),
            BackupSection.WEBHOOKS.key to dao.webhookCount(),
            BackupSection.SELECTED_APPS.key to dao.selectedAppCount(),
        )
        if (includeHistory) {
            counts[BackupSection.NOTIFICATIONS.key] = dao.notificationCount()
            counts[BackupSection.EXECUTIONS.key] = dao.executionCount()
            counts[BackupSection.EXTRACTED_VALUES.key] = dao.extractedValueCount()
        }
        return BackupManifest(
            formatVersion = BackupManifest.CURRENT_FORMAT_VERSION,
            appVersion = appVersionName,
            dbSchemaVersion = AppDatabase.CURRENT_VERSION,
            createdAt = System.currentTimeMillis(),
            includesHistory = includeHistory,
            counts = counts,
        )
    }

    private suspend fun writeConfiguration(zip: ZipOutputStream, progress: ProgressTracker) {
        val webhooks = dao.webhooks()
        zip.writeJson(BackupArchive.WEBHOOKS, webhooks, ListSerializer(serializer<WebhookEntity>()))
        progress.advance(webhooks.size)

        val rules = RulesSection(dao.rules(), dao.ruleTargetApps(), dao.ruleConditions(), dao.ruleActions(), dao.ruleFields())
        zip.writeJson(BackupArchive.RULES, rules, RulesSection.serializer())
        progress.advance(rules.rules.size)

        val apps = dao.selectedApps()
        zip.writeJson(BackupArchive.SELECTED_APPS, apps, ListSerializer(serializer<SelectedAppEntity>()))
        progress.advance(apps.size)

        val settings = SettingsSection(preferences.getUserPreferences().getOrThrow(), dao.suggestionDismissals())
        zip.writeJson(BackupArchive.SETTINGS, settings, SettingsSection.serializer())
    }

    private suspend fun writeHistory(zip: ZipOutputStream, progress: ProgressTracker) {
        var afterNotification = ""
        zip.writeJsonArray(BackupArchive.HISTORY_NOTIFICATIONS, serializer<NotificationEntity>()) {
            dao.notificationsAfter(afterNotification, BackupArchive.CHUNK_SIZE).also { chunk ->
                chunk.lastOrNull()?.let { afterNotification = it.id }
                progress.advance(chunk.size)
            }
        }
        var afterExecution = ""
        zip.writeJsonArray(BackupArchive.HISTORY_EXECUTIONS, serializer<RuleExecutionEntity>()) {
            dao.executionsAfter(afterExecution, BackupArchive.CHUNK_SIZE).also { chunk ->
                chunk.lastOrNull()?.let { afterExecution = it.id }
                progress.advance(chunk.size)
            }
        }
        var afterValue = ""
        zip.writeJsonArray(BackupArchive.HISTORY_EXTRACTED_VALUES, serializer<ExtractedFieldValueEntity>()) {
            dao.extractedValuesAfter(afterValue, BackupArchive.CHUNK_SIZE).also { chunk ->
                chunk.lastOrNull()?.let { afterValue = it.id }
                progress.advance(chunk.size)
            }
        }
    }

    // --- read / restore ---

    private inline fun <T> withArchive(input: InputStream, password: String?, block: (plain: InputStream, zip: ZipInputStream) -> T): T {
        val plain = crypto.openingStream(input, password?.toCharArray())
        return ZipInputStream(plain).use { block(plain, it) }
    }

    private fun InputStream.drain() {
        val buffer = ByteArray(DRAIN_BUFFER_BYTES)
        while (read(buffer) != -1) Unit
    }

    private fun readManifest(zip: ZipInputStream): BackupManifest {
        val first = zip.nextEntry
        if (first?.name != BackupArchive.MANIFEST) throw BackupFailure.Corrupt()
        val manifest = zip.readJson(BackupManifest.serializer())
        requireReadable(manifest)
        return manifest
    }

    private fun requireReadable(manifest: BackupManifest) {
        if (manifest.formatVersion > BackupManifest.CURRENT_FORMAT_VERSION) throw BackupFailure.UnsupportedFormatVersion(manifest.formatVersion)
        if (manifest.dbSchemaVersion > AppDatabase.CURRENT_VERSION) throw BackupFailure.UnsupportedSchemaVersion(manifest.dbSchemaVersion)
    }

    private fun expectedRows(manifest: BackupManifest, withHistory: Boolean): Long {
        val sections = BackupSection.entries.filter { withHistory || it in CONFIGURATION_SECTIONS }
        return sections.sumOf { manifest.count(it).toLong() }
    }

    private suspend fun wipe() {
        dao.deleteExtractedValues()
        dao.deleteExecutions()
        dao.deleteNotifications()
        dao.deleteWebhookDeliveries()
        dao.deleteRuleFields()
        dao.deleteRuleActions()
        dao.deleteRuleConditions()
        dao.deleteRuleTargetApps()
        dao.deleteRules()
        dao.deleteWebhooks()
        dao.deleteSelectedApps()
        dao.deleteSuggestionDismissals()
    }

    /** Inserts every known entry in archive order; returns the settings entry (applied after the commit). */
    private suspend fun readEntries(zip: ZipInputStream, withHistory: Boolean, progress: ProgressTracker): SettingsSection {
        var settings: SettingsSection? = null
        var entry = zip.nextEntry
        while (entry != null) {
            when (entry.name) {
                BackupArchive.SETTINGS -> settings = zip.readJson(SettingsSection.serializer()).also {
                    dao.insertSuggestionDismissals(it.suggestionDismissals)
                }
                BackupArchive.HISTORY_NOTIFICATIONS,
                BackupArchive.HISTORY_EXECUTIONS,
                BackupArchive.HISTORY_EXTRACTED_VALUES,
                -> if (withHistory) readHistoryEntry(entry.name, zip, progress)
                else -> readConfigurationEntry(entry.name, zip, progress)
            }
            entry = zip.nextEntry
        }
        return settings ?: throw BackupFailure.Corrupt()
    }

    /** Unknown entry names (from a future minor revision) are skipped. */
    private suspend fun readConfigurationEntry(name: String, zip: ZipInputStream, progress: ProgressTracker) {
        when (name) {
            BackupArchive.WEBHOOKS -> zip.readJson(ListSerializer(serializer<WebhookEntity>())).let {
                dao.insertWebhooks(it)
                progress.advance(it.size)
            }
            BackupArchive.RULES -> zip.readJson(RulesSection.serializer()).let {
                dao.insertRules(it.rules)
                dao.insertRuleTargetApps(it.targetApps)
                dao.insertRuleConditions(it.conditions)
                dao.insertRuleActions(it.actions)
                dao.insertRuleFields(it.fields)
                progress.advance(it.rules.size)
            }
            BackupArchive.SELECTED_APPS -> zip.readJson(ListSerializer(serializer<SelectedAppEntity>())).let {
                dao.insertSelectedApps(it)
                progress.advance(it.size)
            }
        }
    }

    private suspend fun readHistoryEntry(name: String, zip: ZipInputStream, progress: ProgressTracker) {
        when (name) {
            BackupArchive.HISTORY_NOTIFICATIONS -> insertChunks(zip.readJsonArray(serializer<NotificationEntity>()), progress, dao::insertNotifications)
            BackupArchive.HISTORY_EXECUTIONS -> insertChunks(zip.readJsonArray(serializer<RuleExecutionEntity>()), progress, dao::insertExecutions)
            BackupArchive.HISTORY_EXTRACTED_VALUES -> insertChunks(zip.readJsonArray(serializer<ExtractedFieldValueEntity>()), progress, dao::insertExtractedValues)
        }
    }

    private suspend fun <T> insertChunks(rows: Sequence<T>, progress: ProgressTracker, insert: suspend (List<T>) -> Unit) {
        for (chunk in rows.chunked(BackupArchive.CHUNK_SIZE)) {
            insert(chunk)
            progress.advance(chunk.size)
        }
    }

    private suspend fun applyPreferences(section: SettingsSection) {
        // monitoringPaused is a device-level kill switch, not a preference worth carrying over.
        val result = preferences.updateUserPreferences { current -> section.preferences.copy(monitoringPaused = current.monitoringPaused) }
        result.onFailure { Timber.w(it, "Backup restored, but its preferences could not be applied") }
    }

    private class ProgressTracker(private val total: Long, private val report: (BackupProgress) -> Unit) {
        private var done = 0L

        fun advance(rows: Int) {
            done += rows
            report(BackupProgress(done, total))
        }
    }

    private companion object {
        const val DRAIN_BUFFER_BYTES = 8192
        const val BYTES_PER_NOTIFICATION = 700L
        const val BYTES_PER_EXECUTION = 300L
        const val BYTES_PER_VALUE = 200L
        val CONFIGURATION_SECTIONS = setOf(BackupSection.RULES, BackupSection.WEBHOOKS, BackupSection.SELECTED_APPS)
    }
}

/**
 * Like [dbCatching] but keeps already-typed [BackupFailure]s and maps malformed content
 * (bad JSON, bad zip, rows violating the schema) to [BackupFailure.Corrupt] instead of an unknown error.
 */
@Suppress("TooGenericExceptionCaught") // authorized broad-catch boundary for backup I/O, same as dbCatching
private inline fun <T> backupCatching(operation: String, block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: BackupFailure) {
    e.asResult()
} catch (e: Exception) {
    Timber.e(e, operation)
    when (e) {
        is SerializationException, is ZipException, is SQLException -> BackupFailure.Corrupt(e).asResult()
        else -> e.toFailureResult()
    }
}
