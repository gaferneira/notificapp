package dev.gaferneira.notificapp.core.data.local.dao

import android.content.Context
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
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Retention removes the raw notification only: executions and their extracted values are captured
 * data and stay until the user deletes them (`rule_executions.notification_id` is `ON DELETE SET NULL`
 * and the execution snapshots the app / capture time it needs once the notification is gone).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RetentionKeepsCapturedDataTest {

    private lateinit var database: AppDatabase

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

    @Test
    fun `retention keeps the execution and its values and nulls the notification id`() = runBlocking<Unit> {
        database.notificationDao().deleteOlderThan(before = 5_000L)

        database.notificationDao().getCount() shouldBe 0
        val execution = database.ruleExecutionDao().getAll().single()
        execution.id shouldBe EXECUTION_ID
        execution.notificationId shouldBe null
        database.extractedFieldValueDao().getCount() shouldBe 2
    }

    @Test
    fun `retention keeps the execution's app and capture time snapshot`() = runBlocking<Unit> {
        database.notificationDao().deleteOlderThan(before = 5_000L)

        val execution = database.ruleExecutionDao().getAll().single()
        execution.packageName shouldBe "com.example"
        execution.appName shouldBe "Example"
        execution.notificationTimestamp shouldBe 1_000L
        execution.notificationUtcOffsetMinutes shouldBe 120
    }

    @Test
    fun `data browser records and statistics still return them after retention`() = runBlocking<Unit> {
        database.notificationDao().deleteOlderThan(before = 5_000L)
        val dao = database.dataBrowserDao()
        val none = emptyList<String>()

        dao.getCount(none, false, none, false, none, false, 0L, false, 0L, false) shouldBe 2
        dao.getPerAppCounts(none, false, none, false, none, false, 0L, false, 0L, false)
            .map { it.label to it.count } shouldBe listOf("Example" to 2)
        // The app filter reads the execution's snapshot, not the (gone) notification.
        dao.getCount(none, false, listOf("com.example"), true, none, false, 0L, false, 0L, false) shouldBe 2
        dao.getTrend(none, false, none, false, none, false, 0L).sumOf { it.count } shouldBe 2

        val ids = dao.getSortedExecutionIds(
            none, false, none, false, none, false, 0L, false, 0L, false, 0.0, false, 0.0, false, "", false, 0,
        )
        ids shouldBe listOf(EXECUTION_ID)
        val rows = dao.getValuesForExecutions(ids)
        rows.map { it.packageName }.distinct() shouldBe listOf("com.example")
        rows.map { it.appName }.distinct() shouldBe listOf("Example")
        rows.map { it.notificationId }.distinct() shouldBe listOf(null)
        rows.map { it.notificationTitle }.distinct() shouldBe listOf(null)
    }

    @Test
    fun `recent activity, rule stats and numeric totals survive retention`() = runBlocking<Unit> {
        database.notificationDao().deleteOlderThan(before = 5_000L)
        val executions = database.ruleExecutionDao()

        val recent = executions.observeRecentActivity(10).first().single()
        recent.notificationId shouldBe null
        recent.appName shouldBe "Example"
        recent.notificationTitle shouldBe null
        executions.observeRuleStats(RULE_ID, 0L, 0L).first().total shouldBe 1
        database.extractedFieldValueDao().observeNumericTotalsBetween(0L, Long.MAX_VALUE).first().single().sum shouldBe 42.5
        executions.getRecentExecutionsForPackageSince("com.example", 0L).map { it.id } shouldBe listOf(EXECUTION_ID)
    }

    @Test
    fun `clear all data removes notifications, executions and values but keeps rules`() = runBlocking<Unit> {
        database.notificationDao().deleteAllWithCollectedData()

        database.notificationDao().getCount() shouldBe 0
        database.ruleExecutionDao().getCount() shouldBe 0
        database.extractedFieldValueDao().getCount() shouldBe 0
        database.ruleDao().getCount() shouldBe 1
    }

    @Test
    fun `clear all data also removes executions orphaned by an earlier retention sweep`() = runBlocking<Unit> {
        database.notificationDao().deleteOlderThan(before = 5_000L)

        database.notificationDao().deleteAllWithCollectedData()

        database.ruleExecutionDao().getCount() shouldBe 0
        database.extractedFieldValueDao().getCount() shouldBe 0
    }

    @Test
    fun `deleting a notification explicitly removes its executions and values`() = runBlocking<Unit> {
        database.notificationDao().deleteWithCollectedData(NOTIFICATION_ID)

        database.notificationDao().getCount() shouldBe 0
        database.ruleExecutionDao().getCount() shouldBe 0
        database.extractedFieldValueDao().getCount() shouldBe 0
    }

    @Test
    fun `deleting several notifications removes their executions and values and leaves the others`() = runBlocking<Unit> {
        database.notificationDao().upsert(
            NotificationEntity(id = "notification-2", packageName = "com.example", appName = "Example", title = "t", content = "c", rawContent = "raw", timestamp = 2_000L),
        )
        database.notificationDao().upsert(
            NotificationEntity(id = "notification-3", packageName = "com.example", appName = "Example", title = "t", content = "c", rawContent = "raw", timestamp = 3_000L),
        )
        database.ruleExecutionDao().upsert(
            RuleExecutionEntity(id = "execution-3", notificationId = "notification-3", ruleId = RULE_ID, ruleName = "Bank", packageName = "com.example"),
        )

        database.notificationDao().deleteManyWithCollectedData(listOf(NOTIFICATION_ID, "notification-2"))

        database.notificationDao().getCount() shouldBe 1
        database.ruleExecutionDao().getAll().map { it.id } shouldBe listOf("execution-3")
        database.extractedFieldValueDao().getCount() shouldBe 0
    }

    @Test
    fun `deleting more notifications than one sql statement can bind works in chunks`() = runBlocking<Unit> {
        val ids = (1..1_200).map { "bulk-$it" }
        ids.forEach {
            database.notificationDao().upsert(
                NotificationEntity(id = it, packageName = "com.example", appName = "Example", title = "t", content = "c", rawContent = "raw", timestamp = 1L),
            )
        }

        database.notificationDao().deleteManyWithCollectedData(ids + NOTIFICATION_ID)

        database.notificationDao().getCount() shouldBe 0
        database.ruleExecutionDao().getCount() shouldBe 0
    }

    @Test
    fun `deleting an app's data removes its executions even when their notification is already gone`() = runBlocking<Unit> {
        database.notificationDao().deleteOlderThan(before = 5_000L)

        database.notificationDao().deleteByPackageNameWithCollectedData("com.example")

        database.ruleExecutionDao().getCount() shouldBe 0
        database.extractedFieldValueDao().getCount() shouldBe 0
    }

    @Test
    fun `deleting one app's data leaves other apps' executions`() = runBlocking<Unit> {
        database.ruleExecutionDao().upsert(
            RuleExecutionEntity(
                id = "execution-other",
                notificationId = null,
                ruleId = RULE_ID,
                ruleName = "Bank",
                packageName = "com.other",
            ),
        )

        database.notificationDao().deleteByPackageNameWithCollectedData("com.example")

        database.ruleExecutionDao().getAll().map { it.id } shouldBe listOf("execution-other")
    }

    private suspend fun seed() {
        database.notificationDao().upsert(
            NotificationEntity(
                id = NOTIFICATION_ID,
                packageName = "com.example",
                appName = "Example",
                title = "t",
                content = "c",
                rawContent = "raw",
                timestamp = 1_000L,
                utcOffsetMinutes = 120,
            ),
        )
        database.ruleDao().saveRuleWithRelatedData(
            rule = RuleEntity(id = RULE_ID, name = "Bank", description = null, category = null),
            fields = listOf(
                RuleFieldEntity(id = "f-amount", actionId = ACTION_ID, name = "Amount", fieldType = "CURRENCY", methodConfig = "{}"),
                RuleFieldEntity(id = "f-label", actionId = ACTION_ID, name = "Label", fieldType = "STRING", methodConfig = "{}"),
            ),
            conditions = listOf(RuleConditionEntity(id = "c1", ruleId = RULE_ID, payload = "{}")),
            actions = listOf(RuleActionEntity(id = ACTION_ID, ruleId = RULE_ID, type = "SAVE_DATA")),
            apps = listOf("com.example"),
        )
        seedExecution()
    }

    private suspend fun seedExecution() {
        database.ruleExecutionDao().upsert(
            RuleExecutionEntity(
                id = EXECUTION_ID,
                notificationId = NOTIFICATION_ID,
                ruleId = RULE_ID,
                ruleName = "Bank",
                packageName = "com.example",
                appName = "Example",
                notificationTimestamp = 1_000L,
                notificationUtcOffsetMinutes = 120,
                createdAt = 1_500L,
            ),
        )
        database.extractedFieldValueDao().insertAll(
            listOf(
                ExtractedFieldValueEntity(
                    id = "v-amount",
                    ruleExecutionId = EXECUTION_ID,
                    ruleFieldId = "f-amount",
                    fieldName = "Amount",
                    fieldType = "CURRENCY",
                    valueText = "42.5",
                    valueNumber = 42.5,
                    valueEpochDay = null,
                ),
                ExtractedFieldValueEntity(
                    id = "v-label",
                    ruleExecutionId = EXECUTION_ID,
                    ruleFieldId = "f-label",
                    fieldName = "Label",
                    fieldType = "STRING",
                    valueText = "x",
                    valueNumber = null,
                    valueEpochDay = null,
                ),
            ),
        )
    }

    private companion object {
        const val RULE_ID = "rule-1"
        const val ACTION_ID = "action-1"
        const val NOTIFICATION_ID = "notification-1"
        const val EXECUTION_ID = "execution-1"
    }
}
