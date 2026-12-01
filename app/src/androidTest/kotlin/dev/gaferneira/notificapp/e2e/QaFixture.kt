package dev.gaferneira.notificapp.e2e

import android.app.Instrumentation
import android.content.Intent
import android.util.Log
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Assume.assumeTrue
import java.io.FileInputStream

/** Shell-level provisioning and driving of the separately installed `:qa-fixture` app ("Notificapp QA Fixture"). */
internal class QaFixture(private val instrumentation: Instrumentation, private val device: UiDevice, private val ui: E2eUi) {

    private val uiAutomation = instrumentation.uiAutomation

    /** Runs [command] with shell permissions and returns its combined output. */
    fun shell(command: String): String {
        val descriptor = uiAutomation.executeShellCommand(command)
        return FileInputStream(descriptor.fileDescriptor).use { it.readBytes().decodeToString() }.also {
            descriptor.close()
        }
    }

    /** Skips the test (JUnit assumption) with a clear message when the fixture app is not installed. */
    fun assumeInstalled() {
        val installed = shell("pm path $FIXTURE_PACKAGE").contains("package:")
        assumeTrue(
            "QA fixture ($FIXTURE_PACKAGE) is not installed; run `./gradlew :qa-fixture:installDebug` first",
            installed,
        )
    }

    /** Grants Notificapp's notification-listener access and POST_NOTIFICATIONS to both apps. Idempotent. */
    fun provision() {
        val listener = shell("cmd notification allow_listener $APP_PACKAGE/$LISTENER_CLASS")
        Log.i(TAG, "allow_listener: ${listener.trim()}")
        listOf(FIXTURE_PACKAGE, APP_PACKAGE).forEach { pkg ->
            val result = shell("pm grant $pkg android.permission.POST_NOTIFICATIONS")
            if (result.isNotBlank()) Log.w(TAG, "pm grant $pkg POST_NOTIFICATIONS: ${result.trim()}")
        }
    }

    fun postBank(marker: String, amount: String? = null, currency: String? = null, merchant: String? = null) {
        drive(
            marker,
            "action" to "post_bank",
            "marker" to marker,
            "amount" to amount,
            "currency" to currency,
            "merchant" to merchant,
        )
    }

    fun postControl(marker: String) {
        drive(marker, "action" to "post_bank", "variant" to "control", "marker" to marker)
    }

    fun clearNotifications() {
        val nonce = newMarker("CLR")
        drive(nonce, "action" to "clear", "marker" to nonce)
    }

    /**
     * Starts the fixture's launcher activity with String [extras] (nulls skipped) and waits until its status line
     * contains [expectedStatus].
     */
    private fun drive(expectedStatus: String, vararg extras: Pair<String, String?>) {
        val intent = Intent().setClassName(FIXTURE_PACKAGE, "$FIXTURE_PACKAGE.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        extras.forEach { (key, value) -> if (value != null) intent.putExtra(key, value) }
        instrumentation.context.startActivity(intent)
        // The fixture posts from onCreate/onNewIntent and reports in status_text; wait for it as the posted signal.
        ui.require(
            By.res(FIXTURE_PACKAGE, "status_text").textContains(expectedStatus),
            "fixture status mentioning '$expectedStatus'",
        )
        device.waitForIdle()
    }

    /** Opens the shade, runs [block], then closes it again (also when [block] throws). */
    fun <T> inShade(block: () -> T): T {
        check(device.openNotification()) { "Could not open the notification shade" }
        ui.require(By.res("com.android.systemui", "notification_stack_scroller"), "notification shade")
        try {
            return block()
        } finally {
            device.pressHome()
        }
    }

    companion object {
        const val TAG = "QaE2e"
        const val FIXTURE_PACKAGE = "dev.gaferneira.notificapp.qafixture"
        const val FIXTURE_LABEL = "Notificapp QA Fixture"
        const val APP_PACKAGE = "dev.gaferneira.notificapp"
        const val LISTENER_CLASS = "dev.gaferneira.notificapp.features.notification.NotificappListenerService"

        fun newMarker(prefix: String = "QA"): String = "$prefix-" + java.util.UUID.randomUUID().toString().take(MARKER_LENGTH).uppercase()

        private const val MARKER_LENGTH = 6
    }
}
