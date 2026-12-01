package dev.gaferneira.notificapp.e2e

import androidx.test.uiautomator.By
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.e2e.QaFixture.Companion.newMarker
import io.kotest.matchers.ints.shouldBeLessThan
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

/**
 * Check 2 of docs/release/qa-automation.md: dismiss with evidence.
 *
 * Flow: create a Dismiss rule from a bank alert through the editor, then post a matching bank alert and a
 * non-matching control with distinct markers. Only the matching alert may be gone from the shade (the control must
 * still be there, so a posting or permission failure cannot make the test pass), and Notificapp must record the
 * dismiss outcome on the matching notification's detail screen.
 */
class DismissWithEvidenceE2ETest {

    @get:Rule
    internal val e2e = E2eRule()

    @Test
    fun matchingAlertIsDismissedWithRecordedOutcome_whileControlStaysInShade() {
        // Given a Dismiss rule for the bank alert's title, created from a captured notification
        val ruleName = "${NotificappRobot.RULE_NAME_PREFIX} dismiss ${newMarker()}"
        val seedMarker = newMarker()
        e2e.app.launch()
        e2e.app.ensureFixtureMonitored()
        e2e.fixture.postBank(seedMarker)
        e2e.app.launch()
        e2e.app.openInbox()
        e2e.app.openNotificationDetail(seedMarker)
        e2e.app.startRuleFromNotification(ruleName)
        e2e.app.pickAction(R.string.action_type_dismiss_label)
        e2e.app.saveRule()
        e2e.fixture.clearNotifications()

        // When a matching bank alert and a non-matching control are posted
        val matchingMarker = newMarker()
        val controlMarker = newMarker()
        e2e.fixture.postBank(matchingMarker)
        e2e.fixture.postControl(controlMarker)

        // Then the control is in the shade and the matching alert is gone from it
        e2e.fixture.inShade {
            e2e.ui.require(By.textContains(controlMarker), "control alert $controlMarker in the shade", E2eUi.CAPTURE_TIMEOUT_MS)
            e2e.ui.waitGone(By.textContains(matchingMarker), "matching alert $matchingMarker in the shade", E2eUi.CAPTURE_TIMEOUT_MS)
        }

        // And Notificapp recorded a successful dismiss for the matching notification
        e2e.app.launch()
        e2e.app.openInbox()
        e2e.app.openNotificationDetail(matchingMarker)
        val ui = e2e.ui
        ui.scrollTo(By.text(ruleName), "rule '$ruleName' among the matched rules")
        val dismiss = ui.scrollTo(ui.text(R.string.action_type_dismiss_label), "Dismiss action in the execution list")
        val sameRow = ui.retryOnStale {
            ui.device.findObjects(ui.text(R.string.notification_detail_outcome_success))
                .minOfOrNull { abs(it.visibleBounds.centerY() - dismiss.visibleBounds.centerY()) } ?: Int.MAX_VALUE
        }
        sameRow shouldBeLessThan ROW_TOLERANCE_PX
    }

    private companion object {
        const val ROW_TOLERANCE_PX = 40
    }
}
