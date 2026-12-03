package dev.gaferneira.notificapp.core.ui.text

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UniqueRuleLabelsTest {

    @Test
    fun `unique names are unchanged`() {
        uniqueRuleLabels(listOf("a" to "Bank", "b" to "Shop")) shouldBe mapOf("a" to "Bank", "b" to "Shop")
    }

    @Test
    fun `colliding names get an ordinal suffix ordered by id`() {
        uniqueRuleLabels(listOf("z" to "Bank", "a" to "Bank", "m" to "Bank")) shouldBe
            mapOf("a" to "Bank", "m" to "Bank (2)", "z" to "Bank (3)")
    }

    @Test
    fun `repeated ids do not count as a collision`() {
        uniqueRuleLabels(listOf("a" to "Bank", "a" to "Bank")) shouldBe mapOf("a" to "Bank")
    }
}
