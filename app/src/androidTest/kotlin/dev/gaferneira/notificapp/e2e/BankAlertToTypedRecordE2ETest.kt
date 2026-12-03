package dev.gaferneira.notificapp.e2e

import androidx.test.uiautomator.By
import dev.gaferneira.notificapp.e2e.QaFixture.Companion.newMarker
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import org.junit.Rule
import org.junit.Test

/**
 * Check 1 of docs/release/qa-automation.md: a bank notification from the fixture app becomes a typed record.
 *
 * Flow: post a synthetic bank alert, find it in the Inbox, create an extraction rule from it through the editor
 * (smart amount, which is typed as currency and carries the code, plus merchant), then post a second alert with a unique marker and different values and
 * assert the Data tab shows its typed amount, currency and merchant.
 */
class BankAlertToTypedRecordE2ETest {

    @get:Rule
    internal val e2e = E2eRule()

    @Test
    fun secondBankAlert_showsTypedAmountCurrencyAndMerchantInDataTab() {
        // Given Notificapp monitors the fixture app and has captured a first bank alert
        val seedMarker = newMarker()
        val ruleName = "${NotificappRobot.RULE_NAME_PREFIX} bank ${newMarker()}"
        e2e.app.launch()
        e2e.app.ensureFixtureMonitored()
        e2e.fixture.postBank(seedMarker)
        e2e.app.launch()

        // And an extraction rule created from that notification in the Inbox
        e2e.app.openInbox()
        e2e.app.openNotificationDetail(seedMarker)
        e2e.app.startRuleFromNotification()
        e2e.app.addMerchantToExtractionAction()
        e2e.app.nameAndSaveRule(ruleName)

        // When a second alert with a unique marker and different values arrives
        val secondMarker = newMarker()
        val merchant = "Harbor $secondMarker"
        e2e.fixture.postBank(secondMarker, amount = "17.25", currency = "EUR", merchant = merchant)
        e2e.app.launch()
        e2e.app.openDataBrowser()

        // Then the Data tab shows one record of this rule with typed currency amount (code and value) and merchant
        val ui = e2e.ui
        ui.require(By.textContains(ruleName), "Data record of rule '$ruleName'", E2eUi.CAPTURE_TIMEOUT_MS)
        val merchantValue = ui.require(By.text(merchant), "merchant '$merchant' in the Data tab")
        val (cardBottom, merchantTop, amountTops) = ui.retryOnStale {
            val merchantTop = merchantValue.visibleBounds.top
            // The rule name also labels a quick filter chip above the list; the record's own name is the one just above its values.
            val cardBottom = ui.device.findObjects(By.textContains(ruleName)).map { it.visibleBounds.bottom }.filter { it <= merchantTop }.max()
            Triple(
                cardBottom,
                merchantTop,
                ui.device.findObjects(By.text("EUR 17.25")).map { it.visibleBounds.top },
            )
        }
        amountTops.count { it in cardBottom until merchantTop } shouldBeGreaterThan 0
        (merchantTop - cardBottom) shouldBeLessThan MAX_CARD_HEIGHT_PX
    }

    private companion object {
        const val MAX_CARD_HEIGHT_PX = 500
    }
}
