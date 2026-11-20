package dev.gaferneira.notificapp.core.data.local.dao

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.entity.ExtractedFieldValueEntity
import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleActionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleConditionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleExecutionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleFieldEntity
import dev.gaferneira.notificapp.domain.model.DataSort
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Record-level Data Browser queries against a real in-memory Room DB: one head per execution that has
 * values, field type / search matching on ANY value, sorting, counting, batched value loading and
 * record deletion.
 *
 * Seed: e1 (Alpha app, t=1000) Merchant "ICA Maxi" + Amount; e2 (Beta app, t=2000) Merchant "Coop" +
 * Amount + Date; e3 is a dry run with a value; e4 has no values at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataRecordQueriesTest {

    private lateinit var database: AppDatabase
    private val dao get() = database.dataBrowserDao()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking { seed() }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Suppress("LongParameterList") // test fixture builder
    private suspend fun heads(
        fieldTypes: List<String> = emptyList(),
        search: String = "",
        sort: DataSort = DataSort.DATE_DESC,
        ruleIds: List<String> = emptyList(),
        packages: List<String> = emptyList(),
        valueMin: Double? = null,
        valueMax: Double? = null,
    ): List<String> {
        val source = dao.getRecordHeadsPaged(
            ruleIds = ruleIds, hasRuleFilter = ruleIds.isNotEmpty(),
            packageNames = packages, hasPackageFilter = packages.isNotEmpty(),
            fieldTypes = fieldTypes, hasFieldTypeFilter = fieldTypes.isNotEmpty(),
            dateFrom = 0L, hasDateFromFilter = false,
            dateTo = Long.MAX_VALUE, hasDateToFilter = false,
            valueMin = valueMin ?: 0.0, hasValueMinFilter = valueMin != null,
            valueMax = valueMax ?: 0.0, hasValueMaxFilter = valueMax != null,
            ftsQuery = FtsQuerySanitizer.toMatchExpression(search), hasSearchFilter = search.isNotBlank(),
            sortKey = sort.ordinal,
        )
        val page = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
        return (page as PagingSource.LoadResult.Page).data.map { it.executionId }
    }

    private suspend fun count(
        fieldTypes: List<String> = emptyList(),
        search: String = "",
        valueMin: Double? = null,
        valueMax: Double? = null,
    ): Int = dao.getRecordCount(
        ruleIds = emptyList(), hasRuleFilter = false,
        packageNames = emptyList(), hasPackageFilter = false,
        fieldTypes = fieldTypes, hasFieldTypeFilter = fieldTypes.isNotEmpty(),
        dateFrom = 0L, hasDateFromFilter = false,
        dateTo = Long.MAX_VALUE, hasDateToFilter = false,
        valueMin = valueMin ?: 0.0, hasValueMinFilter = valueMin != null,
        valueMax = valueMax ?: 0.0, hasValueMaxFilter = valueMax != null,
        ftsQuery = FtsQuerySanitizer.toMatchExpression(search), hasSearchFilter = search.isNotBlank(),
    )

    private suspend fun sortedIds(
        sort: DataSort = DataSort.DATE_DESC,
        valueMin: Double? = null,
        valueMax: Double? = null,
    ): List<String> = dao.getSortedExecutionIds(
        ruleIds = emptyList(), hasRuleFilter = false,
        packageNames = emptyList(), hasPackageFilter = false,
        fieldTypes = emptyList(), hasFieldTypeFilter = false,
        dateFrom = 0L, hasDateFromFilter = false,
        dateTo = Long.MAX_VALUE, hasDateToFilter = false,
        valueMin = valueMin ?: 0.0, hasValueMinFilter = valueMin != null,
        valueMax = valueMax ?: 0.0, hasValueMaxFilter = valueMax != null,
        ftsQuery = "", hasSearchFilter = false,
        sortKey = sort.ordinal,
    )

    private fun totals(
        packages: List<String> = emptyList(),
        valueMin: Double? = null,
        valueMax: Double? = null,
    ): Flow<List<DataTotalRow>> = dao.observeTotals(
        ruleIds = emptyList(), hasRuleFilter = false,
        packageNames = packages, hasPackageFilter = packages.isNotEmpty(),
        fieldTypes = emptyList(), hasFieldTypeFilter = false,
        dateFrom = 0L, hasDateFromFilter = false,
        dateTo = Long.MAX_VALUE, hasDateToFilter = false,
        valueMin = valueMin ?: 0.0, hasValueMinFilter = valueMin != null,
        valueMax = valueMax ?: 0.0, hasValueMaxFilter = valueMax != null,
        ftsQuery = "", hasSearchFilter = false,
    )

    private fun topValues(
        packages: List<String> = emptyList(),
        search: String = "",
    ): Flow<List<DataTopValueRow>> = dao.observeTopValues(
        ruleIds = emptyList(), hasRuleFilter = false,
        packageNames = packages, hasPackageFilter = packages.isNotEmpty(),
        fieldTypes = emptyList(), hasFieldTypeFilter = false,
        dateFrom = 0L, hasDateFromFilter = false,
        dateTo = Long.MAX_VALUE, hasDateToFilter = false,
        valueMin = 0.0, hasValueMinFilter = false,
        valueMax = 0.0, hasValueMaxFilter = false,
        ftsQuery = FtsQuerySanitizer.toMatchExpression(search), hasSearchFilter = search.isNotBlank(),
    )

    /** Three more captures: e5 and e6 at Coop, e7 with a blank merchant, plus an out-of-order older amount on e5. */
    private suspend fun seedMoreCaptures() {
        val executionDao = database.ruleExecutionDao()
        executionDao.upsert(execution("e5", "n1", 500L))
        executionDao.upsert(execution("e6", "n2", 5_000L))
        executionDao.upsert(execution("e7", "n1", 6_000L))
        database.extractedFieldValueDao().insertAll(
            listOf(
                value("v10", "e5", "f-merchant", "Merchant", "STRING", text = "Coop"),
                value("v11", "e5", "f-amount", "Amount", "CURRENCY", number = 5.0),
                value("v12", "e6", "f-merchant", "Merchant", "STRING", text = "Coop"),
                value("v13", "e7", "f-merchant", "Merchant", "STRING", text = "   "),
            ),
        )
    }

    @Test
    fun `one head per execution with values, newest first, without dry runs or empty executions`() = runBlocking<Unit> {
        heads() shouldBe listOf("e2", "e1")
    }

    @Test
    fun `the head carries rule, app and notification of its execution`() = runBlocking<Unit> {
        val source = dao.getRecordHeadsPaged(
            emptyList(), false, emptyList(), false, emptyList(), false, 0L, false, Long.MAX_VALUE, false,
            0.0, false, 0.0, false, "", false, 0,
        )
        val page = source.load(PagingSource.LoadParams.Refresh(null, 50, false)) as PagingSource.LoadResult.Page

        val newest = page.data.first()

        newest.ruleName shouldBe "Bank"
        newest.appName shouldBe "Beta"
        newest.packageName shouldBe "com.b"
        newest.notificationId shouldBe "n2"
        newest.createdAt shouldBe 2_000L
    }

    @Test
    fun `a field type matches the record when any of its values has that type`() = runBlocking<Unit> {
        heads(fieldTypes = listOf("DATE")) shouldBe listOf("e2")
        heads(fieldTypes = listOf("CURRENCY")) shouldBe listOf("e2", "e1")
        heads(fieldTypes = listOf("DATE", "STRING")) shouldBe listOf("e2", "e1")
    }

    @Test
    fun `a search hit on one value returns the record`() = runBlocking<Unit> {
        heads(search = "ICA") shouldBe listOf("e1")
        heads(search = "coop") shouldBe listOf("e2")
        heads(search = "nothing-like-this") shouldBe emptyList()
    }

    @Test
    fun `search and field type are independent conditions on the same record`() = runBlocking<Unit> {
        // "ICA" is a STRING value but e1 also has a CURRENCY value: the record satisfies both.
        heads(fieldTypes = listOf("CURRENCY"), search = "ICA") shouldBe listOf("e1")
        // e1 has no DATE value at all.
        heads(fieldTypes = listOf("DATE"), search = "ICA") shouldBe emptyList()
    }

    @Test
    fun `rule and app filters constrain the execution`() = runBlocking<Unit> {
        heads(packages = listOf("com.a")) shouldBe listOf("e1")
        heads(ruleIds = listOf("rule-1"), packages = listOf("com.b")) shouldBe listOf("e2")
        heads(ruleIds = listOf("other")) shouldBe emptyList()
    }

    @Test
    fun `sorting by date, app and rule reorders without changing the set`() = runBlocking<Unit> {
        heads(sort = DataSort.DATE_ASC) shouldBe listOf("e1", "e2")
        heads(sort = DataSort.APP_ASC) shouldBe listOf("e1", "e2")
        heads(sort = DataSort.APP_DESC) shouldBe listOf("e2", "e1")
        heads(sort = DataSort.RULE_ASC) shouldBe listOf("e2", "e1") // equal rule names fall back to newest first
    }

    @Test
    fun `field sorts have no meaning for records and fall back to newest first`() = runBlocking<Unit> {
        heads(sort = DataSort.FIELD_ASC) shouldBe listOf("e2", "e1")
        heads(sort = DataSort.FIELD_DESC) shouldBe listOf("e2", "e1")
    }

    @Test
    fun `the count equals the number of heads for the same filter`() = runBlocking<Unit> {
        count() shouldBe 2
        count(fieldTypes = listOf("DATE")) shouldBe 1
        count(search = "ICA") shouldBe 1
        count(search = "nothing-like-this") shouldBe 0
    }

    @Test
    fun `a value range matches a record when any numeric value is inside it`() = runBlocking<Unit> {
        heads(valueMin = 100.0) shouldBe listOf("e1")
        heads(valueMax = 100.0) shouldBe listOf("e2")
        heads(valueMin = 80.0, valueMax = 80.0) shouldBe listOf("e2") // bounds are inclusive
        heads(valueMin = 80.0, valueMax = 249.9) shouldBe listOf("e2", "e1")
        heads(valueMin = 1_000.0) shouldBe emptyList()
    }

    @Test
    fun `a value range only considers number and currency values`() = runBlocking<Unit> {
        // The DATE value of e2 has no value_number, and string values never match a numeric range.
        heads(valueMin = 0.0, valueMax = 10.0) shouldBe emptyList()
    }

    @Test
    fun `value range combines with the other filters and the count and ids follow it`() = runBlocking<Unit> {
        heads(valueMin = 80.0, packages = listOf("com.a")) shouldBe listOf("e1")
        count(valueMin = 100.0) shouldBe 1
        count(valueMax = 100.0, search = "coop") shouldBe 1
        count(valueMin = 100.0, search = "coop") shouldBe 0
        sortedIds(valueMax = 100.0) shouldBe listOf("e2")
    }

    @Test
    fun `sorted execution ids follow the requested sort`() = runBlocking<Unit> {
        sortedIds(sort = DataSort.DATE_ASC) shouldBe listOf("e1", "e2")
        sortedIds(sort = DataSort.DATE_DESC) shouldBe listOf("e2", "e1")
    }

    @Test
    fun `totals group numeric values by field and unit over the matching records`() = runBlocking<Unit> {
        val totals = totals().first()

        totals.map { it.fieldName to it.unit } shouldBe listOf("Amount" to null)
        totals.single().sum shouldBe (329.9 plusOrMinus TOLERANCE)
        totals.single().count shouldBe 2
        totals.single().fieldType shouldBe "CURRENCY"
    }

    @Test
    fun `totals follow the filter and exclude dry runs and records without values`() = runBlocking<Unit> {
        totals(packages = listOf("com.a")).first().single().sum shouldBe (249.9 plusOrMinus TOLERANCE)
        totals(valueMax = 100.0).first().single().sum shouldBe 80.0 // the whole matching record counts
        totals(valueMin = 1_000.0).first() shouldBe emptyList()
    }

    @Test
    fun `totals never mix units`() = runBlocking<Unit> {
        database.extractedFieldValueDao().insertAll(
            listOf(
                value("v7", "e1", "f-amount", "Amount", "CURRENCY", number = 10.0, unit = "SEK"),
                value("v8", "e2", "f-amount", "Amount", "CURRENCY", number = 5.0, unit = "EUR"),
                value("v9", "e2", "f-amount", "Amount", "CURRENCY", number = 7.0, unit = "EUR"),
            ),
        )

        val totals = totals().first()

        totals.map { Triple(it.fieldName, it.unit, Math.round(it.sum * 100)) } shouldContainExactlyInAnyOrder listOf(
            Triple("Amount", null, 32_990L),
            Triple("Amount", "SEK", 1_000L),
            Triple("Amount", "EUR", 1_200L),
        )
    }

    @Test
    fun `totals re-emit when a matching value is deleted`() = runBlocking<Unit> {
        val emissions = mutableListOf<List<DataTotalRow>>()
        val job = launch(Dispatchers.Unconfined) { totals().toList(emissions) }
        yield()
        database.dataBrowserDao().deleteByExecutionIds(listOf("e1"))
        withTimeout(5_000) { while (emissions.size < 2) delay(20) }
        job.cancel()

        emissions.last().single().sum shouldBe 80.0
    }

    @Test
    fun `totals carry the smallest and largest value of each group`() = runBlocking<Unit> {
        val total = totals().first().single()

        total.minValue shouldBe 80.0
        total.maxValue shouldBe 249.9
    }

    @Test
    fun `latest value is the one of the most recent capture, not the largest or last inserted`() = runBlocking<Unit> {
        seedMoreCaptures() // e5 (t=500, amount 5.0) is inserted last but is the oldest capture

        val total = totals().first().single()

        total.fieldName shouldBe "Amount"
        total.latest shouldBe 80.0
    }

    @Test
    fun `latest value follows the filter`() = runBlocking<Unit> {
        totals(packages = listOf("com.a")).first().single().latest shouldBe (249.9 plusOrMinus TOLERANCE)
        // e2 (80.0) is the newest capture overall but falls outside the range, so e1 is the latest here.
        totals(valueMin = 100.0).first().single().latest shouldBe (249.9 plusOrMinus TOLERANCE)
    }

    @Test
    fun `latest values never mix units`() = runBlocking<Unit> {
        database.extractedFieldValueDao().insertAll(
            listOf(value("v7", "e2", "f-amount", "Amount", "CURRENCY", number = 7.0, unit = "EUR")),
        )

        totals().first().associate { it.unit to it.latest } shouldBe mapOf(null to 80.0, "EUR" to 7.0)
    }

    @Test
    fun `top values count identical text values per field, most frequent first, ties alphabetical`() = runBlocking<Unit> {
        seedMoreCaptures()

        topValues().first().map { Triple(it.fieldName, it.valueText, it.count) } shouldBe listOf(
            Triple("Merchant", "Coop", 3),
            Triple("Merchant", "ICA Maxi", 1),
        )
    }

    @Test
    fun `top values skip dry runs, blank text and non-text fields`() = runBlocking<Unit> {
        seedMoreCaptures()

        val values = topValues().first().map { it.valueText }

        values.contains("Dry run shop") shouldBe false
        values.any { it.isBlank() } shouldBe false
        topValues().first().all { it.fieldName == "Merchant" } shouldBe true
    }

    @Test
    fun `top values follow the filter`() = runBlocking<Unit> {
        seedMoreCaptures()

        topValues(packages = listOf("com.a")).first().map { it.valueText to it.count } shouldBe listOf("Coop" to 1, "ICA Maxi" to 1)
        topValues(search = "ica").first().map { it.valueText } shouldBe listOf("ICA Maxi")
    }

    @Test
    fun `top values re-emit when a matching value is deleted`() = runBlocking<Unit> {
        val emissions = mutableListOf<List<DataTopValueRow>>()
        val job = launch(Dispatchers.Unconfined) { topValues().toList(emissions) }
        yield()
        database.dataBrowserDao().deleteByExecutionIds(listOf("e1"))
        withTimeout(5_000) { while (emissions.size < 2) delay(20) }
        job.cancel()

        emissions.last().map { it.valueText } shouldBe listOf("Coop")
    }

    @Test
    fun `field profile lists distinct fields in extraction order for the given executions`() = runBlocking<Unit> {
        dao.getFieldProfile(listOf("e1", "e2")).map { it.fieldName } shouldBe listOf("Merchant", "Amount", "Date")
        dao.getFieldProfile(listOf("e1")).map { it.fieldName } shouldBe listOf("Merchant", "Amount")
        dao.getFieldProfile(emptyList()) shouldBe emptyList()
    }

    @Test
    fun `rule field names come back in the rule's field order`() = runBlocking<Unit> {
        dao.getRuleFieldNames("rule-1") shouldBe listOf("Merchant", "Amount", "Date")
        dao.getRuleFieldNames("unknown") shouldBe emptyList()
    }

    @Test
    fun `values for executions come back in extraction order, all of them`() = runBlocking<Unit> {
        val values = dao.getValuesForExecutions(listOf("e1", "e2"))

        values.filter { it.executionId == "e1" }.map { it.fieldName } shouldBe listOf("Merchant", "Amount")
        values.filter { it.executionId == "e2" }.map { it.fieldName } shouldBe listOf("Merchant", "Amount", "Date")
    }

    @Test
    fun `deleting a record's values removes it from the list and leaves other records`() = runBlocking<Unit> {
        val deleted = dao.deleteByExecutionIds(listOf("e1"))

        deleted shouldBe 2
        heads() shouldBe listOf("e2")
        dao.getValuesForExecutions(listOf("e2")).size shouldBe 3
    }

    @Test
    fun `only executions that still have values are reported`() = runBlocking<Unit> {
        dao.getExecutionIdsWithValues(listOf("e1", "e4")) shouldBe listOf("e1")
    }

    private suspend fun seed() {
        val notificationDao = database.notificationDao()
        notificationDao.upsert(notification("n1", "com.a", "Alpha"))
        notificationDao.upsert(notification("n2", "com.b", "Beta"))
        database.ruleDao().saveRuleWithRelatedData(
            rule = RuleEntity(id = "rule-1", name = "Bank", description = null, category = null),
            fields = listOf(
                field("f-merchant", "Merchant", "STRING"),
                field("f-amount", "Amount", "CURRENCY"),
                field("f-date", "Date", "DATE"),
            ),
            conditions = listOf(RuleConditionEntity(id = "c1", ruleId = "rule-1", payload = "{}")),
            actions = listOf(RuleActionEntity(id = "action-1", ruleId = "rule-1", type = "SAVE_DATA")),
            apps = listOf("com.a", "com.b"),
        )
        val executionDao = database.ruleExecutionDao()
        executionDao.upsert(execution("e1", "n1", 1_000L))
        executionDao.upsert(execution("e2", "n2", 2_000L))
        executionDao.upsert(execution("e3", "n1", 3_000L, dryRun = true))
        executionDao.upsert(execution("e4", "n1", 4_000L))
        database.extractedFieldValueDao().insertAll(
            listOf(
                value("v1", "e1", "f-merchant", "Merchant", "STRING", text = "ICA Maxi"),
                value("v2", "e1", "f-amount", "Amount", "CURRENCY", text = "249.90 kr", number = 249.9),
                value("v3", "e2", "f-merchant", "Merchant", "STRING", text = "Coop"),
                value("v4", "e2", "f-amount", "Amount", "CURRENCY", text = "80 kr", number = 80.0),
                value("v5", "e2", "f-date", "Date", "DATE", epochDay = 20_000L),
                value("v6", "e3", "f-merchant", "Merchant", "STRING", text = "Dry run shop"),
            ),
        )
    }

    private fun notification(id: String, pkg: String, app: String) = NotificationEntity(
        id = id,
        packageName = pkg,
        appName = app,
        title = "t",
        content = "c",
        rawContent = "raw",
        timestamp = 1L,
    )

    // The execution snapshots its notification's app (n1 = Alpha, anything else = Beta), as production does.
    private fun execution(id: String, notificationId: String, createdAt: Long, dryRun: Boolean = false) = RuleExecutionEntity(
        id = id,
        notificationId = notificationId,
        packageName = if (notificationId == "n1") "com.a" else "com.b",
        appName = if (notificationId == "n1") "Alpha" else "Beta",
        notificationTimestamp = 1L,
        ruleId = "rule-1",
        ruleName = "Bank",
        wasDryRun = dryRun,
        createdAt = createdAt,
    )

    private fun field(id: String, name: String, type: String) = RuleFieldEntity(
        id = id,
        actionId = "action-1",
        name = name,
        fieldType = type,
        methodConfig = "{}",
    )

    @Suppress("LongParameterList")
    private fun value(
        id: String,
        executionId: String,
        fieldId: String,
        name: String,
        type: String,
        text: String? = null,
        number: Double? = null,
        epochDay: Long? = null,
        unit: String? = null,
    ) = ExtractedFieldValueEntity(
        id = id,
        ruleExecutionId = executionId,
        ruleFieldId = fieldId,
        fieldName = name,
        fieldType = type,
        valueText = text,
        valueNumber = number,
        valueEpochDay = epochDay,
        valueUnit = unit,
    )
}

private const val TOLERANCE = 0.0001
