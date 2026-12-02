package dev.gaferneira.notificapp.features.notificationdetail.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleExecution
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.ExecutionWithDetails
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.LoadStatus
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.RuleChoice
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.RulePicker
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.UiEvent
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.UiState
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Rule
import org.junit.Test

/** The "Check a rule" entry points of the notification detail screen, driven by fake [UiState]. */
class NotificationDetailRuleCheckTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    private val events = mutableListOf<UiEvent>()

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private val notification = Notification(
        id = "n1",
        packageName = "com.bank.app",
        appName = "Bank App",
        title = "Payment received",
        content = "You received 10 EUR",
        rawContent = "Payment received\nYou received 10 EUR",
        timestamp = 1_700_000_000_000L,
        utcOffsetMinutes = 0,
    )

    private fun loaded(
        picker: RulePicker? = null,
        executions: List<ExecutionWithDetails> = emptyList(),
    ) = UiState(loadStatus = LoadStatus.LOADED, notification = notification, executions = executions, rulePicker = picker)

    private fun setContent(uiState: UiState) {
        composeRule.setContent {
            NotificappTheme {
                NotificationDetailScreenContent(
                    uiState = uiState,
                    snackbarHostState = SnackbarHostState(),
                    isAppLaunchable = false,
                    onEvent = { events += it },
                )
            }
        }
    }

    private fun SemanticsNodeInteraction.clickAndExpect(event: UiEvent) {
        performClick()
        events shouldContainExactly listOf(event)
    }

    private fun execution(ruleId: String?) = ExecutionWithDetails(
        execution = RuleExecution(id = "e1", notificationId = "n1", ruleId = ruleId, ruleName = "Bank alerts"),
        ruleId = ruleId,
        ruleName = "Bank alerts",
        extractedFields = emptyList(),
        triggeredActions = emptyList(),
    )

    @Test
    fun overflowMenuCheckARuleSendsTheEvent() {
        setContent(loaded())
        composeRule.onNodeWithContentDescription(str(R.string.notification_detail_more_options_cd)).performClick()

        composeRule.onNodeWithText(str(R.string.notification_detail_menu_check_rule)).clickAndExpect(UiEvent.OnCheckRuleClicked)
    }

    @Test
    fun pickerListsRulesForTheAppFirstWithTheirStatusAndChoosingSendsTheId() {
        val rules = listOf(
            RuleChoice("r1", "Bank alerts", isActive = true, isDryRun = false, appliesToApp = true),
            RuleChoice("r2", "Shop deals", isActive = false, isDryRun = false, appliesToApp = false),
            RuleChoice("r3", "Trial rule", isActive = true, isDryRun = true, appliesToApp = false),
        )
        setContent(loaded(picker = RulePicker(isLoading = false, rules = rules)))

        composeRule.onAllNodesWithText(str(R.string.notification_detail_rule_picker_title)).assertCountEquals(1)
        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_applies, "Bank App").uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_others).uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_status_on)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_status_off)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_status_dry_run)).assertIsDisplayed()

        composeRule.onNodeWithText("Shop deals").clickAndExpect(UiEvent.OnRuleChosen("r2"))
    }

    @Test
    fun pickerWithoutRulesShowsTheEmptyMessage() {
        setContent(loaded(picker = RulePicker(isLoading = false)))

        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_empty)).assertIsDisplayed()
    }

    @Test
    fun pickerFailureShowsErrorAndRetrySendsTheOpenEvent() {
        setContent(loaded(picker = RulePicker(isLoading = false, failed = true)))

        composeRule.onNodeWithText(str(R.string.notification_detail_rule_picker_error)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.notification_detail_retry)).clickAndExpect(UiEvent.OnCheckRuleClicked)
    }

    @Test
    fun matchedRuleCardOffersWhyDidItRun() {
        setContent(loaded(executions = listOf(execution("r1"))))

        composeRule.onNodeWithText(str(R.string.notification_detail_open_rule_trace)).clickAndExpect(UiEvent.OnOpenRuleTraceClicked("r1"))
    }

    @Test
    fun deletedRuleCardHasNoRuleCheck() {
        setContent(loaded(executions = listOf(execution(null))))

        composeRule.onAllNodesWithText(str(R.string.notification_detail_open_rule_trace)).assertCountEquals(0)
    }
}
