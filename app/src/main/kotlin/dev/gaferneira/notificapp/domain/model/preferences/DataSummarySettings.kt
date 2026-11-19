package dev.gaferneira.notificapp.domain.model.preferences

import kotlinx.serialization.Serializable

/** A statistic the Data Browser summary can show. */
@Serializable
enum class DataSummaryMetric {
    SUM,
    COUNT,
    AVERAGE,
    MIN,
    MAX,
    LATEST,

    /** Top 3 most frequent values of each summarized text field. */
    TOP_VALUES,
    ;

    /** True for the metrics computed from numeric values (everything but [TOP_VALUES]). */
    val isNumeric: Boolean get() = this != TOP_VALUES
}

/**
 * Customization of the Data Browser summary card.
 *
 * @property metrics Metrics shown, applied globally. Never empty (see [withMetricToggled]).
 * @property fieldsByRule Field names summarized per rule id. A rule without an entry uses the default
 * (every NUMBER, CURRENCY and STRING field). Only consulted while exactly one rule is filtered;
 * with zero or several rules every numeric field is summarized and text fields are not.
 */
@Serializable
data class DataSummarySettings(
    val metrics: Set<DataSummaryMetric> = DEFAULT_METRICS,
    val fieldsByRule: Map<String, Set<String>> = emptyMap(),
) {

    /**
     * Settings with [metric] switched on or off. Switching off the last remaining metric is ignored,
     * so the summary can never end up showing nothing.
     */
    fun withMetricToggled(metric: DataSummaryMetric): DataSummarySettings {
        val next = if (metric in metrics) metrics - metric else metrics + metric
        return if (next.isEmpty()) this else copy(metrics = next)
    }

    companion object {
        val DEFAULT_METRICS: Set<DataSummaryMetric> = linkedSetOf(
            DataSummaryMetric.SUM,
            DataSummaryMetric.COUNT,
            DataSummaryMetric.AVERAGE,
        )
    }
}
