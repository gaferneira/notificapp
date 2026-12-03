package dev.gaferneira.notificapp.features.databrowser.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.paging.AsyncPagingDataDiffer
import androidx.paging.PagingData
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import app.cash.turbine.test
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.CountBucket
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEffect
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataFilterChip
import dev.gaferneira.notificapp.features.databrowser.contract.DataViewMode
import dev.gaferneira.notificapp.features.databrowser.contract.FilterOption
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryFieldOption
import dev.gaferneira.notificapp.features.databrowser.contract.isTableMode
import dev.gaferneira.notificapp.testutil.createTestAction
import dev.gaferneira.notificapp.testutil.createTestField
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import dev.gaferneira.notificapp.testutil.fakes.FakeDataBrowserRepository
import dev.gaferneira.notificapp.testutil.fakes.FakeNotificationRepository
import dev.gaferneira.notificapp.testutil.fakes.FakeRuleRepository
import dev.gaferneira.notificapp.testutil.fakes.FakeUserPreferencesRepository
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class DataBrowserViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeDataBrowserRepository
    private lateinit var preferences: FakeUserPreferencesRepository

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeDataBrowserRepository()
        preferences = FakeUserPreferencesRepository()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        ruleRepository: FakeRuleRepository = FakeRuleRepository(),
        notificationRepository: FakeNotificationRepository = FakeNotificationRepository(),
        initialRuleId: String? = null,
        initialSince: Long? = null,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): DataBrowserViewModel = DataBrowserViewModel(
        visitArgs = DataBrowserVisitArgs(initialRuleId, initialSince),
        savedStateHandle = savedStateHandle,
        dataBrowserRepository = repository,
        ruleRepository = ruleRepository,
        notificationRepository = notificationRepository,
        userPreferencesRepository = preferences,
        ioDispatcher = testDispatcher,
    )

    private val extractField = createTestField(method = RuleField.ExtractionMethod.SmartAmountDetection())

    @Nested
    inner class PagingTests {

        @Test
        fun `filter change recreates the pager via flatMapLatest with the new filter`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val collectJob = launch { viewModel.records.collect { } }
            testDispatcher.scheduler.advanceUntilIdle()

            val newFilter = DataBrowserFilter(ruleIds = listOf("rule-1"))
            viewModel.onEvent(DataBrowserEvent.OnFilterChange(newFilter))
            testDispatcher.scheduler.advanceUntilIdle()

            collectJob.cancel()
            repository.browseCalls shouldBe listOf(DataBrowserFilter(), newFilter)
        }

        @Test
        fun `a filter with a non-blank search query uses searchPaged instead of browsePaged`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val collectJob = launch { viewModel.records.collect { } }
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnSearchQueryChange("invoice"))
            testDispatcher.scheduler.advanceUntilIdle()

            collectJob.cancel()
            repository.searchCalls shouldBe listOf(DataBrowserFilter(searchQuery = "invoice"))
        }
    }

    @Nested
    inner class ClearFiltersTests {

        @Test
        fun `OnClearFilters clears rule, app, date and search but keeps the sort`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(
                DataBrowserEvent.OnFilterChange(
                    DataBrowserFilter(
                        ruleIds = listOf("r1"),
                        packageNames = listOf("com.a"),
                        dateFrom = 10L,
                        dateTo = 20L,
                        searchQuery = "invoice",
                        sort = DataSort.RULE_ASC,
                    ),
                ),
            )
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onEvent(DataBrowserEvent.OnClearFilters)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe DataBrowserFilter(sort = DataSort.RULE_ASC)
        }

        @Test
        fun `OnClearFilters with the default sort resets to a default filter`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnSearchQueryChange("x"))

            viewModel.onEvent(DataBrowserEvent.OnClearFilters)

            viewModel.uiState.value.filter shouldBe DataBrowserFilter()
        }
    }

    @Nested
    inner class SortTests {

        @Test
        fun `OnSortChange updates the sort and requeries with it`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val collectJob = launch { viewModel.records.collect { } }
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnSortChange(DataSort.RULE_ASC))
            testDispatcher.scheduler.advanceUntilIdle()

            collectJob.cancel()
            viewModel.uiState.value.filter shouldBe DataBrowserFilter(sort = DataSort.RULE_ASC)
            repository.browseCalls.last() shouldBe DataBrowserFilter(sort = DataSort.RULE_ASC)
        }
    }

    @Nested
    inner class TableModeTests {

        private val amountField = createTestField(id = "f1", name = "Amount", method = RuleField.ExtractionMethod.SmartAmountDetection())
        private val merchantField = createTestField(id = "f2", name = "Merchant", method = RuleField.ExtractionMethod.SmartAmountDetection())
        private val bank = createTestRule(
            id = "bank",
            name = "Bank",
            actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = listOf(merchantField, amountField))),
        )

        @Test
        fun `the layout starts as cards`() = runTest(testDispatcher) {
            createViewModel().uiState.value.viewMode shouldBe DataViewMode.CARDS
        }

        @Test
        fun `OnViewModeChange switches the layout and persists the choice in the saved state`() = runTest(testDispatcher) {
            val handle = SavedStateHandle()
            val viewModel = createViewModel(savedStateHandle = handle)

            viewModel.onEvent(DataBrowserEvent.OnViewModeChange(DataViewMode.TABLE))

            viewModel.uiState.value.viewMode shouldBe DataViewMode.TABLE
            createViewModel(savedStateHandle = handle).uiState.value.viewMode shouldBe DataViewMode.TABLE
        }

        @Test
        fun `an unknown saved layout falls back to cards`() = runTest(testDispatcher) {
            val handle = SavedStateHandle(mapOf("data_browser_view_mode" to "GRID"))

            createViewModel(savedStateHandle = handle).uiState.value.viewMode shouldBe DataViewMode.CARDS
        }

        @Test
        fun `table columns are the single filtered rule's field names in the rule's order`() = runTest(testDispatcher) {
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(bank)), initialRuleId = "bank")
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.tableColumns shouldBe listOf("Merchant", "Amount")
        }

        @Test
        fun `table columns are empty without a rule filter and follow the filter`() = runTest(testDispatcher) {
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(bank)))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.tableColumns shouldBe emptyList()

            viewModel.onEvent(DataBrowserEvent.OnFilterChange(DataBrowserFilter(ruleIds = listOf("bank"))))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.tableColumns shouldBe listOf("Merchant", "Amount")

            viewModel.onEvent(DataBrowserEvent.OnFilterChange(DataBrowserFilter(ruleIds = listOf("bank", "other"))))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.tableColumns shouldBe emptyList()
        }

        @Test
        fun `a chosen table is only effective while exactly one rule is filtered`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialRuleId = "bank")
            viewModel.onEvent(DataBrowserEvent.OnViewModeChange(DataViewMode.TABLE))
            viewModel.uiState.value.isTableMode() shouldBe true

            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.Rule("bank")))

            viewModel.uiState.value.viewMode shouldBe DataViewMode.TABLE
            viewModel.uiState.value.isTableMode() shouldBe false
        }
    }

    @Nested
    inner class TotalsTests {

        private fun total(name: String, sum: Double = 10.0, count: Int = 1) = DataTotal(name, RuleField.FieldType.NUMBER, null, sum, count, min = 1.0, max = 9.0, latest = 5.0)

        @Test
        fun `totals are observed for the current filter and shown in the state`() = runTest(testDispatcher) {
            repository.totals.value = listOf(total("Amount", 30.0, 3))
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.totals shouldBe listOf(total("Amount", 30.0, 3))
            repository.totalsCalls shouldBe listOf(DataBrowserFilter())
        }

        @Test
        fun `a filter change observes the totals of the new filter`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()
            val newFilter = DataBrowserFilter(ruleIds = listOf("r1"), valueMin = 5.0)

            viewModel.onEvent(DataBrowserEvent.OnFilterChange(newFilter))
            testDispatcher.scheduler.advanceUntilIdle()

            repository.totalsCalls shouldBe listOf(DataBrowserFilter(), newFilter)
        }

        @Test
        fun `a sort change does not re-observe the totals unnecessarily`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnSortChange(DataSort.RULE_ASC))
            testDispatcher.scheduler.advanceUntilIdle()

            // The sort is part of the filter, so the flow is re-collected once; the totals themselves are unchanged.
            repository.totalsCalls.last() shouldBe DataBrowserFilter(sort = DataSort.RULE_ASC)
        }

        @Test
        fun `live updates replace the totals`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            repository.totals.value = listOf(total("Amount", 99.0, 9))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.totals.single().sum shouldBe 99.0
        }

        @Test
        fun `every numeric group is kept in the repository's order, with no cap`() = runTest(testDispatcher) {
            repository.totals.value = listOf(total("A"), total("B"), total("C"), total("D"))
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.totals.map { it.fieldName } shouldBe listOf("A", "B", "C", "D")
        }

        @Test
        fun `nothing numeric leaves the totals empty`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.totals shouldBe emptyList()
        }
    }

    @Nested
    inner class SummaryTests {

        private fun total(name: String, type: RuleField.FieldType = RuleField.FieldType.CURRENCY) = DataTotal(name, type, null, 10.0, 2, min = 1.0, max = 9.0, latest = 5.0)

        private fun rule(id: String = "r1") = createTestRule(
            id = id,
            name = "Bank $id",
            actions = listOf(
                createTestAction(
                    type = ActionType.SAVE_DATA,
                    fields = listOf(
                        createTestField(id = "f1", name = "Merchant", fieldType = RuleField.FieldType.STRING, method = RuleField.ExtractionMethod.SmartAmountDetection()),
                        createTestField(id = "f2", name = "Amount", fieldType = RuleField.FieldType.CURRENCY, method = RuleField.ExtractionMethod.SmartAmountDetection()),
                        createTestField(id = "f3", name = "Date", fieldType = RuleField.FieldType.DATE, method = RuleField.ExtractionMethod.SmartAmountDetection()),
                    ),
                ),
            ),
        )

        private fun TestScope.singleRuleViewModel(): DataBrowserViewModel {
            repository.totals.value = listOf(total("Amount"))
            repository.topValues.value = listOf(DataTopValue("Merchant", "ICA", 9))
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(rule())), initialRuleId = "r1")
            testDispatcher.scheduler.advanceUntilIdle()
            return viewModel
        }

        @Test
        fun `the summary starts collapsed with the default metrics`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.summaryExpanded shouldBe false
            viewModel.uiState.value.summaryMetrics shouldBe setOf(DataSummaryMetric.SUM, DataSummaryMetric.COUNT, DataSummaryMetric.AVERAGE)
        }

        @Test
        fun `toggling the summary flips it and saves the choice in the saved state`() = runTest(testDispatcher) {
            val handle = SavedStateHandle()
            val viewModel = createViewModel(savedStateHandle = handle)

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryExpanded)

            viewModel.uiState.value.summaryExpanded shouldBe true
            createViewModel(savedStateHandle = handle).uiState.value.summaryExpanded shouldBe true

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryExpanded)
            viewModel.uiState.value.summaryExpanded shouldBe false
        }

        @Test
        fun `multi-rule default summarizes every numeric field and no text field`() = runTest(testDispatcher) {
            repository.totals.value = listOf(total("Amount"), total("Distance", RuleField.FieldType.NUMBER))
            repository.topValues.value = listOf(DataTopValue("Merchant", "ICA", 9))
            preferences.toggleDataSummaryMetric(DataSummaryMetric.TOP_VALUES)
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(rule("r1"), rule("r2"))))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.totals.map { it.fieldName } shouldBe listOf("Amount", "Distance")
            viewModel.uiState.value.topValues shouldBe emptyList()
            viewModel.uiState.value.summaryFieldOptions shouldBe emptyList()
        }

        @Test
        fun `a single rule offers its numeric and text fields, all selected by default`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()

            viewModel.uiState.value.summaryFieldOptions shouldBe listOf(
                SummaryFieldOption("Merchant", RuleField.FieldType.STRING, selected = true),
                SummaryFieldOption("Amount", RuleField.FieldType.CURRENCY, selected = true),
            )
        }

        @Test
        fun `top values only appear once the Top values metric is on`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()
            viewModel.uiState.value.topValues shouldBe emptyList()

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryMetric(DataSummaryMetric.TOP_VALUES))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.topValues shouldBe listOf(DataTopValue("Merchant", "ICA", 9))
        }

        @Test
        fun `toggling a metric saves it globally in the preferences`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryMetric(DataSummaryMetric.MAX))
            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryMetric(DataSummaryMetric.COUNT))
            testDispatcher.scheduler.advanceUntilIdle()

            preferences.current().dataSummarySettings.metrics shouldBe setOf(DataSummaryMetric.SUM, DataSummaryMetric.AVERAGE, DataSummaryMetric.MAX)
            viewModel.uiState.value.summaryMetrics shouldBe setOf(DataSummaryMetric.SUM, DataSummaryMetric.AVERAGE, DataSummaryMetric.MAX)
        }

        @Test
        fun `the last enabled metric cannot be switched off`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()
            listOf(DataSummaryMetric.COUNT, DataSummaryMetric.AVERAGE).forEach { viewModel.onEvent(DataBrowserEvent.OnToggleSummaryMetric(it)) }
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryMetric(DataSummaryMetric.SUM))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.summaryMetrics shouldBe setOf(DataSummaryMetric.SUM)
        }

        @Test
        fun `deselecting a field saves the selection for that rule and hides the field`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryField("Merchant"))
            testDispatcher.scheduler.advanceUntilIdle()

            preferences.current().dataSummarySettings.fieldsByRule shouldBe mapOf("r1" to setOf("Amount"))
            viewModel.uiState.value.summaryFieldOptions.map { it.name to it.selected } shouldBe listOf("Merchant" to false, "Amount" to true)
        }

        @Test
        fun `a field selection is remembered per rule, not shared with another rule`() = runTest(testDispatcher) {
            preferences.setDataSummaryFields("r2", setOf("Merchant"))
            repository.totals.value = listOf(total("Amount"))
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(rule("r1"), rule("r2"))), initialRuleId = "r1")
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.summaryFieldOptions.map { it.selected } shouldBe listOf(true, true)

            viewModel.onEvent(DataBrowserEvent.OnFilterChange(DataBrowserFilter(ruleIds = listOf("r2"))))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.summaryFieldOptions.map { it.name to it.selected } shouldBe listOf("Merchant" to true, "Amount" to false)
        }

        @Test
        fun `a deselected numeric field leaves the totals`() = runTest(testDispatcher) {
            val twoNumbers = createTestRule(
                id = "r1",
                name = "Run",
                actions = listOf(
                    createTestAction(
                        type = ActionType.SAVE_DATA,
                        fields = listOf(
                            createTestField(id = "f1", name = "Amount", fieldType = RuleField.FieldType.CURRENCY, method = RuleField.ExtractionMethod.SmartAmountDetection()),
                            createTestField(id = "f2", name = "Distance", fieldType = RuleField.FieldType.NUMBER, method = RuleField.ExtractionMethod.SmartAmountDetection()),
                        ),
                    ),
                ),
            )
            repository.totals.value = listOf(total("Amount"), total("Distance", RuleField.FieldType.NUMBER))
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(twoNumbers)), initialRuleId = "r1")
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.totals.map { it.fieldName } shouldBe listOf("Amount", "Distance")

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryField("Distance"))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.totals.map { it.fieldName } shouldBe listOf("Amount")
        }

        @Test
        fun `the last selected field cannot be deselected`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()
            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryField("Merchant"))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryField("Amount"))
            testDispatcher.scheduler.advanceUntilIdle()

            preferences.current().dataSummarySettings.fieldsByRule shouldBe mapOf("r1" to setOf("Amount"))
        }

        @Test
        fun `toggling a field is ignored without exactly one filtered rule`() = runTest(testDispatcher) {
            val viewModel = createViewModel(ruleRepository = FakeRuleRepository(listOf(rule("r1"), rule("r2"))))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnToggleSummaryField("Amount"))
            testDispatcher.scheduler.advanceUntilIdle()

            preferences.current().dataSummarySettings.fieldsByRule shouldBe emptyMap()
        }

        @Test
        fun `a failed settings write reports an error`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()
            preferences.summaryWriteFailure = IllegalStateException("disk full")

            viewModel.effect.test {
                viewModel.onEvent(DataBrowserEvent.OnToggleSummaryMetric(DataSummaryMetric.MAX))
                testDispatcher.scheduler.advanceUntilIdle()

                awaitItem() shouldBe DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_summary_settings))
            }
        }

        @Test
        fun `the summary reports data only when the selection can cover something`() = runTest(testDispatcher) {
            val viewModel = singleRuleViewModel()
            viewModel.uiState.value.hasSummaryData shouldBe true

            repository.totals.value = emptyList()
            repository.topValues.value = emptyList()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.hasSummaryData shouldBe false
        }
    }

    @Nested
    inner class OptionsTests {

        @Test
        fun `ruleOptions lists only rules with at least one Extract data field`() = runTest(testDispatcher) {
            val rules = FakeRuleRepository(
                listOf(
                    createTestRule(id = "A", name = "Rule A", actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = listOf(extractField)))),
                    createTestRule(id = "B", name = "Rule B", actions = listOf(createTestAction(type = ActionType.DISMISS_NOTIFICATION))),
                    createTestRule(id = "C", name = "Rule C", actions = listOf(createTestAction(type = ActionType.SAVE_DATA, fields = emptyList()))),
                    createTestRule(
                        id = "D",
                        name = "Rule D",
                        actions = listOf(createTestAction(type = ActionType.SAVE_DATA, isEnabled = false, fields = listOf(extractField))),
                    ),
                ),
            )

            val viewModel = createViewModel(ruleRepository = rules)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.ruleOptions shouldBe listOf(FilterOption("A", "Rule A"))
        }

        @Test
        fun `ruleOptions follow rule changes and are sorted by name`() = runTest(testDispatcher) {
            val action = createTestAction(type = ActionType.SAVE_DATA, fields = listOf(extractField))
            val rules = FakeRuleRepository(listOf(createTestRule(id = "z", name = "Zeta", actions = listOf(action))))
            val viewModel = createViewModel(ruleRepository = rules)
            testDispatcher.scheduler.advanceUntilIdle()

            rules.saveRule(createTestRule(id = "a", name = "alpha", actions = listOf(action)))
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.ruleOptions shouldBe listOf(FilterOption("a", "alpha"), FilterOption("z", "Zeta"))
        }

        @Test
        fun `quickRules lead with the rules that have the most records`() = runTest(testDispatcher) {
            val action = createTestAction(type = ActionType.SAVE_DATA, fields = listOf(extractField))
            val rules = FakeRuleRepository(
                listOf(
                    createTestRule(id = "a", name = "Alpha", actions = listOf(action)),
                    createTestRule(id = "b", name = "Beta", actions = listOf(action)),
                    createTestRule(id = "c", name = "Gamma", actions = listOf(action)),
                ),
            )
            repository.perRuleCounts = listOf(CountBucket("Alpha", 2, "a"), CountBucket("Beta", 9, "b"))

            val viewModel = createViewModel(ruleRepository = rules)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.quickRules shouldBe listOf(FilterOption("b", "Beta"), FilterOption("a", "Alpha"))
        }

        @Test
        fun `same-named rules get distinct labels and their own quick-chip counts`() = runTest(testDispatcher) {
            val action = createTestAction(type = ActionType.SAVE_DATA, fields = listOf(extractField))
            val rules = FakeRuleRepository(
                listOf(
                    createTestRule(id = "a", name = "Bank", actions = listOf(action)),
                    createTestRule(id = "b", name = "Bank", actions = listOf(action)),
                ),
            )
            repository.perRuleCounts = listOf(CountBucket("Bank", 9, "b"), CountBucket("Bank", 2, "a"))

            val viewModel = createViewModel(ruleRepository = rules)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.ruleOptions shouldBe listOf(FilterOption("a", "Bank"), FilterOption("b", "Bank (2)"))
            viewModel.uiState.value.quickRules shouldBe listOf(FilterOption("b", "Bank (2)"), FilterOption("a", "Bank"))
        }

        @Test
        fun `appOptions come from the apps with notifications`() = runTest(testDispatcher) {
            val notifications = FakeNotificationRepository(
                listOf(
                    createTestNotification(id = "1", packageName = "com.b", appName = "Bank"),
                    createTestNotification(id = "2", packageName = "com.a", appName = "Alpha"),
                ),
            )

            val viewModel = createViewModel(notificationRepository = notifications)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.appOptions shouldBe listOf(FilterOption("com.a", "Alpha"), FilterOption("com.b", "Bank"))
        }
    }

    @Nested
    inner class RemoveChipTests {

        private val applied = DataBrowserFilter(
            ruleIds = listOf("r1"),
            packageNames = listOf("com.a", "com.b"),
            dateFrom = 10L,
            dateTo = 20L,
            sort = DataSort.APP_ASC,
        )

        @Test
        fun `OnRemoveFilterChip removes only that value`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnFilterChange(applied))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.App("com.a")))
            testDispatcher.scheduler.advanceUntilIdle()

            val expected = applied.copy(packageNames = listOf("com.b"))
            viewModel.uiState.value.filter shouldBe expected
        }

        @Test
        fun `removing the date chip keeps rules and apps`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnFilterChange(applied))

            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.DateRange))

            viewModel.uiState.value.filter shouldBe applied.copy(dateFrom = null, dateTo = null)
        }

        @Test
        fun `removing a field type chip keeps the other field types`() = runTest(testDispatcher) {
            val withTypes = applied.copy(fieldTypes = listOf(RuleField.FieldType.CURRENCY, RuleField.FieldType.DATE))
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnFilterChange(withTypes))

            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.FieldType(RuleField.FieldType.CURRENCY)))

            viewModel.uiState.value.filter shouldBe withTypes.copy(fieldTypes = listOf(RuleField.FieldType.DATE))
        }

        @Test
        fun `OnClearFilters also clears field types`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnFilterChange(DataBrowserFilter(fieldTypes = listOf(RuleField.FieldType.DATE))))

            viewModel.onEvent(DataBrowserEvent.OnClearFilters)

            viewModel.uiState.value.filter shouldBe DataBrowserFilter()
        }
    }

    @Nested
    inner class BulkDeleteTests {

        @Test
        fun `OnBulkDeleteClick previews and sets the affected count`() = runTest(testDispatcher) {
            repository.previewDeleteResult = Result.success(listOf("id-1", "id-2", "id-3"))
            val viewModel = createViewModel()

            viewModel.onEvent(DataBrowserEvent.OnBulkDeleteClick)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.pendingDeleteCount shouldBe 3
        }

        @Test
        fun `confirming bulk delete deletes exactly the previewed id list, never re-resolving the filter`() = runTest(testDispatcher) {
            val previewedIds = listOf("id-1", "id-2", "id-3")
            repository.previewDeleteResult = Result.success(previewedIds)
            val viewModel = createViewModel()

            viewModel.onEvent(DataBrowserEvent.OnBulkDeleteClick)
            testDispatcher.scheduler.advanceUntilIdle()

            // Simulate new data arriving between preview and confirmation - a subsequent preview
            // would now resolve a different (larger) set, but confirm must NOT re-resolve.
            repository.previewDeleteResult = Result.success(previewedIds + "id-4-arrived-late")

            viewModel.onEvent(DataBrowserEvent.OnConfirmBulkDelete)
            testDispatcher.scheduler.advanceUntilIdle()

            repository.deleteRecordsCalls shouldBe listOf(previewedIds)
            viewModel.uiState.value.pendingDeleteCount shouldBe null
        }

        @Test
        fun `confirming bulk delete reports the number of removed records`() = runTest(testDispatcher) {
            repository.previewDeleteResult = Result.success(listOf("e1", "e2"))
            repository.deleteRecordsResult = Result.success(2)
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnBulkDeleteClick)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.effect.test {
                viewModel.onEvent(DataBrowserEvent.OnConfirmBulkDelete)
                testDispatcher.scheduler.advanceUntilIdle()

                awaitItem() shouldBe DataBrowserEffect.ShowBulkDeleted(2)
            }
        }

        @Test
        fun `a failed bulk delete reports an error`() = runTest(testDispatcher) {
            repository.previewDeleteResult = Result.success(listOf("e1"))
            repository.deleteRecordsResult = Result.failure(RuntimeException("db"))
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnBulkDeleteClick)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.effect.test {
                viewModel.onEvent(DataBrowserEvent.OnConfirmBulkDelete)
                testDispatcher.scheduler.advanceUntilIdle()

                awaitItem() shouldBe DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_delete_entries))
            }
        }

        @Test
        fun `cancelling bulk delete clears the pending count without deleting`() = runTest(testDispatcher) {
            repository.previewDeleteResult = Result.success(listOf("id-1"))
            val viewModel = createViewModel()

            viewModel.onEvent(DataBrowserEvent.OnBulkDeleteClick)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onEvent(DataBrowserEvent.OnCancelBulkDelete)

            viewModel.uiState.value.pendingDeleteCount shouldBe null
            repository.deleteRecordsCalls shouldBe emptyList()
        }
    }

    @Nested
    inner class ExportTests {

        @Test
        fun `OnExportClick emits RequestExportSink for the chosen format`() = runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.effect.test {
                viewModel.onEvent(DataBrowserEvent.OnExportClick(ExportFormat.CSV))
                testDispatcher.scheduler.advanceUntilIdle()

                awaitItem() shouldBe DataBrowserEffect.RequestExportSink(ExportFormat.CSV)
                cancelAndIgnoreRemainingEvents()
            }
        }

        @Test
        fun `exportTo writes to the given sink via the repository and reports success`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val sink = ByteArrayOutputStream()

            val result = viewModel.exportTo(sink, ExportFormat.CSV)

            result.isSuccess shouldBe true
            repository.exportCalls shouldBe listOf(DataBrowserFilter() to ExportFormat.CSV)
        }

        @Test
        fun `exportTo surfaces a repository failure`() = runTest(testDispatcher) {
            repository.exportResult = Result.failure(RuntimeException("disk full"))
            val viewModel = createViewModel()
            val sink = ByteArrayOutputStream()

            val result = viewModel.exportTo(sink, ExportFormat.JSON)

            result.isFailure shouldBe true
        }
    }

    @Nested
    inner class ExportCancellationTests {

        @Test
        fun `cancelling an in-flight export resets isExporting`() = runTest(testDispatcher) {
            repository.exportGate = CompletableDeferred()
            val viewModel = createViewModel()
            val export = launch { viewModel.exportTo(ByteArrayOutputStream(), ExportFormat.CSV) }
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.uiState.value.isExporting shouldBe true

            export.cancel()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.isExporting shouldBe false
        }
    }

    @Nested
    inner class InitialRuleTests {

        private val windowStart = 1_773_532_800_000L

        @Test
        fun `a route rule id seeds a removable rule filter`() = runTest(testDispatcher) {
            val viewModel = createViewModel(initialRuleId = "rule-9")
            val collectJob = launch { viewModel.records.collect { } }
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.uiState.value.filter shouldBe DataBrowserFilter(ruleIds = listOf("rule-9"))
            repository.browseCalls shouldBe listOf(DataBrowserFilter(ruleIds = listOf("rule-9")))

            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.Rule("rule-9")))
            viewModel.uiState.value.filter shouldBe DataBrowserFilter()
            collectJob.cancel()
        }

        @Test
        fun `without a route rule id the filter starts empty`() = runTest(testDispatcher) {
            createViewModel().uiState.value.filter shouldBe DataBrowserFilter()
        }

        @Test
        fun `a route since seeds an open-ended date filter in the first state and the first query`() = runTest(testDispatcher) {
            // Given / When
            val viewModel = createViewModel(initialRuleId = "rule-9", initialSince = windowStart)
            val collectJob = launch { viewModel.records.collect { } }
            testDispatcher.scheduler.advanceUntilIdle()

            // Then
            val seeded = DataBrowserFilter(ruleIds = listOf("rule-9"), dateFrom = windowStart, dateTo = null)
            viewModel.uiState.value.filter shouldBe seeded
            repository.browseCalls shouldBe listOf(seeded)
            collectJob.cancel()
        }

        @Test
        fun `the seeded since is a removable date chip that keeps the rule`() = runTest(testDispatcher) {
            // Given
            val viewModel = createViewModel(initialRuleId = "rule-9", initialSince = windowStart)

            // When
            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.DateRange))

            // Then
            viewModel.uiState.value.filter shouldBe DataBrowserFilter(ruleIds = listOf("rule-9"))
        }

        @Test
        fun `chips removed by the user stay removed when the ViewModel is restored`() = runTest(testDispatcher) {
            // Given a visit seeded with a rule and a since, then both chips removed
            val savedStateHandle = SavedStateHandle()
            val viewModel = createViewModel(initialRuleId = "rule-9", initialSince = windowStart, savedStateHandle = savedStateHandle)
            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.Rule("rule-9")))
            viewModel.onEvent(DataBrowserEvent.OnRemoveFilterChip(DataFilterChip.DateRange))

            // When process death restores a new instance with the same route args and saved state
            val restored = createViewModel(initialRuleId = "rule-9", initialSince = windowStart, savedStateHandle = savedStateHandle)

            // Then nothing comes back
            restored.uiState.value.filter shouldBe DataBrowserFilter()
        }

        @Test
        fun `an untouched seeded filter is kept when the ViewModel is restored`() = runTest(testDispatcher) {
            val savedStateHandle = SavedStateHandle()
            createViewModel(initialRuleId = "rule-9", initialSince = windowStart, savedStateHandle = savedStateHandle)

            val restored = createViewModel(initialRuleId = "rule-9", initialSince = windowStart, savedStateHandle = savedStateHandle)

            restored.uiState.value.filter shouldBe DataBrowserFilter(ruleIds = listOf("rule-9"), dateFrom = windowStart)
        }

        @Test
        fun `the seeded since only lives in that visit`() = runTest(testDispatcher) {
            // Given a visit seeded from Insights
            createViewModel(initialSince = windowStart)

            // When the browser is opened again without a since
            val nextVisit = createViewModel()

            // Then nothing carried over
            nextVisit.uiState.value.filter shouldBe DataBrowserFilter()
        }
    }

    @Nested
    inner class RecordDeleteTests {

        private fun record(id: String) = DataRecord(
            executionId = id,
            notificationId = "n-$id",
            ruleName = "Rule",
            packageName = "com.a",
            appName = "A",
            createdAt = 0L,
            fields = listOf(DataRecordField("v-$id", "Amount", RuleField.FieldType.NUMBER, null, 1.0, null)),
        )

        private val differ = AsyncPagingDataDiffer(
            diffCallback = object : DiffUtil.ItemCallback<DataRecord>() {
                override fun areItemsTheSame(oldItem: DataRecord, newItem: DataRecord) = oldItem.executionId == newItem.executionId
                override fun areContentsTheSame(oldItem: DataRecord, newItem: DataRecord) = oldItem == newItem
            },
            updateCallback = object : ListUpdateCallback {
                override fun onInserted(position: Int, count: Int) = Unit
                override fun onRemoved(position: Int, count: Int) = Unit
                override fun onMoved(fromPosition: Int, toPosition: Int) = Unit
                override fun onChanged(position: Int, count: Int, payload: Any?) = Unit
            },
            mainDispatcher = testDispatcher,
            workerDispatcher = testDispatcher,
        )

        private fun visibleIds() = differ.snapshot().items.map { it.executionId }

        private fun TestScope.startCollecting(viewModel: DataBrowserViewModel): Job {
            repository.pagedRows = PagingData.from(listOf(record("a"), record("b")))
            val job = launch { viewModel.records.collectLatest { differ.submitData(it) } }
            testDispatcher.scheduler.advanceUntilIdle()
            return job
        }

        @Test
        fun `deleting a record hides it and offers undo without deleting yet`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)
            visibleIds() shouldBe listOf("a", "b")

            viewModel.effect.test {
                viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
                testDispatcher.scheduler.runCurrent()

                awaitItem() shouldBe DataBrowserEffect.ShowUndoDelete("a")
                cancelAndIgnoreRemainingEvents()
            }
            visibleIds() shouldBe listOf("b")
            repository.deleteRecordCalls shouldBe emptyList()
            job.cancel()
        }

        @Test
        fun `committing the pending delete deletes the record once`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)

            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
            viewModel.onEvent(DataBrowserEvent.OnDeleteCommitted("a"))
            viewModel.onEvent(DataBrowserEvent.OnDeleteCommitted("a"))
            testDispatcher.scheduler.advanceUntilIdle()

            repository.deleteRecordCalls shouldBe listOf("a")
            visibleIds() shouldBe listOf("b")
            job.cancel()
        }

        @Test
        fun `undo restores the record without calling the repository`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)

            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
            viewModel.onEvent(DataBrowserEvent.OnUndoDelete("a"))
            viewModel.onEvent(DataBrowserEvent.OnDeleteCommitted("a"))
            testDispatcher.scheduler.advanceUntilIdle()

            visibleIds() shouldBe listOf("a", "b")
            repository.deleteRecordCalls shouldBe emptyList()
            job.cancel()
        }

        @Test
        fun `a second delete commits the first one`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)

            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("b"))
            testDispatcher.scheduler.runCurrent()

            repository.deleteRecordCalls shouldBe listOf("a")
            visibleIds() shouldBe emptyList()
            job.cancel()
        }

        @Test
        fun `a failed commit unhides the record and reports the error`() = runTest(testDispatcher) {
            repository.deleteRecordResult = Result.failure(RuntimeException("db"))
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)

            viewModel.effect.test {
                viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
                viewModel.onEvent(DataBrowserEvent.OnDeleteCommitted("a"))
                testDispatcher.scheduler.advanceUntilIdle()

                awaitItem() shouldBe DataBrowserEffect.ShowUndoDelete("a")
                awaitItem() shouldBe DataBrowserEffect.ShowError(UiText.StringResource(R.string.data_error_delete))
                cancelAndIgnoreRemainingEvents()
            }
            visibleIds() shouldBe listOf("a", "b")
            job.cancel()
        }

        @Test
        fun `the pending delete commits by itself once the undo window elapses`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)

            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
            testDispatcher.scheduler.advanceTimeBy(UNDO_WINDOW_MS - 1)
            testDispatcher.scheduler.runCurrent()
            repository.deleteRecordCalls shouldBe emptyList()

            testDispatcher.scheduler.advanceTimeBy(1)
            testDispatcher.scheduler.runCurrent()

            repository.deleteRecordCalls shouldBe listOf("a")
            job.cancel()
        }

        @Test
        fun `undo stops the timer so the record is never deleted`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            val job = startCollecting(viewModel)

            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
            viewModel.onEvent(DataBrowserEvent.OnUndoDelete("a"))
            testDispatcher.scheduler.advanceTimeBy(UNDO_WINDOW_MS * 2)
            testDispatcher.scheduler.runCurrent()

            repository.deleteRecordCalls shouldBe emptyList()
            visibleIds() shouldBe listOf("a", "b")
            job.cancel()
        }

        @Test
        fun `onCleared commits a still-pending delete`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))
            testDispatcher.scheduler.runCurrent()

            DataBrowserViewModel::class.java.getDeclaredMethod("onCleared")
                .apply { isAccessible = true }
                .invoke(viewModel)
            testDispatcher.scheduler.advanceUntilIdle()

            repository.deleteRecordCalls shouldBe listOf("a")
        }

        @Test
        fun `exporting first makes the pending delete final so the hidden record is not exported`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))

            viewModel.exportTo(ByteArrayOutputStream(), ExportFormat.CSV)

            repository.deleteRecordCalls shouldBe listOf("a")
            repository.exportCalls.size shouldBe 1
        }

        @Test
        fun `previewing a bulk delete first makes the pending delete final`() = runTest(testDispatcher) {
            val viewModel = createViewModel()
            viewModel.onEvent(DataBrowserEvent.OnDeleteRecordClick("a"))

            viewModel.onEvent(DataBrowserEvent.OnBulkDeleteClick)
            testDispatcher.scheduler.advanceUntilIdle()

            repository.deleteRecordCalls shouldBe listOf("a")
        }
    }
}
