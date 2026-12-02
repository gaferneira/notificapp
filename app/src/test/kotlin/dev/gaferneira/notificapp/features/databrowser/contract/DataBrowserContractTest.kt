package dev.gaferneira.notificapp.features.databrowser.contract

import androidx.paging.LoadState
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.RuleField
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class DataBrowserContractTest {

    @Nested
    inner class TopRuleOptionsTests {
        private val options = listOf(FilterOption("a", "alpha"), FilterOption("b", "Beta"), FilterOption("c", "Gamma"), FilterOption("d", "Delta"))

        @Test
        fun `ranks by record count then name and drops rules without records`() {
            val counts = mapOf("alpha" to 3, "Beta" to 3, "Gamma" to 7)

            topRuleOptions(options, counts) shouldBe listOf(options[2], options[0], options[1])
        }

        @Test
        fun `keeps at most the limit`() {
            val counts = options.associate { it.label to 1 }

            topRuleOptions(options, counts, limit = 2).size shouldBe 2
        }
    }

    @Nested
    inner class IsNarrowedTests {

        @Test
        fun `a default filter is not narrowed`() {
            DataBrowserFilter().isNarrowed() shouldBe false
        }

        @Test
        fun `sort alone does not narrow`() {
            DataBrowserFilter(sort = DataSort.RULE_ASC).isNarrowed() shouldBe false
        }

        @Test
        fun `a blank search does not narrow`() {
            DataBrowserFilter(searchQuery = "   ").isNarrowed() shouldBe false
        }

        @Test
        fun `a non-blank search narrows`() {
            DataBrowserFilter(searchQuery = "invoice").isNarrowed() shouldBe true
        }

        @Test
        fun `a field type narrows`() {
            DataBrowserFilter(fieldTypes = listOf(RuleField.FieldType.CURRENCY)).isNarrowed() shouldBe true
        }

        @Test
        fun `a rule, app or date bound each narrow`() {
            DataBrowserFilter(ruleIds = listOf("r1")).isNarrowed() shouldBe true
            DataBrowserFilter(packageNames = listOf("com.a")).isNarrowed() shouldBe true
            DataBrowserFilter(dateFrom = 1L).isNarrowed() shouldBe true
            DataBrowserFilter(dateTo = 2L).isNarrowed() shouldBe true
        }
    }

    @Nested
    inner class ValueLevelFilterTests {

        @Test
        fun `rule, app and date filters are not value level`() {
            DataBrowserFilter(ruleIds = listOf("r1"), packageNames = listOf("com.a"), dateFrom = 1L, dateTo = 2L)
                .hasValueLevelFilter() shouldBe false
        }

        @Test
        fun `a blank search is not value level`() {
            DataBrowserFilter(searchQuery = "   ").hasValueLevelFilter() shouldBe false
        }

        @Test
        fun `search, field type and value bounds are each value level`() {
            DataBrowserFilter(searchQuery = "invoice").hasValueLevelFilter() shouldBe true
            DataBrowserFilter(fieldTypes = listOf(RuleField.FieldType.CURRENCY)).hasValueLevelFilter() shouldBe true
            DataBrowserFilter(valueMin = 10.0).hasValueLevelFilter() shouldBe true
            DataBrowserFilter(valueMax = 99.0).hasValueLevelFilter() shouldBe true
        }
    }

    @Nested
    inner class ActiveChipsTests {

        private val full = DataBrowserFilter(
            ruleIds = listOf("r1", "r2"),
            packageNames = listOf("com.a"),
            dateFrom = 10L,
            dateTo = 20L,
        )

        @Test
        fun `a default filter has no chips`() {
            DataBrowserFilter().activeChips() shouldBe emptyList()
        }

        @Test
        fun `one chip per rule, per app and one for the date range, in display order`() {
            full.activeChips() shouldBe listOf(
                DataFilterChip.Rule("r1"),
                DataFilterChip.Rule("r2"),
                DataFilterChip.App("com.a"),
                DataFilterChip.DateRange,
            )
        }

        @Test
        fun `field types get one chip each, between apps and the date range`() {
            val withTypes = full.copy(fieldTypes = listOf(RuleField.FieldType.CURRENCY, RuleField.FieldType.DATE))

            withTypes.activeChips() shouldBe listOf(
                DataFilterChip.Rule("r1"),
                DataFilterChip.Rule("r2"),
                DataFilterChip.App("com.a"),
                DataFilterChip.FieldType(RuleField.FieldType.CURRENCY),
                DataFilterChip.FieldType(RuleField.FieldType.DATE),
                DataFilterChip.DateRange,
            )
        }

        @Test
        fun `removing a field type chip removes only that type`() {
            val withTypes = full.copy(fieldTypes = listOf(RuleField.FieldType.CURRENCY, RuleField.FieldType.DATE))

            withTypes.without(DataFilterChip.FieldType(RuleField.FieldType.CURRENCY)) shouldBe
                withTypes.copy(fieldTypes = listOf(RuleField.FieldType.DATE))
        }

        @Test
        fun `a single date bound still yields the date range chip`() {
            DataBrowserFilter(dateTo = 5L).activeChips() shouldBe listOf(DataFilterChip.DateRange)
        }

        @Test
        fun `removing a rule chip removes only that rule`() {
            full.without(DataFilterChip.Rule("r1")) shouldBe full.copy(ruleIds = listOf("r2"))
        }

        @Test
        fun `removing an app chip removes only that app`() {
            full.without(DataFilterChip.App("com.a")) shouldBe full.copy(packageNames = emptyList())
        }

        @Test
        fun `removing the date chip clears both bounds and keeps the rest`() {
            full.without(DataFilterChip.DateRange) shouldBe full.copy(dateFrom = null, dateTo = null)
        }

        @Test
        fun `removing the last chip leaves an unnarrowed filter that keeps its sort`() {
            val only = DataBrowserFilter(ruleIds = listOf("r1"), sort = DataSort.APP_DESC)

            only.without(DataFilterChip.Rule("r1")) shouldBe DataBrowserFilter(sort = DataSort.APP_DESC)
        }
    }

    @Nested
    inner class ActiveFilterCountTests {

        @Test
        fun `counts rule, app and date dimensions once each regardless of how many values`() {
            DataBrowserFilter().activeFilterCount() shouldBe 0
            DataBrowserFilter(ruleIds = listOf("a", "b")).activeFilterCount() shouldBe 1
            DataBrowserFilter(ruleIds = listOf("a"), packageNames = listOf("p"), dateFrom = 1L).activeFilterCount() shouldBe 3
        }

        @Test
        fun `field types count as one dimension`() {
            DataBrowserFilter(fieldTypes = listOf(RuleField.FieldType.DATE, RuleField.FieldType.NUMBER)).activeFilterCount() shouldBe 1
        }

        @Test
        fun `search and sort are not filter dimensions`() {
            DataBrowserFilter(searchQuery = "x", sort = DataSort.RULE_DESC).activeFilterCount() shouldBe 0
        }
    }

    @Nested
    inner class DataListContentTests {

        private val narrowed = DataBrowserFilter(ruleIds = listOf("r1"))
        private val notNarrowed = DataBrowserFilter()
        private val notLoading = LoadState.NotLoading(endOfPaginationReached = false)

        @Test
        fun `loading shows the spinner even when the filter is narrowed and the list is empty`() {
            dataListContent(LoadState.Loading, 0, narrowed) shouldBe DataListContent.Loading
        }

        @Test
        fun `error shows the error branch`() {
            dataListContent(LoadState.Error(IllegalStateException("x")), 0, narrowed) shouldBe DataListContent.Error
        }

        @Test
        fun `zero rows with a narrowed filter shows the filtered empty state`() {
            dataListContent(notLoading, 0, narrowed) shouldBe DataListContent.FilterEmpty
        }

        @Test
        fun `zero rows with a search only shows the filtered empty state`() {
            dataListContent(notLoading, 0, DataBrowserFilter(searchQuery = "x")) shouldBe DataListContent.FilterEmpty
        }

        @Test
        fun `zero rows without any filter shows the no data state`() {
            dataListContent(notLoading, 0, notNarrowed) shouldBe DataListContent.NoData
        }

        @Test
        fun `rows present shows the list regardless of the filter`() {
            dataListContent(notLoading, 3, narrowed) shouldBe DataListContent.Records
            dataListContent(notLoading, 3, notNarrowed) shouldBe DataListContent.Records
        }
    }

    @Nested
    inner class RecordSortOptionsTests {

        @Test
        fun `field sorts are not offered for records`() {
            RECORD_SORT_OPTIONS.contains(DataSort.FIELD_ASC) shouldBe false
            RECORD_SORT_OPTIONS.contains(DataSort.FIELD_DESC) shouldBe false
        }

        @Test
        fun `date, rule and app sorts are all offered in enum order`() {
            RECORD_SORT_OPTIONS shouldBe listOf(
                DataSort.DATE_DESC,
                DataSort.DATE_ASC,
                DataSort.RULE_ASC,
                DataSort.RULE_DESC,
                DataSort.APP_ASC,
                DataSort.APP_DESC,
            )
        }
    }

    @Nested
    inner class ValueRangeTests {

        @Test
        fun `a value bound narrows and counts as one filter dimension`() {
            DataBrowserFilter(valueMin = 1.0).isNarrowed() shouldBe true
            DataBrowserFilter(valueMax = 9.0).activeFilterCount() shouldBe 1
            DataBrowserFilter(valueMin = 1.0, valueMax = 9.0).activeFilterCount() shouldBe 1
        }

        @Test
        fun `the value range chip comes after the date range chip`() {
            val filter = DataBrowserFilter(ruleIds = listOf("r1"), dateFrom = 1L, valueMax = 5.0)

            filter.activeChips() shouldBe listOf(DataFilterChip.Rule("r1"), DataFilterChip.DateRange, DataFilterChip.ValueRange)
        }

        @Test
        fun `removing the value range chip clears both bounds and keeps the rest`() {
            val filter = DataBrowserFilter(ruleIds = listOf("r1"), valueMin = 1.0, valueMax = 5.0)

            filter.without(DataFilterChip.ValueRange) shouldBe DataBrowserFilter(ruleIds = listOf("r1"))
        }
    }

    @Nested
    inner class TableModeTests {

        private fun field(name: String) = DataRecordField("v-$name", name, RuleField.FieldType.STRING, "x", null, null)

        private fun record(vararg names: String) = DataRecord("e", "n", "Rule", "pkg", "App", 0L, names.map(::field))

        @Test
        fun `the table is only supported for exactly one rule`() {
            DataBrowserFilter().supportsTable() shouldBe false
            DataBrowserFilter(ruleIds = listOf("a")).supportsTable() shouldBe true
            DataBrowserFilter(ruleIds = listOf("a", "b")).supportsTable() shouldBe false
        }

        @Test
        fun `table mode needs both the choice and a single-rule filter`() {
            val single = DataBrowserFilter(ruleIds = listOf("a"))

            DataBrowserUiState(filter = single, viewMode = DataViewMode.TABLE).isTableMode() shouldBe true
            DataBrowserUiState(filter = single, viewMode = DataViewMode.CARDS).isTableMode() shouldBe false
            DataBrowserUiState(filter = DataBrowserFilter(), viewMode = DataViewMode.TABLE).isTableMode() shouldBe false
        }

        @Test
        fun `columns are the rule's fields then names only seen in loaded records`() {
            val columns = tableColumnNames(listOf("Merchant", "Amount"), listOf(record("Amount", "Legacy"), record("Merchant", "Other", "Legacy")))

            columns shouldBe listOf("Merchant", "Amount", "Legacy", "Other")
        }

        @Test
        fun `a deleted rule falls back to the loaded records' field order`() {
            tableColumnNames(emptyList(), listOf(record("B", "A"))) shouldBe listOf("B", "A")
        }
    }
}
