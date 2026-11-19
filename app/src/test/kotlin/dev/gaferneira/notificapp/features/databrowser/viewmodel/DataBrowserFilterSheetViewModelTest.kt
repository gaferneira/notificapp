package dev.gaferneira.notificapp.features.databrowser.viewmodel

import app.cash.turbine.test
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.UiEffect
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.UiEvent
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserFilterSheetContract.ValueRangeError
import dev.gaferneira.notificapp.features.databrowser.contract.DataDatePreset
import dev.gaferneira.notificapp.testutil.fakes.FakeDataBrowserRepository
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DataBrowserFilterSheetViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = FakeDataBrowserRepository()

    private fun createViewModel() = DataBrowserFilterSheetViewModel(repository)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val applied = DataBrowserFilter(
        ruleIds = listOf("r1"),
        packageNames = listOf("com.a"),
        searchQuery = "invoice",
        sort = DataSort.RULE_ASC,
    )

    @Test
    fun `Init hydrates the draft from the applied filter`() {
        val viewModel = createViewModel()

        viewModel.onEvent(UiEvent.Init(applied))

        viewModel.uiState.value.draft shouldBe applied
    }

    @Test
    fun `a second Init does not wipe unapplied edits`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(applied))
        viewModel.onEvent(UiEvent.OnRuleToggle("r2"))

        viewModel.onEvent(UiEvent.Init(applied))

        viewModel.uiState.value.draft.ruleIds shouldBe listOf("r1", "r2")
    }

    @Test
    fun `toggling a rule and an app adds then removes them`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter()))

        viewModel.onEvent(UiEvent.OnRuleToggle("r1"))
        viewModel.onEvent(UiEvent.OnAppToggle("com.a"))
        viewModel.uiState.value.draft shouldBe DataBrowserFilter(ruleIds = listOf("r1"), packageNames = listOf("com.a"))

        viewModel.onEvent(UiEvent.OnRuleToggle("r1"))
        viewModel.onEvent(UiEvent.OnAppToggle("com.a"))
        viewModel.uiState.value.draft shouldBe DataBrowserFilter()
    }

    @Test
    fun `setting and clearing the date range edits both bounds`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter()))

        viewModel.onEvent(UiEvent.OnDateRangeChange(dateFrom = 100L, dateTo = 200L))
        viewModel.uiState.value.draft.dateFrom shouldBe 100L
        viewModel.uiState.value.draft.dateTo shouldBe 200L

        viewModel.onEvent(UiEvent.OnDateRangeClear)
        viewModel.uiState.value.draft.dateFrom shouldBe null
        viewModel.uiState.value.draft.dateTo shouldBe null
    }

    @Test
    fun `ClearAll resets rule, app and date but keeps search and sort`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(applied.copy(dateFrom = 1L, dateTo = 2L)))

        viewModel.onEvent(UiEvent.OnClearAll)

        viewModel.uiState.value.draft shouldBe DataBrowserFilter(searchQuery = "invoice", sort = DataSort.RULE_ASC)
    }

    @Test
    fun `Apply emits the draft`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(applied))
        viewModel.onEvent(UiEvent.OnAppToggle("com.b"))

        viewModel.effect.test {
            viewModel.onEvent(UiEvent.OnApply)
            testDispatcher.scheduler.advanceUntilIdle()

            awaitItem() shouldBe UiEffect.ApplyFilter(applied.copy(packageNames = listOf("com.a", "com.b")))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `dismiss emits only Dismiss and never an ApplyFilter`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(applied))
        viewModel.onEvent(UiEvent.OnRuleToggle("r2"))

        viewModel.effect.test {
            viewModel.onEvent(UiEvent.OnDismiss)
            testDispatcher.scheduler.advanceUntilIdle()

            awaitItem() shouldBe UiEffect.Dismiss
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the draft is re-hydrated on the next opening after Apply`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(applied))
        viewModel.onEvent(UiEvent.OnApply)

        viewModel.onEvent(UiEvent.Init(DataBrowserFilter()))

        viewModel.uiState.value.draft shouldBe DataBrowserFilter()
    }

    @Test
    fun `toggling a field type adds then removes it`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter()))

        viewModel.onEvent(UiEvent.OnFieldTypeToggle(RuleField.FieldType.CURRENCY))
        viewModel.uiState.value.draft.fieldTypes shouldBe listOf(RuleField.FieldType.CURRENCY)

        viewModel.onEvent(UiEvent.OnFieldTypeToggle(RuleField.FieldType.CURRENCY))
        viewModel.uiState.value.draft.fieldTypes shouldBe emptyList()
    }

    @Test
    fun `ClearAll also clears the field types`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(fieldTypes = listOf(RuleField.FieldType.DATE))))

        viewModel.onEvent(UiEvent.OnClearAll)

        viewModel.uiState.value.draft.fieldTypes shouldBe emptyList()
    }

    @Test
    fun `selecting a date preset sets the draft bounds from the injected clock and zone`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter()))
        val now = ZonedDateTime.of(2026, 3, 15, 10, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

        viewModel.onEvent(UiEvent.OnDatePresetSelect(DataDatePreset.TODAY, nowMillis = now, zone = ZoneOffset.UTC))

        val expected = DataDateRange.forPreset(DataDatePreset.TODAY, now, ZoneOffset.UTC)
        viewModel.uiState.value.draft.dateFrom shouldBe expected.dateFrom
        viewModel.uiState.value.draft.dateTo shouldBe expected.dateTo
    }

    @Test
    fun `Init computes the record count of the applied filter`() = runTest(testDispatcher) {
        repository.countFor = { Result.success(7) }
        val viewModel = createViewModel()

        viewModel.onEvent(UiEvent.Init(applied))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.matchCount shouldBe 7
        repository.countCalls shouldBe listOf(applied)
    }

    @Test
    fun `editing the draft recomputes the count for the new draft`() = runTest(testDispatcher) {
        repository.countFor = { filter -> Result.success(filter.ruleIds.size) }
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter()))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onEvent(UiEvent.OnRuleToggle("r1"))
        viewModel.onEvent(UiEvent.OnRuleToggle("r2"))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.matchCount shouldBe 2
        repository.countCalls.last() shouldBe DataBrowserFilter(ruleIds = listOf("r1", "r2"))
    }

    @Test
    fun `a failed count leaves no count so the footer falls back to Apply`() = runTest(testDispatcher) {
        repository.countFor = { Result.failure(RuntimeException("db")) }
        val viewModel = createViewModel()

        viewModel.onEvent(UiEvent.Init(applied))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.matchCount shouldBe null
    }

    // ---- numeric value range ----

    private val us = java.util.Locale.US
    private val spanish = java.util.Locale.forLanguageTag("es-ES")

    @Test
    fun `typing a minimum and maximum puts both bounds in the draft`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), us))

        viewModel.onEvent(UiEvent.OnValueMinChange("10"))
        viewModel.onEvent(UiEvent.OnValueMaxChange("99.5"))

        val state = viewModel.uiState.value
        state.draft.valueMin shouldBe 10.0
        state.draft.valueMax shouldBe 99.5
        state.rangeError shouldBe null
        state.valueMinInput shouldBe "10"
        state.valueMaxInput shouldBe "99.5"
    }

    @Test
    fun `comma and dot are both decimal separators, even in a comma-decimal locale`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), spanish))

        viewModel.onEvent(UiEvent.OnValueMinChange("12,5"))
        viewModel.onEvent(UiEvent.OnValueMaxChange("80.5"))

        viewModel.uiState.value.draft.valueMin shouldBe 12.5
        viewModel.uiState.value.draft.valueMax shouldBe 80.5
        viewModel.uiState.value.rangeError shouldBe null
    }

    @Test
    fun `clearing an input removes that bound`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(valueMin = 5.0, valueMax = 8.0), us))

        viewModel.onEvent(UiEvent.OnValueMinChange(""))

        viewModel.uiState.value.draft.valueMin shouldBe null
        viewModel.uiState.value.draft.valueMax shouldBe 8.0
    }

    @Test
    fun `Init shows the applied bounds in the locale's notation`() {
        val viewModel = createViewModel()

        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(valueMin = 1.5, valueMax = 20.0), spanish))

        viewModel.uiState.value.valueMinInput shouldBe "1,5"
        viewModel.uiState.value.valueMaxInput shouldBe "20"
    }

    @Test
    fun `text that is not a number flags the input and drops that bound from the draft`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(valueMin = 5.0), us))

        viewModel.onEvent(UiEvent.OnValueMinChange("5x"))
        viewModel.uiState.value.rangeError shouldBe ValueRangeError.INVALID_MIN
        viewModel.uiState.value.draft.valueMin shouldBe null

        viewModel.onEvent(UiEvent.OnValueMinChange("5"))
        viewModel.onEvent(UiEvent.OnValueMaxChange("abc"))
        viewModel.uiState.value.rangeError shouldBe ValueRangeError.INVALID_MAX
    }

    @Test
    fun `a minimum above the maximum is an error, equal bounds are fine`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), us))

        viewModel.onEvent(UiEvent.OnValueMinChange("10"))
        viewModel.onEvent(UiEvent.OnValueMaxChange("9"))
        viewModel.uiState.value.rangeError shouldBe ValueRangeError.MIN_ABOVE_MAX

        viewModel.onEvent(UiEvent.OnValueMaxChange("10"))
        viewModel.uiState.value.rangeError shouldBe null
    }

    @Test
    fun `fixing the input clears the error`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), us))
        viewModel.onEvent(UiEvent.OnValueMinChange("oops"))

        viewModel.onEvent(UiEvent.OnValueMinChange("3"))

        viewModel.uiState.value.rangeError shouldBe null
        viewModel.uiState.value.draft.valueMin shouldBe 3.0
    }

    @Test
    fun `Apply is ignored while the range is invalid`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), us))
        viewModel.onEvent(UiEvent.OnValueMinChange("9"))
        viewModel.onEvent(UiEvent.OnValueMaxChange("1"))

        viewModel.effect.test {
            viewModel.onEvent(UiEvent.OnApply)
            testDispatcher.scheduler.advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun `Apply emits the draft with the numeric range`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), us))
        viewModel.onEvent(UiEvent.OnValueMinChange("1"))
        viewModel.onEvent(UiEvent.OnValueMaxChange("2"))

        viewModel.effect.test {
            viewModel.onEvent(UiEvent.OnApply)
            awaitItem() shouldBe UiEffect.ApplyFilter(DataBrowserFilter(valueMin = 1.0, valueMax = 2.0))
        }
    }

    @Test
    fun `the live count includes the range and is hidden while the range is invalid`() = runTest(testDispatcher) {
        repository.countFor = { filter -> Result.success(if (filter.valueMin == 10.0) 3 else 7) }
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(), us))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.uiState.value.matchCount shouldBe 7

        viewModel.onEvent(UiEvent.OnValueMinChange("10"))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.uiState.value.matchCount shouldBe 3

        val callsBefore = repository.countCalls.size
        viewModel.onEvent(UiEvent.OnValueMinChange("10x"))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.uiState.value.matchCount shouldBe null
        repository.countCalls.size shouldBe callsBefore
    }

    @Test
    fun `Clear all also resets the range inputs and error`() {
        val viewModel = createViewModel()
        viewModel.onEvent(UiEvent.Init(DataBrowserFilter(valueMin = 1.0), us))
        viewModel.onEvent(UiEvent.OnValueMaxChange("zz"))

        viewModel.onEvent(UiEvent.OnClearAll)

        val state = viewModel.uiState.value
        state.draft shouldBe DataBrowserFilter()
        state.valueMinInput shouldBe ""
        state.valueMaxInput shouldBe ""
        state.rangeError shouldBe null
    }
}
