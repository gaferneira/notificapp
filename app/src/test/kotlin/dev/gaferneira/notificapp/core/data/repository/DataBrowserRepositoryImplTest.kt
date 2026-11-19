package dev.gaferneira.notificapp.core.data.repository

import androidx.paging.PagingSource
import androidx.room.withTransaction
import dev.gaferneira.notificapp.core.data.export.formatTimestamp
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.dao.DataBrowserDao
import dev.gaferneira.notificapp.core.data.local.dao.DataRecordHead
import dev.gaferneira.notificapp.core.data.local.dao.DataTopValueRow
import dev.gaferneira.notificapp.core.data.local.dao.DataTotalRow
import dev.gaferneira.notificapp.core.data.local.dao.ExtractedFieldValueDao
import dev.gaferneira.notificapp.core.data.local.dao.FieldProfileRow
import dev.gaferneira.notificapp.core.data.local.dao.MostActiveRuleRow
import dev.gaferneira.notificapp.core.notification.action.CurrentTimeProvider
import dev.gaferneira.notificapp.domain.model.CountBucket
import dev.gaferneira.notificapp.domain.model.DataBrowserFilter
import dev.gaferneira.notificapp.domain.model.DataBrowserRow
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.TrendPoint
import io.kotest.matchers.shouldBe
import io.mockk.MockKMatcherScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.sql.SQLException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalCoroutinesApi::class)
class DataBrowserRepositoryImplTest {

    private val testDispatcher = StandardTestDispatcher()
    private val database = mockk<AppDatabase>(relaxed = true)
    private val dataBrowserDao = mockk<DataBrowserDao>()
    private val extractedFieldValueDao = mockk<ExtractedFieldValueDao>(relaxed = true)
    private val currentTimeProvider = mockk<CurrentTimeProvider> {
        every { nowEpochMillis() } returns FIXED_NOW
    }

    private fun repository() = DataBrowserRepositoryImpl(
        database = database,
        dataBrowserDao = dataBrowserDao,
        extractedFieldValueDao = extractedFieldValueDao,
        currentTimeProvider = currentTimeProvider,
        ioDispatcher = testDispatcher,
    )

    @AfterEach
    fun tearDown() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }

    private fun mockWithTransaction() {
        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { database.withTransaction<Int>(any()) } coAnswers {
            @Suppress("UNCHECKED_CAST")
            val block = it.invocation.args[1] as suspend () -> Int
            block()
        }
    }

    private fun row(id: String) = DataBrowserRow(
        valueId = id,
        executionId = "exec-$id",
        notificationId = "notif-$id",
        ruleName = "Rule",
        packageName = "com.test.app",
        appName = "Test App",
        fieldName = "Amount",
        fieldType = RuleField.FieldType.NUMBER,
        valueText = null,
        valueNumber = 42.0,
        valueDate = null,
        notificationTitle = "Title",
        notificationContent = "Content",
        createdAt = 1_000L,
    )

    // ---- previewDelete / deleteRecords ----

    @Test
    fun `previewDelete returns the execution ids of the matching records`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns listOf("e1", "e2", "e3")

        val result = repository().previewDelete(DataBrowserFilter())

        result.getOrThrow() shouldBe listOf("e1", "e2", "e3")
    }

    @Test
    fun `previewDelete on a zero-match filter returns an empty list, not an error`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns emptyList()

        val result = repository().previewDelete(DataBrowserFilter())

        result.isSuccess shouldBe true
        result.getOrThrow() shouldBe emptyList()
    }

    @Test
    fun `previewDelete passes the field types and the sanitized search to the dao`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns emptyList()

        repository().previewDelete(DataBrowserFilter(fieldTypes = listOf(RuleField.FieldType.CURRENCY), searchQuery = "ica"))

        coVerify(exactly = 1) {
            dataBrowserDao.getSortedExecutionIds(
                ruleIds = emptyList(), hasRuleFilter = false,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = listOf("CURRENCY"), hasFieldTypeFilter = true,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "\"ica\"*", hasSearchFilter = true,
                sortKey = any(),
            )
        }
    }

    @Test
    fun `deleteRecords deletes exactly the previewed execution ids and returns how many records had values`() = runTest(testDispatcher) {
        mockWithTransaction()
        coEvery { dataBrowserDao.getExecutionIdsWithValues(listOf("e1", "e2")) } returns listOf("e1")
        coEvery { dataBrowserDao.deleteByExecutionIds(listOf("e1", "e2")) } returns 3

        val result = repository().deleteRecords(listOf("e1", "e2"))

        result.getOrThrow() shouldBe 1
        coVerify(exactly = 1) { dataBrowserDao.deleteByExecutionIds(listOf("e1", "e2")) }
    }

    @Test
    fun `deleteRecords never re-resolves the filter`() = runTest(testDispatcher) {
        mockWithTransaction()
        coEvery { dataBrowserDao.getExecutionIdsWithValues(any()) } returns listOf("e1", "e2")
        coEvery { dataBrowserDao.deleteByExecutionIds(any()) } returns 2

        repository().deleteRecords(listOf("e1", "e2")).getOrThrow()

        coVerify(exactly = 0) { anySortedIds() }
    }

    @Test
    fun `deleteRecords with an empty list is a no-op success without touching the dao`() = runTest(testDispatcher) {
        val result = repository().deleteRecords(emptyList())

        result.getOrThrow() shouldBe 0
        coVerify(exactly = 0) { dataBrowserDao.deleteByExecutionIds(any()) }
    }

    @Test
    fun `deleteRecords maps a dao failure to Result_failure`() = runTest(testDispatcher) {
        mockWithTransaction()
        coEvery { dataBrowserDao.getExecutionIdsWithValues(any()) } returns listOf("e1")
        coEvery { dataBrowserDao.deleteByExecutionIds(any()) } throws SQLException("db locked")

        val result = repository().deleteRecords(listOf("e1"))

        result.isFailure shouldBe true
    }

    @Test
    fun `deleteRecords chunks a large id set into fixed-size batches, same as exportRows`() = runTest(testDispatcher) {
        mockWithTransaction()
        val ids = (1..1500).map { "e$it" }
        coEvery { dataBrowserDao.getExecutionIdsWithValues(ids.subList(0, 1000)) } returns ids.subList(0, 1000)
        coEvery { dataBrowserDao.getExecutionIdsWithValues(ids.subList(1000, 1500)) } returns ids.subList(1000, 1500)
        coEvery { dataBrowserDao.deleteByExecutionIds(any()) } returns 0

        val result = repository().deleteRecords(ids)

        result.getOrThrow() shouldBe 1500
        coVerify(exactly = 1) { dataBrowserDao.deleteByExecutionIds(ids.subList(0, 1000)) }
        coVerify(exactly = 1) { dataBrowserDao.deleteByExecutionIds(ids.subList(1000, 1500)) }
        coVerify(exactly = 2) { dataBrowserDao.deleteByExecutionIds(any()) }
    }

    @Test
    fun `deleteRecord deletes every value of the execution through ExtractedFieldValueDao`() = runTest(testDispatcher) {
        coEvery { extractedFieldValueDao.deleteValuesForExecution("e1") } returns Unit

        val result = repository().deleteRecord("e1")

        result.isSuccess shouldBe true
        coVerify(exactly = 1) { extractedFieldValueDao.deleteValuesForExecution("e1") }
    }

    @Test
    fun `deleteRecord maps a dao failure to Result_failure`() = runTest(testDispatcher) {
        coEvery { extractedFieldValueDao.deleteValuesForExecution("e1") } throws SQLException("db locked")

        repository().deleteRecord("e1").isFailure shouldBe true
    }

    // ---- countRecords ----

    @Test
    fun `countRecords passes the whole filter to the dao and returns its count`() = runTest(testDispatcher) {
        coEvery { dataBrowserDao.getRecordCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns 4

        val result = repository().countRecords(
            DataBrowserFilter(ruleIds = listOf("r1"), fieldTypes = listOf(RuleField.FieldType.DATE), dateFrom = 5L, searchQuery = "  "),
        )

        result.getOrThrow() shouldBe 4
        coVerify(exactly = 1) {
            dataBrowserDao.getRecordCount(
                ruleIds = listOf("r1"), hasRuleFilter = true,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = listOf("DATE"), hasFieldTypeFilter = true,
                dateFrom = 5L, hasDateFromFilter = true,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "", hasSearchFilter = false,
            )
        }
    }

    @Test
    fun `countRecords maps a dao failure to Result_failure`() = runTest(testDispatcher) {
        coEvery { dataBrowserDao.getRecordCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } throws
            SQLException("db locked")

        repository().countRecords(DataBrowserFilter()).isFailure shouldBe true
    }

    @Test
    fun `previewDelete maps a dao failure to Result_failure`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } throws
            SQLException("db error")

        val result = repository().previewDelete(DataBrowserFilter())

        result.isFailure shouldBe true
    }

    // ---- exportRows ----

    private suspend fun MockKMatcherScope.anySortedIds(sortKey: Int? = null) = dataBrowserDao.getSortedExecutionIds(
        any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
        sortKey ?: any(),
    )

    @Suppress("LongParameterList") // test fixture builder
    private fun valueRow(
        executionId: String,
        fieldName: String,
        type: RuleField.FieldType = RuleField.FieldType.STRING,
        text: String? = null,
        number: Double? = null,
        unit: String? = null,
        createdAt: Long = 1_000L,
    ) = row(executionId).copy(
        valueId = "$executionId-$fieldName",
        executionId = executionId,
        notificationId = "notif-$executionId",
        fieldName = fieldName,
        fieldType = type,
        valueText = text,
        valueNumber = number,
        unit = unit,
        createdAt = createdAt,
    )

    private val zone: ZoneId = ZoneId.systemDefault()

    @Test
    fun `exportRows snapshots the matching execution ids once, immune to a concurrent delete changing the live table`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns listOf("e1", "e2")
        coEvery { dataBrowserDao.getValuesForExecutions(listOf("e1", "e2")) } returns listOf(valueRow("e1", "A"), valueRow("e2", "A"))
        val sink = ByteArrayOutputStream()

        val result = repository().exportRows(DataBrowserFilter(), sink, ExportFormat.CSV)

        result.isSuccess shouldBe true
        coVerify(exactly = 1) { anySortedIds() }
    }

    @Test
    fun `exportRows passes the filter sort and value range to the id query`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns emptyList()

        repository().exportRows(DataBrowserFilter(sort = DataSort.DATE_ASC, valueMin = 5.0, valueMax = 9.0), ByteArrayOutputStream(), ExportFormat.CSV)

        coVerify {
            dataBrowserDao.getSortedExecutionIds(
                ruleIds = emptyList(), hasRuleFilter = false,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 5.0, hasValueMinFilter = true,
                valueMax = 9.0, hasValueMaxFilter = true,
                ftsQuery = "", hasSearchFilter = false,
                sortKey = DataSort.DATE_ASC.ordinal,
            )
        }
    }

    @Test
    fun `a multi-rule export is long, one line per value of every matching record, in snapshot order across batches`() = runTest(testDispatcher) {
        val ids = (1..1500).map { "e$it" }
        coEvery { anySortedIds() } returns ids
        // The batch query returns rows in arbitrary (reversed) execution order; the repository must restore the snapshot order.
        coEvery { dataBrowserDao.getValuesForExecutions(any()) } answers {
            firstArg<List<String>>().reversed().flatMap { listOf(valueRow(it, "A"), valueRow(it, "B")) }
        }
        val sink = ByteArrayOutputStream()

        val result = repository().exportRows(DataBrowserFilter(ruleIds = listOf("r1", "r2")), sink, ExportFormat.CSV)

        result.isSuccess shouldBe true
        val lines = sink.toString(Charsets.UTF_8.name()).trim().split("\r\n").drop(1)
        lines.size shouldBe 3000
        lines[0].startsWith("A,") shouldBe true
        lines[0].endsWith(",e1,notif-e1") shouldBe true
        lines[1].startsWith("B,") shouldBe true
        lines.last().endsWith(",e1500,notif-e1500") shouldBe true
        coVerify(exactly = 0) { dataBrowserDao.getRuleFieldNames(any()) }
    }

    @Test
    fun `exportRows batches matching ids into fixed EXPORT_BATCH_SIZE chunks`() = runTest(testDispatcher) {
        val ids = (1..1500).map { "e$it" }
        coEvery { anySortedIds() } returns ids
        coEvery { dataBrowserDao.getValuesForExecutions(any()) } returns emptyList()

        repository().exportRows(DataBrowserFilter(), ByteArrayOutputStream(), ExportFormat.CSV)

        coVerify(exactly = 1) { dataBrowserDao.getValuesForExecutions(ids.subList(0, 1000)) }
        coVerify(exactly = 1) { dataBrowserDao.getValuesForExecutions(ids.subList(1000, 1500)) }
    }

    @Test
    fun `exportRows on a zero-result filter writes a valid empty CSV - header only`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns emptyList()
        val sink = ByteArrayOutputStream()

        val result = repository().exportRows(DataBrowserFilter(), sink, ExportFormat.CSV)

        result.isSuccess shouldBe true
        sink.toString(Charsets.UTF_8.name()) shouldBe "Field Name,Field Type,Value,Unit,Source App,Rule Name,Timestamp,Capture ID,Notification ID\r\n"
    }

    @Test
    fun `exportRows on a zero-result filter writes a valid empty JSON array`() = runTest(testDispatcher) {
        coEvery { anySortedIds() } returns emptyList()
        val sink = ByteArrayOutputStream()

        val result = repository().exportRows(DataBrowserFilter(), sink, ExportFormat.JSON)

        result.isSuccess shouldBe true
        sink.toString(Charsets.UTF_8.name()) shouldBe "[]"
    }

    @Test
    fun `a mid-export batch failure surfaces as Result_failure so the caller does not rename a partial temp file`() = runTest(testDispatcher) {
        val ids = (1..1500).map { "e$it" }
        coEvery { anySortedIds() } returns ids
        coEvery { dataBrowserDao.getValuesForExecutions(ids.subList(0, 1000)) } returns ids.subList(0, 1000).map { valueRow(it, "A") }
        coEvery { dataBrowserDao.getValuesForExecutions(ids.subList(1000, 1500)) } throws SQLException("db error mid-export")

        val result = repository().exportRows(DataBrowserFilter(), ByteArrayOutputStream(), ExportFormat.CSV)

        // The caller must not rename the temp file it wrote the sink to into place at the share-sheet path.
        result.isFailure shouldBe true
    }

    private fun stubPivotRule(ids: List<String>, ruleFields: List<String>, profile: List<FieldProfileRow>) {
        coEvery { anySortedIds() } returns ids
        coEvery { dataBrowserDao.getRuleFieldNames("r1") } returns ruleFields
        coEvery { dataBrowserDao.getFieldProfile(any()) } returns profile
    }

    private val pivotProfile = listOf(
        FieldProfileRow("Amount", "CURRENCY", "SEK"),
        FieldProfileRow("Merchant", "STRING", null),
        FieldProfileRow("Old field", "STRING", null),
    )

    @Test
    fun `a single-rule CSV export is pivoted with the rule's field order, snapshot-only fields after it and a unit column`() = runTest(testDispatcher) {
        stubPivotRule(listOf("e2", "e1"), ruleFields = listOf("Merchant", "Amount"), profile = pivotProfile)
        coEvery { dataBrowserDao.getValuesForExecutions(listOf("e2", "e1")) } returns listOf(
            valueRow("e1", "Merchant", text = "ICA", createdAt = 1_000L),
            valueRow("e1", "Amount", RuleField.FieldType.CURRENCY, text = "249.90 kr", number = 249.9, unit = "SEK", createdAt = 1_000L),
            valueRow("e2", "Old field", text = "x", createdAt = 2_000L),
        )
        val sink = ByteArrayOutputStream()

        val result = repository().exportRows(DataBrowserFilter(ruleIds = listOf("r1")), sink, ExportFormat.CSV)

        result.isSuccess shouldBe true
        sink.toString(Charsets.UTF_8.name()).trim().split("\r\n") shouldBe listOf(
            "Timestamp,App,Merchant,Amount,Amount unit,Old field,Capture ID,Notification ID",
            "${formatTimestamp(2_000L, zone)},Test App,,,,x,e2,notif-e2",
            "${formatTimestamp(1_000L, zone)},Test App,ICA,249.9,SEK,,e1,notif-e1",
        )
        coVerify(exactly = 1) { dataBrowserDao.getFieldProfile(listOf("e2", "e1")) }
    }

    @Test
    fun `a single-rule JSON export is an array of one object per capture`() = runTest(testDispatcher) {
        stubPivotRule(listOf("e1"), ruleFields = listOf("Merchant"), profile = listOf(FieldProfileRow("Merchant", "STRING", null)))
        coEvery { dataBrowserDao.getValuesForExecutions(listOf("e1")) } returns listOf(valueRow("e1", "Merchant", text = "ICA"))
        val sink = ByteArrayOutputStream()

        val result = repository().exportRows(DataBrowserFilter(ruleIds = listOf("r1")), sink, ExportFormat.JSON)

        result.isSuccess shouldBe true
        sink.toString(Charsets.UTF_8.name()) shouldBe
            "[{\"capturedAt\":\"${formatTimestamp(1_000L, zone)}\",\"app\":\"Test App\",\"rule\":\"Rule\"," +
            "\"captureId\":\"e1\",\"notificationId\":\"notif-e1\",\"fields\":{\"Merchant\":\"ICA\"},\"units\":{}}]"
    }

    @Test
    fun `a single-rule export with no matching record still writes the rule's columns`() = runTest(testDispatcher) {
        stubPivotRule(emptyList(), ruleFields = listOf("Merchant", "Amount"), profile = emptyList())
        val sink = ByteArrayOutputStream()

        repository().exportRows(DataBrowserFilter(ruleIds = listOf("r1")), sink, ExportFormat.CSV)

        sink.toString(Charsets.UTF_8.name()) shouldBe "Timestamp,App,Merchant,Amount,Capture ID,Notification ID\r\n"
    }

    // ---- observeTotals ----

    @Test
    fun `observeTotals maps the dao rows to domain totals`() = runTest(testDispatcher) {
        every { anyObserveTotals() } returns flowOf(
            listOf(DataTotalRow("Amount", "CURRENCY", "SEK", 100.0, 4, minValue = 10.0, maxValue = 50.0, latest = 30.0)),
        )

        val totals = repository().observeTotals(DataBrowserFilter()).first()

        totals shouldBe listOf(
            DataTotal("Amount", RuleField.FieldType.CURRENCY, "SEK", sum = 100.0, count = 4, min = 10.0, max = 50.0, latest = 30.0),
        )
        totals.single().average shouldBe 25.0
    }

    @Test
    fun `observeTotals passes the whole filter including the value range and search to the dao`() = runTest(testDispatcher) {
        every { anyObserveTotals() } returns flowOf(emptyList())

        repository().observeTotals(DataBrowserFilter(ruleIds = listOf("r1"), valueMin = 1.5, searchQuery = "ica")).first()

        verify(exactly = 1) {
            dataBrowserDao.observeTotals(
                ruleIds = listOf("r1"), hasRuleFilter = true,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 1.5, hasValueMinFilter = true,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "\"ica\"*", hasSearchFilter = true,
            )
        }
    }

    @Test
    fun `observeTotals turns a dao failure into an empty list instead of throwing`() = runTest(testDispatcher) {
        every { anyObserveTotals() } returns flow { throw SQLException("db closed") }

        repository().observeTotals(DataBrowserFilter()).first() shouldBe emptyList()
    }

    // ---- observeTopValues ----

    @Test
    fun `observeTopValues keeps the three most frequent values of each field`() = runTest(testDispatcher) {
        every { anyObserveTopValues() } returns flowOf(
            listOf(
                DataTopValueRow("Category", "Food", 4),
                DataTopValueRow("Merchant", "ICA", 9),
                DataTopValueRow("Merchant", "Coop", 5),
                DataTopValueRow("Merchant", "Lidl", 3),
                DataTopValueRow("Merchant", "Willys", 1),
            ),
        )

        val top = repository().observeTopValues(DataBrowserFilter()).first()

        top shouldBe listOf(
            DataTopValue("Category", "Food", 4),
            DataTopValue("Merchant", "ICA", 9),
            DataTopValue("Merchant", "Coop", 5),
            DataTopValue("Merchant", "Lidl", 3),
        )
    }

    @Test
    fun `observeTopValues passes the whole filter including search to the dao`() = runTest(testDispatcher) {
        every { anyObserveTopValues() } returns flowOf(emptyList())

        repository().observeTopValues(DataBrowserFilter(ruleIds = listOf("r1"), searchQuery = "ica")).first()

        verify(exactly = 1) {
            dataBrowserDao.observeTopValues(
                ruleIds = listOf("r1"), hasRuleFilter = true,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "\"ica\"*", hasSearchFilter = true,
            )
        }
    }

    @Test
    fun `observeTopValues turns a dao failure into an empty list instead of throwing`() = runTest(testDispatcher) {
        every { anyObserveTopValues() } returns flow { throw SQLException("db closed") }

        repository().observeTopValues(DataBrowserFilter()).first() shouldBe emptyList()
    }

    private fun MockKMatcherScope.anyObserveTopValues() = dataBrowserDao.observeTopValues(
        any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
    )

    private fun MockKMatcherScope.anyObserveTotals() = dataBrowserDao.observeTotals(
        any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
    )

    @Test
    fun `countRecords passes the value range to the dao`() = runTest(testDispatcher) {
        coEvery { dataBrowserDao.getRecordCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns 1

        repository().countRecords(DataBrowserFilter(valueMin = 10.0, valueMax = 20.0))

        coVerify(exactly = 1) {
            dataBrowserDao.getRecordCount(
                ruleIds = emptyList(), hasRuleFilter = false,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 10.0, hasValueMinFilter = true,
                valueMax = 20.0, hasValueMaxFilter = true,
                ftsQuery = "", hasSearchFilter = false,
            )
        }
    }

    // ---- statistics ----

    @Test
    fun `statistics maps a zero-data result without error`() = runTest(testDispatcher) {
        coEvery { dataBrowserDao.getCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns 0
        coEvery { dataBrowserDao.getMostActiveRule(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns null
        coEvery { dataBrowserDao.getPerRuleCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getPerAppCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getTrend(any(), any(), any(), any(), any(), any(), any()) } returns emptyList()

        val result = repository().statistics(DataBrowserFilter())

        val stats = result.getOrThrow()
        stats.total shouldBe 0
        stats.thisWeek shouldBe 0
        stats.mostActiveRuleName shouldBe null
        stats.perRule shouldBe emptyList()
        stats.perApp shouldBe emptyList()
        // 30-day trend window, every day filled in as a zero-count bucket
        stats.trend.size shouldBe 30
        stats.trend.all { it.count == 0 } shouldBe true
    }

    @Test
    fun `statistics fills zero-count trend days the group-by query omits`() = runTest(testDispatcher) {
        val today = LocalDate.ofInstant(Instant.ofEpochMilli(FIXED_NOW), ZoneId.systemDefault())
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
        coEvery { dataBrowserDao.getCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns 5
        coEvery { dataBrowserDao.getMostActiveRule(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            MostActiveRuleRow(ruleName = "Rule A", count = 5)
        coEvery { dataBrowserDao.getPerRuleCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            listOf(CountBucket("Rule A", 5))
        coEvery { dataBrowserDao.getPerAppCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            listOf(CountBucket("Test App", 5))
        coEvery { dataBrowserDao.getTrend(any(), any(), any(), any(), any(), any(), any()) } returns
            listOf(TrendPoint(date = today, count = 5))

        val result = repository().statistics(DataBrowserFilter())

        val stats = result.getOrThrow()
        stats.total shouldBe 5
        stats.mostActiveRuleName shouldBe "Rule A"
        stats.trend.size shouldBe 30
        stats.trend.first { it.date == today }.count shouldBe 5
        stats.trend.filter { it.date != today }.all { it.count == 0 } shouldBe true
    }

    @Test
    fun `statistics maps a dao failure to Result_failure`() = runTest(testDispatcher) {
        coEvery { dataBrowserDao.getCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } throws SQLException("db error")

        val result = repository().statistics(DataBrowserFilter())

        result.isFailure shouldBe true
    }

    @Test
    fun `statistics translates a non-empty filter into the exact DataBrowserFilter_toQueryParams shape`() = runTest(testDispatcher) {
        val filter = DataBrowserFilter(
            ruleIds = listOf("rule-1"),
            packageNames = listOf("com.test.app"),
            fieldTypes = listOf(RuleField.FieldType.NUMBER),
            dateFrom = 500L,
            dateTo = 2_000L,
        )
        coEvery { dataBrowserDao.getMostActiveRule(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns null
        coEvery { dataBrowserDao.getPerRuleCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getPerAppCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getTrend(any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        val weekStartMillis = LocalDate.ofInstant(Instant.ofEpochMilli(FIXED_NOW), ZoneId.systemDefault())
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        coEvery {
            dataBrowserDao.getCount(
                ruleIds = listOf("rule-1"), hasRuleFilter = true,
                packageNames = listOf("com.test.app"), hasPackageFilter = true,
                fieldTypes = listOf("NUMBER"), hasFieldTypeFilter = true,
                dateFrom = 500L, hasDateFromFilter = true,
                dateTo = 2_000L, hasDateToFilter = true,
            )
        } returns 3
        coEvery {
            dataBrowserDao.getCount(
                ruleIds = listOf("rule-1"), hasRuleFilter = true,
                packageNames = listOf("com.test.app"), hasPackageFilter = true,
                fieldTypes = listOf("NUMBER"), hasFieldTypeFilter = true,
                dateFrom = weekStartMillis, hasDateFromFilter = true,
                dateTo = 2_000L, hasDateToFilter = true,
            )
        } returns 1

        val result = repository().statistics(filter)

        val stats = result.getOrThrow()
        stats.total shouldBe 3
        stats.thisWeek shouldBe 1
        coVerify(exactly = 1) {
            dataBrowserDao.getCount(
                ruleIds = listOf("rule-1"), hasRuleFilter = true,
                packageNames = listOf("com.test.app"), hasPackageFilter = true,
                fieldTypes = listOf("NUMBER"), hasFieldTypeFilter = true,
                dateFrom = 500L, hasDateFromFilter = true,
                dateTo = 2_000L, hasDateToFilter = true,
            )
        }
    }

    @Test
    fun `statistics clamps thisWeek to the caller's dateFrom when it is later than the week start`() = runTest(testDispatcher) {
        // Given: a dateFrom set to just before FIXED_NOW, later than the current local week start
        val filter = DataBrowserFilter(dateFrom = FIXED_NOW - 1_000L)
        coEvery { dataBrowserDao.getMostActiveRule(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns null
        coEvery { dataBrowserDao.getPerRuleCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getPerAppCounts(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getTrend(any(), any(), any(), any(), any(), any(), any()) } returns emptyList()
        coEvery { dataBrowserDao.getCount(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns 0

        repository().statistics(filter)

        // Then: thisWeek's dateFrom is the caller's (later) dateFrom, not the earlier week start.
        // Both the `total` and `thisWeek` getCount calls end up with identical params here because
        // the clamp resolves to the same (later) dateFrom for both - exactly=2 confirms the clamp
        // actually took the caller's dateFrom branch rather than silently falling back to weekStart.
        coVerify(exactly = 2) {
            dataBrowserDao.getCount(
                ruleIds = emptyList(), hasRuleFilter = false,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = FIXED_NOW - 1_000L, hasDateFromFilter = true,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
            )
        }
    }

    // ---- browsePaged / searchPaged: dispatcher injection ----

    @Test
    fun `browsePaged builds its PagingSource via the injected DataBrowserDao`() = runTest(testDispatcher) {
        val pagingSource = mockk<PagingSource<Int, DataRecordHead>>()
        every {
            dataBrowserDao.getRecordHeadsPaged(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any())
        } returns pagingSource

        repository().browsePaged(DataBrowserFilter())

        // Constructing the Flow shouldn't eagerly invoke the DAO; the factory is lazy until
        // collected by a Pager. Verifying no exception is thrown on construction is sufficient
        // here since Paging3's load() internals are exercised by DataRecordPagingSourceTest.
    }

    @Test
    fun `browsePaged's PagingSource factory calls DataBrowserDao with the filter's own params and ignores the search text`() = runTest(testDispatcher) {
        every {
            dataBrowserDao.getRecordHeadsPaged(
                ruleIds = listOf("rule-1"), hasRuleFilter = true,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = listOf("CURRENCY"), hasFieldTypeFilter = true,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "", hasSearchFilter = false,
                sortKey = DataSort.RULE_ASC.ordinal,
            )
        } returns mockk(relaxed = true)
        val filter = DataBrowserFilter(
            ruleIds = listOf("rule-1"),
            fieldTypes = listOf(RuleField.FieldType.CURRENCY),
            searchQuery = "ignored",
            sort = DataSort.RULE_ASC,
        )

        // Collecting the first emission is enough to force the Pager to invoke the lazy
        // pagingSourceFactory once, without exercising real Paging3 load() internals.
        runCatching { repository().browsePaged(filter).first() }

        coVerify(exactly = 1) {
            dataBrowserDao.getRecordHeadsPaged(
                ruleIds = listOf("rule-1"), hasRuleFilter = true,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = listOf("CURRENCY"), hasFieldTypeFilter = true,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "", hasSearchFilter = false,
                sortKey = DataSort.RULE_ASC.ordinal,
            )
        }
    }

    @Test
    fun `searchPaged's PagingSource factory calls DataBrowserDao with the sanitized search expression`() = runTest(testDispatcher) {
        every {
            dataBrowserDao.getRecordHeadsPaged(
                ruleIds = emptyList(), hasRuleFilter = false,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "\"acme\"*", hasSearchFilter = true,
                sortKey = DataSort.DATE_DESC.ordinal,
            )
        } returns mockk(relaxed = true)
        val filter = DataBrowserFilter(searchQuery = "acme")

        runCatching { repository().searchPaged(filter).first() }

        coVerify(exactly = 1) {
            dataBrowserDao.getRecordHeadsPaged(
                ruleIds = emptyList(), hasRuleFilter = false,
                packageNames = emptyList(), hasPackageFilter = false,
                fieldTypes = emptyList(), hasFieldTypeFilter = false,
                dateFrom = 0L, hasDateFromFilter = false,
                dateTo = Long.MAX_VALUE, hasDateToFilter = false,
                valueMin = 0.0, hasValueMinFilter = false,
                valueMax = 0.0, hasValueMaxFilter = false,
                ftsQuery = "\"acme\"*", hasSearchFilter = true,
                sortKey = DataSort.DATE_DESC.ordinal,
            )
        }
    }
}

private const val FIXED_NOW = 1_784_275_200_000L // 2026-07-16T00:00:00Z-ish, exact instant irrelevant to date-window math
