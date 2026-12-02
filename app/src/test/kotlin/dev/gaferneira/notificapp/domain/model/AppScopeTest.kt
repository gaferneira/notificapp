package dev.gaferneira.notificapp.domain.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AppScopeTest {

    private val a = AppInfo("com.a", "A")
    private val b = AppInfo("com.b", "B")

    @Test
    fun `all apps includes every package`() {
        RuleSummary.AppScope.AllApps.includes("com.a") shouldBe true
        RuleSummary.AppScope.AllApps.includes("") shouldBe true
    }

    @Test
    fun `only includes just the listed packages`() {
        val scope = RuleSummary.AppScope.Only(listOf(a, b))

        scope.includes("com.a") shouldBe true
        scope.includes("com.b") shouldBe true
        scope.includes("com.c") shouldBe false
    }

    @Test
    fun `except includes everything but the listed packages`() {
        val scope = RuleSummary.AppScope.Except(listOf(a))

        scope.includes("com.a") shouldBe false
        scope.includes("com.c") shouldBe true
    }

    @Test
    fun `package match is exact and case sensitive like the SQL equality`() {
        RuleSummary.AppScope.Only(listOf(a)).includes("com.A") shouldBe false
        RuleSummary.AppScope.Only(listOf(a)).includes("com.a.extra") shouldBe false
    }

    @Test
    fun `an empty only or except list is a global scope`() {
        RuleSummary.AppScope.Only(emptyList()).includes("com.a") shouldBe true
        RuleSummary.AppScope.Except(emptyList()).includes("com.a") shouldBe true
    }

    @Test
    fun `rule scope maps null and empty target apps to all apps and honors the mode`() {
        val base = Rule(id = "r", name = "r", description = null)

        base.appScope() shouldBe RuleSummary.AppScope.AllApps
        base.copy(targetApps = kotlinx.collections.immutable.persistentListOf(), isIncludeMode = false).appScope() shouldBe RuleSummary.AppScope.AllApps
        base.copy(targetApps = kotlinx.collections.immutable.persistentListOf(a)).appScope() shouldBe RuleSummary.AppScope.Only(listOf(a))
        base.copy(targetApps = kotlinx.collections.immutable.persistentListOf(a), isIncludeMode = false).appScope() shouldBe RuleSummary.AppScope.Except(listOf(a))
    }
}
