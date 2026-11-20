package dev.gaferneira.notificapp.core.data.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.gaferneira.notificapp.core.data.local.AppDatabase
import dev.gaferneira.notificapp.core.data.local.entity.RuleEntity
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.domain.model.appliesToPackage
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `getRulesForApp` / `getActiveRulesForApp` decide which rules run for every notification. The SQL
 * must stay in lockstep with the domain function [appliesToPackage].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RuleDaoAppScopeTest {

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

    @Test
    fun `global rule is returned`() = runBlocking<Unit> {
        save("global", apps = null, include = true)

        ids { ruleDao.getRulesForApp(PKG) } shouldBe setOf("global")
    }

    @Test
    fun `include mode rule listing the package is returned`() = runBlocking<Unit> {
        save("inc-listed", apps = listOf(PKG), include = true)

        ids { ruleDao.getRulesForApp(PKG) } shouldBe setOf("inc-listed")
    }

    @Test
    fun `include mode rule not listing the package is not returned`() = runBlocking<Unit> {
        save("inc-other", apps = listOf(OTHER), include = true)

        ids { ruleDao.getRulesForApp(PKG) } shouldBe emptySet()
    }

    @Test
    fun `exclude mode rule listing the package is not returned`() = runBlocking<Unit> {
        save("exc-listed", apps = listOf(PKG), include = false)

        ids { ruleDao.getRulesForApp(PKG) } shouldBe emptySet()
    }

    @Test
    fun `exclude mode rule not listing the package is returned`() = runBlocking<Unit> {
        save("exc-other", apps = listOf(OTHER), include = false)

        ids { ruleDao.getRulesForApp(PKG) } shouldBe setOf("exc-other")
    }

    @Test
    fun `inactive rule is excluded only from getActiveRulesForApp`() = runBlocking<Unit> {
        save("inactive", apps = null, include = true, active = false)
        save("active", apps = null, include = true, active = true)

        ids { ruleDao.getRulesForApp(PKG) } shouldBe setOf("inactive", "active")
        ids { ruleDao.getActiveRulesForApp(PKG) } shouldBe setOf("active")
    }

    @Test
    fun `queries agree with Rule appliesToPackage for every scope scenario`() = runBlocking<Unit> {
        val scenarios = listOf(
            domainRule("global", apps = null, include = true),
            domainRule("global-exclude-mode", apps = null, include = false),
            domainRule("inc-listed", apps = listOf(PKG), include = true),
            domainRule("inc-other", apps = listOf(OTHER), include = true),
            domainRule("inc-both", apps = listOf(PKG, OTHER), include = true),
            domainRule("exc-listed", apps = listOf(PKG), include = false),
            domainRule("exc-other", apps = listOf(OTHER), include = false),
            domainRule("exc-both", apps = listOf(PKG, OTHER), include = false),
        )
        scenarios.forEach { save(it.id, it.targetApps?.map { app -> app.packageName }, it.isIncludeMode) }

        for (pkg in listOf(PKG, OTHER, "com.unlisted")) {
            val expected = scenarios.filter { it.appliesToPackage(pkg) }.map { it.id }.toSet()
            ids { ruleDao.getRulesForApp(pkg) } shouldBe expected
            ids { ruleDao.getActiveRulesForApp(pkg) } shouldBe expected
        }
    }

    private suspend fun ids(query: suspend () -> List<RuleEntity>): Set<String> = query().map { it.id }.toSet()

    private suspend fun save(id: String, apps: List<String>?, include: Boolean, active: Boolean = true) {
        ruleDao.saveRuleWithRelatedData(
            rule = RuleEntity(
                id = id,
                name = id,
                description = null,
                category = null,
                isActive = active,
                isIncludeMode = include,
            ),
            fields = emptyList(),
            conditions = emptyList(),
            actions = emptyList(),
            apps = apps,
        )
    }

    private fun domainRule(id: String, apps: List<String>?, include: Boolean) = Rule(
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
