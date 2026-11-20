package dev.gaferneira.notificapp.domain.model

import kotlinx.serialization.Serializable

/**
 * Plain description of what a backup contains (the `manifest.json` entry, always the first entry of
 * the archive so it can be previewed without reading the rest).
 *
 * @property formatVersion Version of the archive layout (not the encryption container)
 * @property appVersion `versionName` of the app that wrote the backup
 * @property dbSchemaVersion Room schema version the entity rows were written with
 * @property createdAt Epoch millis when the backup was created
 * @property includesHistory Whether notifications, rule executions and extracted values are included
 * @property counts Row/entry count per [BackupSection]
 */
@Serializable
data class BackupManifest(
    val formatVersion: Int,
    val appVersion: String,
    val dbSchemaVersion: Int,
    val createdAt: Long,
    val includesHistory: Boolean,
    val counts: Map<String, Int>,
) {
    fun count(section: BackupSection): Int = counts[section.key] ?: 0

    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

/** Things counted in a backup. [key] is the stable name used in `manifest.json`. */
enum class BackupSection(val key: String) {
    RULES("rules"),
    WEBHOOKS("webhooks"),
    SELECTED_APPS("selectedApps"),
    NOTIFICATIONS("notifications"),
    EXECUTIONS("executions"),
    EXTRACTED_VALUES("extractedValues"),
}

/**
 * What the optional history section would contain right now, for the "Include history" hint.
 * [approximateBytes] is a rough uncompressed estimate, shown as "about".
 */
data class BackupHistoryEstimate(
    val notifications: Int,
    val executions: Int,
    val extractedValues: Int,
    val approximateBytes: Long,
) {
    val isEmpty: Boolean get() = notifications == 0 && executions == 0 && extractedValues == 0
}

/** Rows handled so far out of the [total] for the current backup or restore. */
data class BackupProgress(val done: Long, val total: Long) {
    val fraction: Float get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}
