package dev.gaferneira.notificapp.core.data.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.entity.RuleActionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleConditionEntity
import dev.gaferneira.notificapp.core.data.local.entity.RuleEntity
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bulk delete / enable / disable go through single DAO transactions, including past the id-chunk size. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuleDaoBulkTest {

    private lateinit var database: AppDatabase
    private lateinit var ruleDao: RuleDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ruleDao = database.ruleDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun seed(id: String) {
        ruleDao.saveRuleWithRelatedData(
            rule = RuleEntity(id = id, name = id, description = null, category = null),
            fields = emptyList(),
            conditions = listOf(RuleConditionEntity(id = "c-$id", ruleId = id, payload = "{}")),
            actions = listOf(RuleActionEntity(id = "a-$id", ruleId = id, type = "DISMISS")),
            apps = listOf("com.example"),
        )
    }

    @Test
    fun `deleting several rules removes them and their children but keeps the others`() = runBlocking<Unit> {
        listOf("r1", "r2", "r3").forEach { seed(it) }

        ruleDao.deleteRulesWithRelatedData(listOf("r1", "r2"))

        ruleDao.getById("r1") shouldBe null
        ruleDao.getById("r2") shouldBe null
        ruleDao.getById("r3")?.id shouldBe "r3"
        ruleDao.getActionsForRule("r1").size shouldBe 0
        ruleDao.getActionsForRule("r3").size shouldBe 1
    }

    @Test
    fun `setting active updates only the given rules`() = runBlocking<Unit> {
        listOf("r1", "r2", "r3").forEach { seed(it) }

        ruleDao.setActiveForRules(listOf("r1", "r2"), false)

        ruleDao.getById("r1")?.isActive shouldBe false
        ruleDao.getById("r2")?.isActive shouldBe false
        ruleDao.getById("r3")?.isActive shouldBe true

        ruleDao.setActiveForRules(listOf("r1"), true)
        ruleDao.getById("r1")?.isActive shouldBe true
    }

    @Test
    fun `more ids than one chunk are handled in a single call`() = runBlocking<Unit> {
        val ids = (1..1200).map { "bulk-$it" }
        ids.forEach { seed(it) }

        ruleDao.deleteRulesWithRelatedData(ids)

        ruleDao.getCount() shouldBe 0
    }
}
