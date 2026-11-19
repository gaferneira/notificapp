package dev.gaferneira.notificapp.features.databrowser.contract

import dev.gaferneira.notificapp.domain.model.DataTopValue
import dev.gaferneira.notificapp.domain.model.DataTotal
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric

/**
 * Pure logic behind the Data Browser summary card: which fields and metrics are shown and what the
 * collapsed hero line leads with. No Android or extraction imports (contract purity).
 */

/** One field the summary can cover for the single filtered rule, with whether it is currently summarized. */
data class SummaryFieldOption(val name: String, val type: RuleField.FieldType, val selected: Boolean)

/** Field types a summary can cover: numbers and currencies (sum, average, ...) and text (top values). */
private val SUMMARIZABLE_TYPES = setOf(RuleField.FieldType.NUMBER, RuleField.FieldType.CURRENCY, RuleField.FieldType.STRING)

/** Numeric metric the collapsed hero leads with, first enabled one wins. */
private val HERO_METRIC_PRIORITY = listOf(
    DataSummaryMetric.SUM,
    DataSummaryMetric.AVERAGE,
    DataSummaryMetric.LATEST,
    DataSummaryMetric.MAX,
    DataSummaryMetric.MIN,
    DataSummaryMetric.COUNT,
)

/** Numeric metrics in the order the expanded tiles list them. */
val NUMERIC_METRIC_ORDER: List<DataSummaryMetric> = listOf(
    DataSummaryMetric.SUM,
    DataSummaryMetric.COUNT,
    DataSummaryMetric.AVERAGE,
    DataSummaryMetric.MIN,
    DataSummaryMetric.MAX,
    DataSummaryMetric.LATEST,
)

/**
 * The fields of a single filtered rule that the summary can cover, in the rule's field order. [selected]
 * is the saved selection; null (never customized) selects every summarizable field.
 */
fun summaryFieldOptions(ruleFields: List<RuleField>, selected: Set<String>?): List<SummaryFieldOption> = ruleFields
    .filter { it.fieldType in SUMMARIZABLE_TYPES }
    .map { SummaryFieldOption(it.name, it.fieldType, selected = selected == null || it.name in selected) }

/** The numeric value [metric] reads from this total; [DataSummaryMetric.TOP_VALUES] has none. */
fun DataTotal.metricValue(metric: DataSummaryMetric): Double = when (metric) {
    DataSummaryMetric.SUM -> sum
    DataSummaryMetric.COUNT -> count.toDouble()
    DataSummaryMetric.AVERAGE -> average
    DataSummaryMetric.MIN -> min
    DataSummaryMetric.MAX -> max
    DataSummaryMetric.LATEST -> latest
    DataSummaryMetric.TOP_VALUES -> error("TOP_VALUES is not a numeric metric")
}

/** What the summary covers: the numeric groups and text top values that survive the field selection. */
data class SummaryScope(val totals: List<DataTotal>, val topValues: List<DataTopValue>)

/**
 * Narrows [totals] and [topValues] to the fields the summary covers. With [options] (exactly one rule
 * filtered, its fields known) only the selected fields of that rule are kept - a field the rule no
 * longer has is not offered, so it is not summarized. Without options (zero or several rules) every
 * numeric group is kept and text fields are left out, to avoid noise across rules.
 */
fun summaryScope(totals: List<DataTotal>, topValues: List<DataTopValue>, options: List<SummaryFieldOption>?): SummaryScope {
    if (options == null) return SummaryScope(totals, emptyList())
    val selected = options.filter { it.selected }
    return SummaryScope(
        totals = totals.filter { total -> selected.any { it.name == total.fieldName && it.type == total.type } },
        topValues = topValues.filter { top -> selected.any { it.name == top.fieldName && it.type == RuleField.FieldType.STRING } },
    )
}

/** The headline of the collapsed summary: one big value, with how many more groups the expanded card holds. */
sealed interface SummaryHero {
    val moreCount: Int

    /** [metric] of the first numeric group, e.g. the sum of Amount. */
    data class Numeric(val total: DataTotal, val metric: DataSummaryMetric, override val moreCount: Int) : SummaryHero

    /** The most frequent value of the first text field; used when no numeric metric is enabled. */
    data class Text(val topValue: DataTopValue, override val moreCount: Int) : SummaryHero
}

/**
 * The collapsed headline, or null when nothing can lead. Numeric wins while a numeric metric is on;
 * otherwise a top value does. [topValues] must already be empty when [DataSummaryMetric.TOP_VALUES] is off.
 */
fun summaryHero(totals: List<DataTotal>, topValues: List<DataTopValue>, metrics: Set<DataSummaryMetric>): SummaryHero? {
    val textGroups = topValues.map { it.fieldName }.distinct().size
    val metric = HERO_METRIC_PRIORITY.firstOrNull { it in metrics }
    return when {
        metric != null && totals.isNotEmpty() -> SummaryHero.Numeric(totals.first(), metric, moreCount = totals.size + textGroups - 1)
        topValues.isNotEmpty() -> SummaryHero.Text(topValues.first(), moreCount = textGroups - 1)
        else -> null
    }
}
