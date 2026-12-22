package dev.gaferneira.notificapp.e2e

import android.app.Notification
import android.app.NotificationManager
import android.provider.Settings
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.notification.action.opennotification.OPEN_NOTIFICATION_CHANNEL
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.LockedBehavior
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.RuleCondition
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Rule
import org.junit.Test
import dev.gaferneira.notificapp.domain.model.Rule as NotificationRule

/** Check 11 of docs/release/qa-automation.md. */
class OpenNotificationE2ETest {

    @get:Rule
    internal val e2e = E2eRule(requiresNoSecureLock = true)

    private val marker = QaFixture.newMarker()
    private val title = "QA Open notification $marker"
    private val openedText = "Opened $marker"
    private val opened = By.pkg(QaFixture.FIXTURE_PACKAGE).text(openedText)
    private val pinEntry = By.res(SYSTEM_UI, "pinEntry")
    private val ui get() = e2e.ui
    private var pinSetupAttempted = false

    @Test
    fun opensAutomaticallyFromHome() {
        activateRule(overlayAllowed = true)
        postAndLeaveFixture()

        ui.require(opened, openedText, E2eUi.CAPTURE_TIMEOUT_MS)
    }

    @Test
    fun opensOnlyAfterTappingAlert() {
        activateRule(overlayAllowed = false)
        postAndLeaveFixture()

        val manager = checkNotNull(e2e.targetContext.getSystemService(NotificationManager::class.java))
        ui.poll("the open notification alert for $marker", E2eUi.CAPTURE_TIMEOUT_MS) {
            manager.activeNotifications.any {
                it.notification.channelId == OPEN_NOTIFICATION_CHANNEL &&
                    it.notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() == title
            }
        }
        requireTargetStayedClosed()

        val alertTitle = ui.text(R.string.open_notification_prompt, QaFixture.FIXTURE_LABEL)
        val alertRow = By.res(SYSTEM_UI, "expandableNotificationRow").hasDescendant(alertTitle)
        e2e.fixture.inShade {
            ui.clickUntil({ ui.require(alertRow, "the Tap to open notification row") }, opened, openedText)
        }
    }

    @Test
    fun skipsWhileLocked() {
        activateRule(overlayAllowed = true, behavior = LockedBehavior.SKIP)
        postAndLock()

        ui.poll("the fixture notification to be posted while locked", E2eUi.CAPTURE_TIMEOUT_MS) {
            "Open notification ($marker) posted=true" in e2e.fixture.openEvents()
        }
        check(e2e.keyguard.isDeviceLocked) { "Device unlocked before checking the skip" }
        requireTargetStayedClosed()

        e2e.device.wakeUp()
        if (!e2e.device.wait(Until.hasObject(pinEntry), PIN_ENTRY_PROBE_MS)) {
            val x = e2e.device.displayWidth / 2
            val height = e2e.device.displayHeight
            check(e2e.device.swipe(x, height * 3 / 4, x, height / 4, 20)) { "Could not swipe to the PIN prompt" }
        }
        enterPin()
        ui.poll("the device to unlock") { !e2e.keyguard.isDeviceLocked }
        requireTargetStayedClosed()

        e2e.app.launch()
        e2e.app.openInbox()
        e2e.app.openNotificationDetail(marker)
        val action = ui.str(R.string.action_type_open_notification_label)
        val skipped = ui.str(R.string.notification_detail_outcome_skipped)
        ui.require(By.desc(ui.str(R.string.notification_detail_action_with_outcome, action, skipped)), "the recorded Skipped outcome")
    }

    @Test
    fun asksToUnlockThenOpens() {
        activateRule(overlayAllowed = true)
        postAndLock()

        ui.require(pinEntry, "the PIN prompt shown automatically", E2eUi.CAPTURE_TIMEOUT_MS)
        check(e2e.keyguard.isDeviceLocked) { "The PIN prompt appeared on an unlocked device" }
        check(openedText !in e2e.fixture.openEvents()) { "The target opened before entering the PIN" }
        enterPin()
        ui.require(opened, openedText, E2eUi.CAPTURE_TIMEOUT_MS)
    }

    @After
    fun restoreDevice() {
        try {
            if (pinSetupAttempted) {
                val result = e2e.fixture.shell("locksettings clear --old $PIN")
                check(!e2e.keyguard.isDeviceSecure) { "Could not clear the test PIN: $result" }
            }
        } finally {
            try {
                e2e.device.wakeUp()
                e2e.fixture.shell("wm dismiss-keyguard")
                ui.poll("keyguard to dismiss after cleanup") { !e2e.keyguard.isKeyguardLocked }
            } finally {
                setOverlayMode("default")
            }
        }
    }

    private fun activateRule(overlayAllowed: Boolean, behavior: LockedBehavior = LockedBehavior.ASK) {
        setOverlayMode(if (overlayAllowed) "allow" else "deny")
        ui.poll("the overlay app-op to take effect") { Settings.canDrawOverlays(e2e.targetContext) == overlayAllowed }
        e2e.app.launch()
        e2e.app.ensureFixtureMonitored()
        e2e.app.importAndActivate(
            NotificationRule(
                id = marker,
                name = "${NotificappRobot.RULE_NAME_PREFIX} open notification $marker",
                description = null,
                targetApps = persistentListOf(AppInfo(QaFixture.FIXTURE_PACKAGE, QaFixture.FIXTURE_LABEL)),
                conditions = persistentListOf(
                    RuleCondition.ContentMatchCondition("title", MatchingCondition.TITLE, MatchingOperator.EQUALS, listOf(title)),
                ),
                actions = persistentListOf(RuleAction.createOpenNotification("open", behavior)),
            ),
        )
    }

    private fun postAndLeaveFixture(delayMs: Long = POST_DELAY_MS) {
        e2e.fixture.postOpen(marker, title, "QA notification with an open target", delayMs)
        check(e2e.device.pressHome()) { "Could not press Home before the fixture posted" }
        ui.waitGone(By.pkg(QaFixture.FIXTURE_PACKAGE), "the fixture after pressing Home")
        check("Open notification ($marker) posted=true" !in e2e.fixture.openEvents()) { "The fixture posted before Home" }
    }

    private fun postAndLock() {
        pinSetupAttempted = true
        val result = e2e.fixture.shell("locksettings set-pin $PIN")
        check(e2e.keyguard.isDeviceSecure) { "Could not set the test PIN: $result" }

        postAndLeaveFixture(LOCKED_POST_DELAY_MS)
        e2e.device.sleep()
        ui.poll("the device to lock with the screen off") { e2e.keyguard.isDeviceLocked && !e2e.device.isScreenOn }
        check("Open notification ($marker) posted=true" !in e2e.fixture.openEvents()) { "The fixture posted before the device locked" }
    }

    private fun enterPin() {
        ui.require(pinEntry, "the System UI PIN entry")
        e2e.fixture.shell("input keyevent KEYCODE_1 KEYCODE_2 KEYCODE_3 KEYCODE_4 KEYCODE_ENTER")
    }

    private fun requireTargetStayedClosed() {
        check(!e2e.device.wait(Until.hasObject(opened), NO_OPEN_WINDOW_MS) && openedText !in e2e.fixture.openEvents()) {
            "The fixture target opened without the required interaction for $marker"
        }
    }

    private fun setOverlayMode(mode: String) {
        e2e.fixture.shell("appops set ${QaFixture.APP_PACKAGE} SYSTEM_ALERT_WINDOW $mode")
    }

    private companion object {
        const val PIN = "1234"
        const val SYSTEM_UI = "com.android.systemui"
        const val POST_DELAY_MS = 5_000L

        // Leaves time to go Home, turn the screen off and lock on a slow emulator.
        const val LOCKED_POST_DELAY_MS = 15_000L
        const val PIN_ENTRY_PROBE_MS = 1_000L
        const val NO_OPEN_WINDOW_MS = 3_000L
    }
}
