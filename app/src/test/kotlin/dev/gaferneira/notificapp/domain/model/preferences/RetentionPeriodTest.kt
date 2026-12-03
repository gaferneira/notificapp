package dev.gaferneira.notificapp.domain.model.preferences

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class RetentionPeriodTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `options are ordered from shortest to never`() {
        RetentionPeriod.entries shouldBe listOf(
            RetentionPeriod.DAYS_30,
            RetentionPeriod.DAYS_90,
            RetentionPeriod.DAYS_365,
            RetentionPeriod.NEVER,
        )
    }

    @Test
    fun `default retention stays NEVER`() {
        UserPreferences().retentionPeriod shouldBe RetentionPeriod.NEVER
    }

    @Test
    fun `DAYS_365 round-trips through JSON`() {
        val encoded = json.encodeToString(UserPreferences.serializer(), UserPreferences(retentionPeriod = RetentionPeriod.DAYS_365))
        json.decodeFromString(UserPreferences.serializer(), encoded).retentionPeriod shouldBe RetentionPeriod.DAYS_365
    }

    @Test
    fun `previously stored values still decode`() {
        RetentionPeriod.entries.forEach { }
        json.decodeFromString(UserPreferences.serializer(), """{"retentionPeriod":"DAYS_90"}""")
            .retentionPeriod shouldBe RetentionPeriod.DAYS_90
        json.decodeFromString(UserPreferences.serializer(), """{"retentionPeriod":"NEVER"}""")
            .retentionPeriod shouldBe RetentionPeriod.NEVER
    }
}
