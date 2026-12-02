package dev.gaferneira.notificapp.core.data.local.dao

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.entity.NotificationEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleExecutionEntity
import dev.gaferneira.notificapp.core.data.local.mapper.RuleExecutionMapper
import dev.gaferneira.notificapp.core.data.repository.toModel
import dev.gaferneira.notificapp.domain.model.ActionOutcome
import dev.gaferneira.notificapp.domain.model.ActionResult
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.NotificationOutcome
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The paged inbox queries return each notification with its rule-outcome summary (executions, live
 * executions, any failed action) in the same query, and the row maps to the domain [NotificationOutcome].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InboxOutcomeQueryTest {

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun notification(id: String, timestamp: Long) = NotificationEntity(
        id = id,
        packageName = "com.example",
        appName = "Example",
        title = "title $id",
        content = "content $id",
        rawContent = "title $id content $id",
        timestamp = timestamp,
    )

    private fun execution(
        id: String,
        notificationId: String,
        wasDryRun: Boolean = false,
        vararg outcomes: ActionOutcome?,
    ) = RuleExecutionEntity(
        id = id,
        notificationId = notificationId,
        ruleId = null,
        ruleName = "Rule",
        actionResults = RuleExecutionMapper.encodeActionResults(
            outcomes.mapIndexed { i, outcome -> ActionResult("a$i", ActionType.DISMISS_NOTIFICATION, outcome) },
        ),
        wasDryRun = wasDryRun,
    )

    private suspend fun page(
        isProcessed: Boolean? = null,
    ): Map<String, NotificationOutcome> {
        val source = database.notificationDao()
            .getFilteredPaged(emptyList(), hasPackageFilter = false, isProcessed = isProcessed, since = null)
        val result = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false))
        return (result as PagingSource.LoadResult.Page).data.associate { it.notification.id to it.toModel().outcome }
    }

    private suspend fun seed() {
        val notifications = database.notificationDao()
        listOf("none", "handled", "dry", "failed", "mixed").forEachIndexed { i, id -> notifications.upsert(notification(id, 1_000L - i)) }
        val executions = database.ruleExecutionDao()
        executions.upsertAll(
            listOf(
                execution("e1", "handled", false, ActionOutcome.SUCCESS),
                execution("e2", "handled", false, ActionOutcome.SUCCESS, ActionOutcome.SKIPPED),
                execution("e3", "dry", true, null),
                execution("e4", "failed", false, ActionOutcome.FAILED),
                execution("e5", "mixed", true, null),
                execution("e6", "mixed", false, ActionOutcome.SUCCESS),
            ),
        )
    }

    @Test
    fun `notification without executions has no outcome`() = runBlocking<Unit> {
        seed()

        page()["none"] shouldBe NotificationOutcome.None
    }

    @Test
    fun `live executions count as handled and not failed`() = runBlocking<Unit> {
        seed()

        page()["handled"] shouldBe NotificationOutcome(executionCount = 2, liveExecutionCount = 2, hasFailedAction = false)
    }

    @Test
    fun `dry run only executions are flagged`() = runBlocking<Unit> {
        seed()

        val outcome = page().getValue("dry")

        outcome shouldBe NotificationOutcome(executionCount = 1, liveExecutionCount = 0, hasFailedAction = false)
        outcome.isDryRunOnly shouldBe true
    }

    @Test
    fun `a failed action is flagged`() = runBlocking<Unit> {
        seed()

        page()["failed"] shouldBe NotificationOutcome(executionCount = 1, liveExecutionCount = 1, hasFailedAction = true)
    }

    @Test
    fun `dry run alongside a live run is not dry run only`() = runBlocking<Unit> {
        seed()

        val outcome = page().getValue("mixed")

        outcome shouldBe NotificationOutcome(executionCount = 2, liveExecutionCount = 1, hasFailedAction = false)
        outcome.isDryRunOnly shouldBe false
    }

    @Test
    fun `the status filter still applies to the projected query`() = runBlocking<Unit> {
        seed()
        database.notificationDao().markAsProcessed("handled")

        page(isProcessed = true).keys shouldBe setOf("handled")
    }
}
