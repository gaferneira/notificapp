package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.AppActivity
import dev.gaferneira.notificapp.domain.model.AttentionItem
import dev.gaferneira.notificapp.domain.model.FieldTotal
import dev.gaferneira.notificapp.domain.model.InsightsPeriod
import dev.gaferneira.notificapp.domain.model.InsightsSummary
import dev.gaferneira.notificapp.domain.model.OutcomeCounts
import dev.gaferneira.notificapp.domain.model.RuleActivity
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.TrendMetric
import dev.gaferneira.notificapp.domain.model.TrendPoint
import dev.gaferneira.notificapp.domain.model.WebhookDeliveryStatus
import dev.gaferneira.notificapp.domain.model.WebhookHealth
import dev.gaferneira.notificapp.features.insights.contract.InsightsBreakdownTab
import dev.gaferneira.notificapp.features.insights.contract.InsightsEvent
import dev.gaferneira.notificapp.features.insights.contract.InsightsUiState
import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Rule
import org.junit.Test

/** Stateless [InsightsScreenContent] states; strings come from resources so the tests are locale-agnostic. */
class InsightsScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    private fun string(id: Int): String = resources.getString(id)

    private fun plural(id: Int, count: Int): String = resources.getQuantityString(id, count, count)

    private fun setContent(uiState: InsightsUiState, events: MutableList<InsightsEvent> = mutableListOf()) {
        composeRule.setContent {
            NotificappTheme {
                InsightsScreenContent(uiState = uiState, onEvent = { events += it }, navigateTo = { _, _ -> })
            }
        }
    }

    private fun tab(tab: InsightsBreakdownTab) = hasText(string(tab.labelRes())).and(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    private fun series(count: Int) = List(7) { TrendPoint("2026-10-0${5 + it}", count) }.toImmutableList()

    private fun summary(
        topRuleCount: Int = 5,
        quiet: List<AttentionItem.QuietRule> = emptyList(),
        webhooks: List<WebhookHealth> = emptyList(),
        failed: Int = 0,
    ) = InsightsSummary(
        period = InsightsPeriod.DAYS_7,
        windowStart = 0L,
        windowEnd = 7L * 24 * 60 * 60 * 1000,
        capturedCount = 128,
        handledCount = 27,
        actionsRunCount = 42,
        actionsFailedCount = failed,
        valuesExtractedCount = 57,
        trends = TrendMetric.entries.associateWith { series(1) }.let { persistentMapOf(*it.toList().toTypedArray()) },
        fieldTotals = persistentListOf(FieldTotal("r1", "Rule 1", "f1", "Amount", RuleField.FieldType.NUMBER, 10.0, 2)),
        topRules = List(topRuleCount) { RuleActivity("r$it", "Rule name $it", 10 - it) }.toImmutableList(),
        attentionItems = quiet.toImmutableList(),
        mutedItems = persistentListOf(),
        actionOutcomes = persistentMapOf(ActionType.SAVE_DATA to OutcomeCounts(success = 3, failed = failed)),
        webhooks = webhooks.toImmutableList(),
        topApps = List(2) { AppActivity("pkg.$it", "App name $it", 5 - it) }.toImmutableList(),
        hasAnyRules = true,
    )

    private fun state(
        summary: InsightsSummary,
        tab: InsightsBreakdownTab = InsightsBreakdownTab.RULES,
        fullListSheet: InsightsBreakdownTab? = null,
        isAttentionSheetOpen: Boolean = false,
    ) = InsightsUiState(
        summary = summary,
        isLoading = false,
        selectedBreakdownTab = tab,
        fullListSheet = fullListSheet,
        isAttentionSheetOpen = isAttentionSheetOpen,
    )

    private val failingWebhook = WebhookHealth("w1", "Home server", WebhookDeliveryStatus.UNREACHABLE, null, 2)
    private val quietRule = AttentionItem.QuietRule("quiet1", "Parcel delivered", 12)

    @Test
    fun statStrip_cellsInvokeTheirDrillDowns() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary()), events)

        composeRule.onNodeWithContentDescription("128, ${string(R.string.insights_tile_captured)}").performClick()
        composeRule.onNodeWithContentDescription("27, ${string(R.string.insights_tile_handled)}").performClick()
        composeRule.onNodeWithContentDescription("42, ${string(R.string.insights_tile_actions_run)}").performClick()
        composeRule.onNodeWithContentDescription("57, ${string(R.string.insights_tile_values_extracted)}").performClick()

        events shouldContainExactly listOf(
            InsightsEvent.OnCapturedClick,
            InsightsEvent.OnHandledClick,
            InsightsEvent.OnActionsRunTileClick,
            InsightsEvent.OnValuesExtractedClick,
        )
    }

    @Test
    fun attentionRow_isHiddenWhenNothingIsWrong() {
        setContent(state(summary()))

        composeRule.onNodeWithText(plural(R.plurals.insights_attention_quiet_rules, 1)).assertDoesNotExist()
    }

    @Test
    fun attentionRow_summarisesIssuesAndOpensTheSheet() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary(quiet = listOf(quietRule), webhooks = listOf(failingWebhook), failed = 4)), events)

        val text = listOf(
            plural(R.plurals.insights_attention_webhooks, 1),
            plural(R.plurals.insights_attention_quiet_rules, 1),
            plural(R.plurals.insights_attention_failed_actions, 4),
        ).joinToString(" · ")
        composeRule.onNodeWithText(text).assertIsDisplayed().performClick()

        events shouldContainExactly listOf(InsightsEvent.OnAttentionClick)
    }

    @Test
    fun attentionSheet_rowsLeadToTheirDestinations() {
        val events = mutableListOf<InsightsEvent>()
        setContent(
            state(summary(quiet = listOf(quietRule), webhooks = listOf(failingWebhook), failed = 4), isAttentionSheetOpen = true),
            events,
        )

        composeRule.onNodeWithText(plural(R.plurals.insights_attention_webhooks, 1), substring = false).performClick()
        composeRule.onNodeWithText(plural(R.plurals.insights_attention_failed_actions, 4), substring = false).performClick()
        composeRule.onNodeWithText(quietRule.ruleName).performClick()

        events shouldContainExactly listOf(
            InsightsEvent.OnWebhooksClick,
            InsightsEvent.OnActionsRunTileClick,
            InsightsEvent.OnRuleClick(quietRule.ruleId),
        )
    }

    @Test
    fun tabs_selectionIsReportedAndRowsFollowTheSelectedTab() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary(), tab = InsightsBreakdownTab.APPS), events)

        composeRule.onNodeWithText("App name 0").assertIsDisplayed()
        composeRule.onNode(tab(InsightsBreakdownTab.ACTIONS)).performClick()

        events shouldContainExactly listOf(InsightsEvent.OnBreakdownTabSelect(InsightsBreakdownTab.ACTIONS))
    }

    @Test
    fun rulesTab_showsFirstFourRowsAndSeeAllWhenThereAreMore() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary(topRuleCount = 5)), events)

        composeRule.onNodeWithText("Rule name 3").assertIsDisplayed()
        composeRule.onNodeWithText("Rule name 4").assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.insights_see_all)).performClick()
        composeRule.onNodeWithText("Rule name 0").performClick()

        events shouldContainExactly listOf(InsightsEvent.OnSeeAllClick, InsightsEvent.OnRuleClick("r0"))
    }

    @Test
    fun rulesTab_hidesSeeAllWhenFourOrFewer() {
        setContent(state(summary(topRuleCount = 4)))

        composeRule.onNodeWithText(string(R.string.insights_see_all)).assertDoesNotExist()
    }

    @Test
    fun valuesTab_alwaysOffersSeeAllToOpenTheDataBrowser() {
        setContent(state(summary(), tab = InsightsBreakdownTab.VALUES))

        composeRule.onNodeWithText(string(R.string.insights_see_all)).assertIsDisplayed()
    }

    @Test
    fun fullListSheet_listsEveryEntryOfTheTab() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary(topRuleCount = 6), fullListSheet = InsightsBreakdownTab.RULES), events)

        composeRule.onNodeWithText(string(R.string.insights_full_list_rules)).assertIsDisplayed()
        composeRule.onNodeWithText("Rule name 5").assertIsDisplayed().performClick()

        events shouldContainExactly listOf(InsightsEvent.OnRuleClick("r5"))
    }

    @Test
    fun deletedRuleRow_isMarkedAndNotClickable() {
        val base = summary(topRuleCount = 1)
        val withDeleted = base.copy(
            topRules = (base.topRules + RuleActivity(null, "Gone rule", 4)).toImmutableList(),
        )
        setContent(state(withDeleted))

        composeRule.onNodeWithText(string(R.string.insights_deleted_rule)).assertIsDisplayed()
        composeRule.onNodeWithText("Gone rule").assertHasNoClickAction()
        composeRule.onNodeWithText("Rule name 0").assertHasClickAction()
    }

    @Test
    fun periodDropdown_changesThePeriod() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary()), events)

        composeRule.onNodeWithText(string(R.string.insights_period_7_days)).performClick()
        composeRule.onNodeWithText(string(R.string.insights_period_30_days)).performClick()

        events shouldContainExactly listOf(InsightsEvent.OnPeriodChange(InsightsPeriod.DAYS_30))
    }

    @Test
    fun errorState_hidesThePeriodDropdownAndRetries() {
        val events = mutableListOf<InsightsEvent>()
        setContent(InsightsUiState(isLoading = false, error = UiText.StringResource(R.string.insights_error_message)), events)

        composeRule.onNodeWithText(string(R.string.insights_period_7_days)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.insights_error_retry)).performClick()

        events shouldContainExactly listOf(InsightsEvent.OnRetry)
    }

    @Test
    fun retrying_keepsTheErrorCardWithADisabledRetryButton() {
        setContent(InsightsUiState(isLoading = true, error = UiText.StringResource(R.string.insights_error_message)))

        composeRule.onNodeWithText(string(R.string.insights_error_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.insights_error_retry)).assertIsNotEnabled()
    }

    @Test
    fun loading_announcesItself() {
        setContent(InsightsUiState())

        composeRule.onNodeWithContentDescription(string(R.string.insights_loading_description)).assertIsDisplayed()
    }

    @Test
    fun emptyState_explainsAndPointsAtTheCreateButton() {
        val nothing = summary(topRuleCount = 0).copy(
            capturedCount = 0,
            handledCount = 0,
            actionsRunCount = 0,
            valuesExtractedCount = 0,
            fieldTotals = persistentListOf(),
            topApps = persistentListOf(),
            hasAnyRules = false,
        )
        setContent(state(nothing))

        composeRule.onNodeWithText(string(R.string.insights_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.insights_create_hint_a11y)).assertIsDisplayed()
        // The ghost dashboard is hidden from accessibility: no stat cells to read or tap.
        composeRule.onNodeWithContentDescription("0, ${string(R.string.insights_tile_captured)}").assertDoesNotExist()
    }

    @Test
    fun refreshing_keepsTheDashboardAndStaysInteractive() {
        val events = mutableListOf<InsightsEvent>()
        setContent(state(summary()).copy(isLoading = true), events)

        composeRule.onNodeWithContentDescription("128, ${string(R.string.insights_tile_captured)}").performClick()

        events shouldContainExactly listOf(InsightsEvent.OnCapturedClick)
    }
}
