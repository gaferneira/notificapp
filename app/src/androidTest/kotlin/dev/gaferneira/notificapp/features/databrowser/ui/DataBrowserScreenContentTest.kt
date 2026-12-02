package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserUiState
import dev.gaferneira.notificapp.features.databrowser.contract.DataFilterChip
import dev.gaferneira.notificapp.features.databrowser.contract.DataViewMode
import dev.gaferneira.notificapp.features.databrowser.contract.FilterOption
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryFieldOption
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Stateless data browser content driven by fake [DataBrowserUiState] and static [PagingData]. Strings come from
 * resources so the tests are locale-independent; `DataBrowserViewModel` logic has its own unit tests.
 */
class DataBrowserScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val locale: Locale get() = resources.configuration.locales[0]
    private val zone: ZoneId = ZoneId.systemDefault()

    private val events = mutableListOf<DataBrowserEvent>()
    private var backClicks = 0

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private fun uppercase(text: String) = text.uppercase(locale)

    private fun shortTime(timestamp: Long) = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(Instant.ofEpochMilli(timestamp).atZone(zone))

    private fun record(
        id: String,
        rule: String = "Rule $id",
        createdAt: Long = System.currentTimeMillis(),
        fields: List<DataRecordField> = listOf(
            DataRecordField("v1$id", "Merchant", RuleField.FieldType.STRING, "Shop $id", null, null),
            DataRecordField("v2$id", "Amount", RuleField.FieldType.CURRENCY, "EUR 17.25", 17.25, null, "EUR"),
        ),
    ) = DataRecord(id, "n$id", rule, "com.bank", "Bank", createdAt, fields)

    private val loaded = LoadStates(LoadState.NotLoading(true), LoadState.NotLoading(true), LoadState.NotLoading(true))

    private fun setContent(
        records: List<DataRecord> = emptyList(),
        uiState: DataBrowserUiState = DataBrowserUiState(),
        refresh: LoadState = LoadState.NotLoading(true),
        snackbarHostState: SnackbarHostState = SnackbarHostState(),
    ) {
        composeRule.setContent {
            NotificappTheme {
                DataBrowserScreenContent(
                    uiState = uiState,
                    records = flowOf(PagingData.from(records, sourceLoadStates = loaded.copy(refresh = refresh))).collectAsLazyPagingItems(),
                    onEvent = { events += it },
                    navigateTo = { _, _ -> },
                    navigateBack = { backClicks++ },
                    snackbarHostState = snackbarHostState,
                )
            }
        }
    }

    private val eurTotal = DataTotal("Amount", RuleField.FieldType.CURRENCY, "EUR", sum = 80.0, count = 1, min = 80.0, max = 80.0, latest = 80.0)
    private val sekTotal = DataTotal("Amount", RuleField.FieldType.CURRENCY, "SEK", sum = 1240.5, count = 18, min = 12.0, max = 410.0, latest = 89.9)

    private fun summaryState(
        expanded: Boolean = false,
        metrics: Set<DataSummaryMetric> = setOf(DataSummaryMetric.SUM, DataSummaryMetric.MAX, DataSummaryMetric.TOP_VALUES),
        fieldOptions: List<SummaryFieldOption> = emptyList(),
    ) = DataBrowserUiState(
        totals = listOf(sekTotal, eurTotal).toImmutableList(),
        topValues = listOf(DataTopValue("Merchant", "ICA", 9), DataTopValue("Merchant", "Coop", 5)).toImmutableList(),
        summaryExpanded = expanded,
        summaryMetrics = metrics.toImmutableSet(),
        summaryFieldOptions = fieldOptions.toImmutableList(),
        hasSummaryData = true,
    )

    // region top bar and header

    @Test
    fun backNavigates() {
        setContent()

        composeRule.onNodeWithContentDescription(str(R.string.data_back_cd)).performClick()

        backClicks shouldBe 1
    }

    @Test
    fun filterButtonShowsTheActiveFilterCountBadge() {
        val filter = DataBrowserFilter(ruleIds = listOf("r1"), packageNames = listOf("com.bank"))
        setContent(uiState = DataBrowserUiState(filter = filter))

        composeRule.onNodeWithText("2").assertIsDisplayed()
    }

    @Test
    fun noFilterMeansNoBadge() {
        setContent()

        composeRule.onAllNodesWithText("1").assertCountEquals(0)
        composeRule.onAllNodesWithText("2").assertCountEquals(0)
    }

    @Test
    fun typingInTheSearchFieldSendsTheQuery() {
        setContent()

        composeRule.onNode(hasSetTextAction()).performTextInput("harbor")

        events shouldContainExactly listOf(DataBrowserEvent.OnSearchQueryChange("harbor"))
    }

    @Test
    fun quickRuleChipsFilterByTheTappedRuleAndShowTheSelectedOne() {
        val rules = persistentListOf(FilterOption("r1", "Bank alert"), FilterOption("r2", "Parcel"))
        setContent(uiState = DataBrowserUiState(quickRules = rules, ruleOptions = rules, filter = DataBrowserFilter(ruleIds = listOf("r2"))))

        composeRule.onNodeWithText("Parcel").assertIsSelected()
        composeRule.onNodeWithText("Bank alert").performClick()

        events shouldContainExactly listOf(DataBrowserEvent.OnFilterChange(DataBrowserFilter(ruleIds = listOf("r2", "r1"))))
    }

    @Test
    fun aFilteredRuleOutsideTheQuickRulesStillGetsAChip() {
        val options = persistentListOf(FilterOption("r9", "Rare rule"))
        setContent(uiState = DataBrowserUiState(ruleOptions = options, filter = DataBrowserFilter(ruleIds = listOf("r9"))))

        composeRule.onNodeWithText("Rare rule").assertIsSelected()
    }

    @Test
    fun dismissibleChipsDescribeTheirRemovalAndSendTheRemoveEvent() {
        val filter = DataBrowserFilter(packageNames = listOf("com.bank"), fieldTypes = listOf(RuleField.FieldType.CURRENCY), valueMin = 5.0)
        setContent(uiState = DataBrowserUiState(filter = filter, appOptions = persistentListOf(FilterOption("com.bank", "Bank"))))

        composeRule.onNodeWithContentDescription(str(R.string.rules_filter_chip_remove_cd, "Bank")).performClick()
        composeRule.onNodeWithContentDescription(str(R.string.rules_filter_chip_remove_cd, str(R.string.data_filter_type_currency))).performClick()

        events shouldContainExactly listOf(
            DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.App("com.bank")),
            DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.FieldType(RuleField.FieldType.CURRENCY)),
        )
    }

    // endregion

    // region summary

    @Test
    fun everyCurrencyGetsItsOwnSummaryTileWithItsRecordCount() {
        setContent(uiState = summaryState())

        composeRule.onNodeWithText(str(R.string.data_summary_group_title, "Amount", "SEK")).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.data_summary_group_title, "Amount", "EUR")).assertIsDisplayed()
        composeRule.onNodeWithText(resources.getQuantityString(R.plurals.data_summary_records, 18, 18)).assertIsDisplayed()
        composeRule.onNodeWithText(resources.getQuantityString(R.plurals.data_summary_records, 1, 1)).assertIsDisplayed()
    }

    @Test
    fun tappingTheSummaryTitleTogglesExpansion() {
        setContent(uiState = summaryState())

        composeRule.onNodeWithText(uppercase(str(R.string.data_summary_title))).performClick()

        events shouldContainExactly listOf(DataBrowserEvent.OnToggleSummaryExpanded)
    }

    @Test
    fun expandedSummaryShowsTheMetricGridPerGroupAndTheTopValues() {
        setContent(uiState = summaryState(expanded = true))

        composeRule.onAllNodesWithText(str(R.string.data_summary_metric_sum)).assertCountEquals(2)
        composeRule.onAllNodesWithText(str(R.string.data_summary_metric_max)).assertCountEquals(2)
        composeRule.onAllNodesWithText(str(R.string.data_summary_metric_average)).assertCountEquals(0)
        val items = "${str(R.string.data_summary_top_value_item, "ICA", 9)}, ${str(R.string.data_summary_top_value_item, "Coop", 5)}"
        composeRule.onNodeWithText(str(R.string.data_summary_top_values_line, "Merchant", items)).assertIsDisplayed()
    }

    @Test
    fun customizeSheetTogglesMetricsAndFields() {
        val fields = listOf(SummaryFieldOption("Amount", RuleField.FieldType.CURRENCY, selected = true), SummaryFieldOption("Merchant", RuleField.FieldType.STRING, selected = true))
        setContent(uiState = summaryState(metrics = setOf(DataSummaryMetric.SUM), fieldOptions = fields))

        composeRule.onNodeWithContentDescription(str(R.string.data_summary_customize_cd)).performClick()
        composeRule.onNodeWithText(str(R.string.data_summary_metric_max)).performClick()
        composeRule.onNode(isToggleable() and hasText("Merchant")).performClick()

        events shouldContain DataBrowserEvent.OnToggleSummaryMetric(DataSummaryMetric.MAX)
        events shouldContain DataBrowserEvent.OnToggleSummaryField("Merchant")
    }

    // endregion

    // region records

    @Test
    fun recordsAreGroupedUnderTodayAndYesterdayHeaders() {
        val now = System.currentTimeMillis()
        setContent(listOf(record("1", createdAt = now), record("2", createdAt = now - DAY_MS)))

        composeRule.onNodeWithText(uppercase(str(R.string.inbox_day_today))).assertIsDisplayed()
        composeRule.onNodeWithText(uppercase(str(R.string.inbox_day_yesterday))).assertIsDisplayed()
    }

    @Test
    fun nonDateSortsDrawNoDayHeaders() {
        setContent(listOf(record("1")), uiState = DataBrowserUiState(filter = DataBrowserFilter(sort = DataSort.RULE_ASC)))

        composeRule.onAllNodesWithText(uppercase(str(R.string.inbox_day_today))).assertCountEquals(0)
        composeRule.onNodeWithText("Rule 1").assertIsDisplayed()
    }

    @Test
    fun aRecordShowsRuleTimeAndLabelValuePairs() {
        val createdAt = System.currentTimeMillis()
        setContent(listOf(record("1", rule = "Bank alert", createdAt = createdAt)))

        composeRule.onNodeWithText("Bank alert").assertIsDisplayed()
        composeRule.onNodeWithText(shortTime(createdAt)).assertIsDisplayed()
        composeRule.onNodeWithText("Merchant").assertIsDisplayed()
        composeRule.onNodeWithText("Shop 1").assertIsDisplayed()
        // The first currency or number is the emphasised value.
        composeRule.onNodeWithText("Amount").assertIsDisplayed()
        composeRule.onNodeWithText("EUR 17.25").assertIsDisplayed()
    }

    @Test
    fun swipingARecordSendsTheDeleteEvent() {
        setContent(listOf(record("1", rule = "Bank alert")))

        composeRule.onNodeWithText("Bank alert").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        // The static paging data keeps the swiped row, so the dismissal may fire again; the VM hides it after the first.
        events.distinct() shouldContainExactly listOf(DataBrowserEvent.OnDeleteRecordClick("1"))
    }

    @Test
    fun theUndoSnackbarRestoresTheDeletedRecord() {
        val host = SnackbarHostState()
        composeRule.setContent {
            NotificappTheme {
                DataBrowserScreenContent(
                    uiState = DataBrowserUiState(),
                    records = flowOf(PagingData.from(emptyList<DataRecord>(), sourceLoadStates = loaded)).collectAsLazyPagingItems(),
                    onEvent = { events += it },
                    navigateTo = { _, _ -> },
                    navigateBack = {},
                    snackbarHostState = host,
                )
                val context = LocalContext.current
                LaunchedEffect(Unit) { showUndoSnackbar(context, host, "1") { events += it } }
            }
        }

        composeRule.onNodeWithText(str(R.string.data_undo_action)).performClick()
        composeRule.waitForIdle()

        events shouldContainExactly listOf(DataBrowserEvent.OnUndoDelete("1"))
    }

    // endregion

    // region table, menus

    @Test
    fun overflowMenuSwitchesToTheTableForASingleRule() {
        setContent(uiState = DataBrowserUiState(filter = DataBrowserFilter(ruleIds = listOf("r1"))))

        composeRule.onNodeWithContentDescription(str(R.string.data_more_cd)).performClick()
        composeRule.onNodeWithText(str(R.string.data_view_table)).performClick()

        events shouldContainExactly listOf(DataBrowserEvent.OnViewModeChange(DataViewMode.TABLE))
    }

    @Test
    fun overflowMenuOffersNoLayoutSwitchWithoutASingleRule() {
        setContent()

        composeRule.onNodeWithContentDescription(str(R.string.data_more_cd)).performClick()

        composeRule.onAllNodesWithText(str(R.string.data_view_table)).assertCountEquals(0)
    }

    @Test
    fun overflowMenuSortsAndStartsBulkDelete() {
        setContent()

        composeRule.onNodeWithContentDescription(str(R.string.data_more_cd)).performClick()
        composeRule.onNodeWithText(str(R.string.data_sort_date_asc)).performClick()
        composeRule.onNodeWithContentDescription(str(R.string.data_more_cd)).performClick()
        composeRule.onNodeWithText(str(R.string.data_delete_filtered_menu)).performClick()

        events shouldContainExactly listOf(DataBrowserEvent.OnSortChange(DataSort.DATE_ASC), DataBrowserEvent.OnBulkDeleteClick)
    }

    @Test
    fun tableModeShowsTheTimeAndFieldColumns() {
        val state = DataBrowserUiState(
            filter = DataBrowserFilter(ruleIds = listOf("r1")),
            viewMode = DataViewMode.TABLE,
            tableColumns = persistentListOf("Merchant", "Amount"),
        )
        setContent(listOf(record("1")), uiState = state)

        composeRule.onNodeWithText(str(R.string.data_table_time_header)).assertIsDisplayed()
        composeRule.onNodeWithText("Merchant").assertIsDisplayed()
        composeRule.onNodeWithText("Shop 1").assertIsDisplayed()
        composeRule.onNodeWithText("EUR 17.25").assertIsDisplayed()
    }

    @Test
    fun exportMenuSendsTheChosenFormat() {
        setContent()

        composeRule.onNodeWithContentDescription(str(R.string.data_export_cd)).performClick()
        composeRule.onNodeWithText(str(R.string.data_export_csv)).performClick()
        composeRule.onNodeWithContentDescription(str(R.string.data_export_cd)).performClick()
        composeRule.onNodeWithText(str(R.string.data_export_json)).performClick()

        events shouldContainExactly listOf(DataBrowserEvent.OnExportClick(ExportFormat.CSV), DataBrowserEvent.OnExportClick(ExportFormat.JSON))
    }

    // endregion

    // region states

    @Test
    fun loadingShowsTheSkeletonDescription() {
        setContent(refresh = LoadState.Loading)

        composeRule.onNodeWithContentDescription(str(R.string.data_loading_description)).assertExists()
    }

    @Test
    fun errorShowsTheCardWithRetry() {
        setContent(refresh = LoadState.Error(IllegalStateException("boom")))

        composeRule.onNodeWithText(str(R.string.data_list_error_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.data_list_error_message)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.data_list_error_retry)).performClick()
    }

    @Test
    fun noMatchesUnderAFilterOffersToClearIt() {
        setContent(uiState = DataBrowserUiState(filter = DataBrowserFilter(searchQuery = "zzz")))

        composeRule.onNodeWithText(str(R.string.filter_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.filter_empty_clear)).performClick()

        events shouldContainExactly listOf(DataBrowserEvent.OnClearFilters)
    }

    @Test
    fun noDataAtAllExplainsHowDataFillsUp() {
        setContent()

        composeRule.onNodeWithText(str(R.string.data_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.data_empty_explanation)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.data_empty_go_to_rules)).assertIsDisplayed()
    }

    // endregion

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
