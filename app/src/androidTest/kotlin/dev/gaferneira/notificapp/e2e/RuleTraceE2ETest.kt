package dev.gaferneira.notificapp.e2e

import androidx.test.uiautomator.By
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.e2e.QaFixture.Companion.newMarker
import org.junit.Rule
import org.junit.Test

/**
 * Rule debugger ("Why didn't this rule run?"): replay a rule against a captured notification it does not match.
 *
 * Flow: create a `QA E2E` rule from a bank alert (the editor seeds a "title contains QA Bank" condition, scoped to the
 * fixture app), then post a non-matching control alert and open it in the Inbox. "Check a rule" with the QA rule must
 * answer that it stopped at Conditions, and the failing condition row must show what the notification actually had.
 */
class RuleTraceE2ETest {

    @get:Rule
    internal val e2e = E2eRule()

    @Test
    fun checkingARuleAgainstANonMatchingNotification_stopsAtConditionsAndShowsWhatWasSeen() {
        // Given a QA rule created from a bank alert, so its title condition does not match the control alert
        val ruleName = "${NotificappRobot.RULE_NAME_PREFIX} trace ${newMarker()}"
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

        // And a captured control alert that the rule does not match
        val controlMarker = newMarker()
        e2e.fixture.postControl(controlMarker)
        e2e.app.launch()
        e2e.app.openInbox()
        e2e.app.openNotificationDetail(controlMarker)

        // When the QA rule is opened from its "Rules that didn't run" row
        e2e.app.openRuleTraceFromRow(ruleName)

        // Then the verdict says it stopped at Conditions, with the rule and app named in the subtitle
        val ui = e2e.ui
        val stoppedAt = ui.str(R.string.rule_trace_verdict_condition_unknown).substringBefore(":")
        ui.require(By.textStartsWith("$stoppedAt:"), "the verdict 'Stopped at Conditions'")
        ui.require(By.textStartsWith("$ruleName · "), "the verdict subtitle 'rule · app'")

        // And the failing condition row shows what the notification had: the control's title
        ui.scrollTo(By.text(ui.str(R.string.rule_trace_seen_text, CONTROL_TITLE)), "the 'Saw' line of the failing condition")
    }

    private companion object {
        /** Title of the fixture's control alert (see `QaNotifier`). */
        const val CONTROL_TITLE = "QA Weather"
    }
}
