package dev.gaferneira.notificapp.core.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.BuildConfig
import dev.gaferneira.notificapp.core.common.ADB_SHELL_PACKAGE
import dev.gaferneira.notificapp.core.common.isBlockedPackage
import dev.gaferneira.notificapp.core.common.isDebugNotificationSource
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import dev.gaferneira.notificapp.domain.model.AppCategoryKey
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.repository.InstalledAppsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** PackageManager-backed [InstalledAppsRepository]: launcher apps minus blocked packages, plus adb shell in debug. */
internal class InstalledAppsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.Default) private val defaultDispatcher: CoroutineDispatcher,
) : InstalledAppsRepository {

    override suspend fun getInstalledApps(): List<AppInfo> = withContext(defaultDispatcher) {
        val packageManager = context.packageManager
        val launcherApps = queryLauncherPackages(packageManager)
            .distinct()
            .mapNotNull { packageName -> toSelectableApp(packageManager, packageName) }

        selectableApps(
            launcherApps = launcherApps,
            debugSource = debugNotificationSource(packageManager),
            ownPackage = context.packageName,
            isDebugBuild = BuildConfig.DEBUG,
        )
    }

    /**
     * Packages with a MAIN/LAUNCHER activity. Works on Android 11+ thanks to the `<queries>`
     * declaration in the manifest.
     */
    private fun queryLauncherPackages(packageManager: PackageManager): List<String> {
        val mainIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val resolveInfoList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(mainIntent, PackageManager.GET_META_DATA)
        }
        return resolveInfoList.mapNotNull { it.activityInfo?.packageName }
    }

    /**
     * Launcher presence is the only inclusion criterion, so preinstalled apps that were never updated
     * (OEM SMS, dialer...) are listed too. Null only when the package's [ApplicationInfo] can't be read.
     */
    private fun toSelectableApp(packageManager: PackageManager, packageName: String): AppInfo? {
        val applicationInfo = loadApplicationInfo(packageManager, packageName) ?: return null
        return AppInfo(
            packageName = packageName,
            name = applicationInfo.loadLabel(packageManager).toString().ifBlank { packageName },
            category = categoryFor(packageName),
        )
    }

    private fun loadApplicationInfo(packageManager: PackageManager, packageName: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /**
     * The adb shell package (no launcher icon, so the MAIN/LAUNCHER query never returns it) as an
     * [AppInfo], so adb-posted notifications can be monitored in debug builds. Only included by
     * [selectableApps] when the build is debug. See [isDebugNotificationSource].
     */
    private fun debugNotificationSource(packageManager: PackageManager): AppInfo? {
        if (!BuildConfig.DEBUG) return null
        val label = loadApplicationInfo(packageManager, ADB_SHELL_PACKAGE)
            ?.loadLabel(packageManager)?.toString()
            ?: ADB_SHELL_PACKAGE
        return AppInfo(packageName = ADB_SHELL_PACKAGE, name = "$label (adb)", category = null)
    }
}

private val CATEGORY_KEYWORDS: List<Pair<String, List<String>>> = listOf(
    AppCategoryKey.EMAIL to listOf("mail", "gmail", "outlook", "yahoo"),
    AppCategoryKey.MESSAGING to listOf("whatsapp", "telegram", "messenger", "slack", "discord"),
    AppCategoryKey.FINANCIAL to listOf("bank", "finance", "revolut", "paypal", "crypto"),
    AppCategoryKey.SHOPPING to listOf("shop", "amazon", "ebay", "aliexpress", "food", "deliver"),
    AppCategoryKey.TRANSPORT to listOf("uber", "lyft", "transport", "travel"),
)

private fun categoryFor(packageName: String): String? = CATEGORY_KEYWORDS
    .firstOrNull { (_, keywords) -> keywords.any { packageName.contains(it, ignoreCase = true) } }
    ?.first

/**
 * Pure selection rule shared by both app pickers: launcher apps, plus [debugSource] only when
 * [isDebugBuild] (see [isDebugNotificationSource]); blocked packages and [ownPackage] never appear
 * (see [isBlockedPackage]). De-duplicates by package name.
 */
internal fun selectableApps(
    launcherApps: List<AppInfo>,
    debugSource: AppInfo?,
    ownPackage: String,
    isDebugBuild: Boolean,
): List<AppInfo> {
    val candidates = if (debugSource != null && isDebugNotificationSource(debugSource.packageName, isDebugBuild)) {
        launcherApps + debugSource
    } else {
        launcherApps
    }
    return candidates
        .filterNot { isBlockedPackage(it.packageName, ownPackage) }
        .distinctBy { it.packageName }
}
