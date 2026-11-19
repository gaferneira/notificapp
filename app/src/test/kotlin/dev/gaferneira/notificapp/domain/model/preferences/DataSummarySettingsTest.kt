package dev.gaferneira.notificapp.domain.model.preferences

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class DataSummarySettingsTest {

    @Test
    fun `given defaults, then Sum, Count and Average are on and no rule has a field selection`() {
        val settings = DataSummarySettings()

        settings.metrics shouldBe setOf(DataSummaryMetric.SUM, DataSummaryMetric.COUNT, DataSummaryMetric.AVERAGE)
        settings.fieldsByRule shouldBe emptyMap()
    }

    @Test
    fun `given an off metric, when toggled, then it turns on`() {
        DataSummarySettings().withMetricToggled(DataSummaryMetric.MAX).metrics shouldBe
            setOf(DataSummaryMetric.SUM, DataSummaryMetric.COUNT, DataSummaryMetric.AVERAGE, DataSummaryMetric.MAX)
    }

    @Test
    fun `given an on metric, when toggled, then it turns off`() {
        DataSummarySettings().withMetricToggled(DataSummaryMetric.COUNT).metrics shouldBe setOf(DataSummaryMetric.SUM, DataSummaryMetric.AVERAGE)
    }

    @Test
    fun `given a single metric, when toggled off, then the settings are unchanged`() {
        val single = DataSummarySettings(metrics = setOf(DataSummaryMetric.LATEST))

        single.withMetricToggled(DataSummaryMetric.LATEST) shouldBe single
    }

    @Test
    fun `given customized settings, when serialized and read back, then nothing is lost`() {
        val settings = DataSummarySettings(
            metrics = setOf(DataSummaryMetric.MIN, DataSummaryMetric.TOP_VALUES),
            fieldsByRule = mapOf("r1" to setOf("Amount", "Merchant")),
        )
        val json = Json { encodeDefaults = true }

        json.decodeFromString<DataSummarySettings>(json.encodeToString(settings)) shouldBe settings
    }

    @Test
    fun `given stored preferences from before the summary existed, when decoded, then the defaults apply`() {
        val json = Json { ignoreUnknownKeys = true }

        json.decodeFromString<UserPreferences>("{}").dataSummarySettings shouldBe DataSummarySettings()
    }
}
