package dev.gaferneira.notificapp.domain.repository

import dev.gaferneira.notificapp.domain.model.AppInfo

/**
 * The single source of "apps the user can pick" for both the monitored-apps screen and the rule
 * editor's app-scope picker, so a rule can never target an app that cannot be monitored.
 *
 * Contract: apps with a launcher activity (plus the adb shell package in debug builds only),
 * never a blocked package (see `core/common/BlockedPackages.kt`).
 */
interface InstalledAppsRepository {
    /** Selectable installed apps, in no guaranteed order. */
    suspend fun getInstalledApps(): List<AppInfo>
}
