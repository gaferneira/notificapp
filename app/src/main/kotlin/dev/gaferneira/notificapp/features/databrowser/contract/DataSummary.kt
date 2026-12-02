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

/** One headline tile of the collapsed summary; there is one per numeric group and one per text field. */
sealed interface SummaryTile {
    val fieldName: String
    val count: Int

    /** [metric] of one numeric group, e.g. the sum of Amount in SEK. */
    data class Numeric(val total: DataTotal, val metric: DataSummaryMetric) : SummaryTile {
        override val fieldName: String get() = total.fieldName
        override val count: Int get() = total.count
    }

    /** The most frequent value of one text field; shown for text fields so they are not left out of the summary. */
    data class Text(val topValue: DataTopValue) : SummaryTile {
        override val fieldName: String get() = topValue.fieldName
        override val count: Int get() = topValue.count
    }
}

/**
 * The collapsed summary: a tile for every numeric group (every currency and unit, never folded into a
 * "+N more") while a numeric metric is on, then one for each text field's most frequent value.
 * [topValues] must already be empty when [DataSummaryMetric.TOP_VALUES] is off.
 */
fun summaryTiles(totals: List<DataTotal>, topValues: List<DataTopValue>, metrics: Set<DataSummaryMetric>): List<SummaryTile> {
    val metric = HERO_METRIC_PRIORITY.firstOrNull { it in metrics }
    val numeric = if (metric == null) emptyList() else totals.map { SummaryTile.Numeric(it, metric) }
    val text = topValues.distinctBy { it.fieldName }.map { SummaryTile.Text(it) }
    return numeric + text
}
