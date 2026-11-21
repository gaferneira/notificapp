package dev.gaferneira.notificapp.core.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.common.ADB_SHELL_PACKAGE
import dev.gaferneira.notificapp.domain.model.AppInfo
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.junit.Test as JUnit4Test

class InstalledAppsRepositoryImplTest {

    private val own = "dev.own"
    private val whatsapp = AppInfo("com.whatsapp", "WhatsApp")
    private val shell = AppInfo(ADB_SHELL_PACKAGE, "Shell (adb)")

    @Test
    fun `launcher apps are returned as is`() {
        selectableApps(listOf(whatsapp), shell, own, isDebugBuild = false) shouldBe listOf(whatsapp)
    }

    @Test
    fun `the adb shell package is added in debug builds only`() {
        selectableApps(listOf(whatsapp), shell, own, isDebugBuild = true) shouldBe listOf(whatsapp, shell)
        selectableApps(listOf(whatsapp), shell, own, isDebugBuild = false) shouldBe listOf(whatsapp)
    }

    @Test
    fun `blocked packages and the own package never appear`() {
        val blocked = listOf(
            "com.google.android.cellbroadcastreceiver",
            "com.android.cellbroadcastreceiver",
            "com.android.systemui",
            own,
        ).map { AppInfo(it, it) }

        selectableApps(blocked + whatsapp, null, own, isDebugBuild = true) shouldBe listOf(whatsapp)
    }

    @Test
    fun `duplicates are collapsed by package name`() {
        selectableApps(listOf(whatsapp, whatsapp, shell), shell, own, isDebugBuild = true) shouldBe listOf(whatsapp, shell)
    }
}

/** PackageManager-backed behavior (Robolectric, JUnit 4 runner): launcher presence is the only inclusion criterion. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InstalledAppsRepositoryImplLauncherTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun installLauncherApp(packageName: String, label: String, flags: Int) {
        val appInfo = ApplicationInfo().apply {
            this.packageName = packageName
            this.flags = flags
            nonLocalizedLabel = label
        }
        shadowOf(context.packageManager).installPackage(
            PackageInfo().apply {
                this.packageName = packageName
                applicationInfo = appInfo
            },
        )
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        shadowOf(context.packageManager).addResolveInfoForIntent(
            launcherIntent,
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    this.packageName = packageName
                    name = "$packageName.Main"
                    this.applicationInfo = appInfo
                }
            },
        )
    }

    @JUnit4Test
    fun `a never-updated system app with a launcher activity is selectable`(): Unit = runBlocking {
        installLauncherApp("com.samsung.android.messaging", "Messages", ApplicationInfo.FLAG_SYSTEM)

        val apps = InstalledAppsRepositoryImpl(context, Dispatchers.Unconfined).getInstalledApps()

        apps.map { it.packageName } shouldContain "com.samsung.android.messaging"
    }

    @JUnit4Test
    fun `a blocked system package with a launcher activity is still excluded`(): Unit = runBlocking {
        installLauncherApp("com.android.systemui", "System UI", ApplicationInfo.FLAG_SYSTEM)

        val apps = InstalledAppsRepositoryImpl(context, Dispatchers.Unconfined).getInstalledApps()

        apps.map { it.packageName } shouldNotContain "com.android.systemui"
    }
}
