package dev.gaferneira.notificapp.core.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.gaferneira.notificapp.core.data.local.entity.RuleEntity
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.appScope
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Parity between the SQL that picks the rules for an app (`RuleDao.getRulesForApp`, on the real SQLite of a
 * device) and the pure `AppScope.includes` the rule trace uses, so the two can never drift.
 */
@RunWith(AndroidJUnit4::class)
class AppScopeParityInstrumentedTest {

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun getRulesForApp_matches_AppScope_includes_for_every_scope_mode() = runBlocking<Unit> {
        val dao = database.ruleDao()
        val scenarios = listOf(
            rule("global", apps = null, include = true),
            rule("global-exclude-mode", apps = null, include = false),
            rule("empty-include", apps = emptyList(), include = true),
            rule("empty-exclude", apps = emptyList(), include = false),
            rule("inc-listed", apps = listOf(PKG), include = true),
            rule("inc-other", apps = listOf(OTHER), include = true),
            rule("inc-both", apps = listOf(PKG, OTHER), include = true),
            rule("exc-listed", apps = listOf(PKG), include = false),
            rule("exc-other", apps = listOf(OTHER), include = false),
            rule("exc-both", apps = listOf(PKG, OTHER), include = false),
        )
        scenarios.forEach { r ->
            dao.saveRuleWithRelatedData(
                rule = RuleEntity(id = r.id, name = r.id, description = null, category = null, isActive = true, isIncludeMode = r.isIncludeMode),
                fields = emptyList(),
                conditions = emptyList(),
                actions = emptyList(),
                apps = r.targetApps?.map { it.packageName },
            )
        }

        for (pkg in listOf(PKG, OTHER, "com.unlisted", "com.Example", "")) {
            val expected = scenarios.filter { it.appScope().includes(pkg) }.map { it.id }.toSet()
            dao.getRulesForApp(pkg).map { it.id }.toSet() shouldBe expected
        }
    }

    private fun rule(id: String, apps: List<String>?, include: Boolean) = Rule(
        id = id,
        name = id,
        description = null,
        targetApps = apps?.map { AppInfo(it, it) }?.toImmutableList(),
        isIncludeMode = include,
    )

    private companion object {
        const val PKG = "com.example"
        const val OTHER = "com.other"
    }
}
