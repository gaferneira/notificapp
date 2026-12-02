package dev.gaferneira.notificapp.features.insights.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.style.Style
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.HairlineDivider
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SegmentedTabs
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.core.ui.app.AppIcon
import dev.gaferneira.notificapp.core.ui.mapping.ui
import dev.gaferneira.notificapp.core.ui.text.currentLocale
import dev.gaferneira.notificapp.core.ui.text.formatCount
import dev.gaferneira.notificapp.core.ui.text.rememberIntegerFormat
import dev.gaferneira.notificapp.core.ui.text.uniqueRuleLabels
import dev.gaferneira.notificapp.domain.model.InsightsSummary
import dev.gaferneira.notificapp.features.insights.contract.InsightsBreakdownTab
import dev.gaferneira.notificapp.features.insights.contract.InsightsEvent

/** Rows shown in the card before "See all". */
private const val PREVIEW_ROWS = 4

private val flushCardStyle = Style { contentPadding(tokens.spacing.none) }

/** One row of a breakdown list, resolved to display values so the card and the full-list sheet render the same thing. */
internal class BreakdownEntry(
    val key: String,
    val title: String,
    val annotatedSubtitle: AnnotatedString? = null,
    val trailing: String? = null,
    val leading: (@Composable () -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
) {
    /** Only a deleted rule's row has nothing to open, and it is shown muted. */
    val muted: Boolean get() = onClick == null
}

@StringRes
internal fun InsightsBreakdownTab.labelRes(): Int = when (this) {
    InsightsBreakdownTab.RULES -> R.string.insights_tab_rules
    InsightsBreakdownTab.APPS -> R.string.insights_tab_apps
    InsightsBreakdownTab.ACTIONS -> R.string.insights_tab_actions
    InsightsBreakdownTab.VALUES -> R.string.insights_tab_values
}

@StringRes
private fun InsightsBreakdownTab.emptyRes(): Int = when (this) {
    InsightsBreakdownTab.RULES -> R.string.insights_breakdown_empty_rules
    InsightsBreakdownTab.APPS -> R.string.insights_breakdown_empty_apps
    InsightsBreakdownTab.ACTIONS -> R.string.insights_breakdown_empty_actions
    InsightsBreakdownTab.VALUES -> R.string.insights_breakdown_empty_values
}

/** Rule display labels by id across the Rules and Values tabs; same-named rules are told apart. */
private fun InsightsSummary.uniqueRuleLabels(): Map<String, String> = uniqueRuleLabels(
    topRules.mapNotNull { r -> r.ruleId?.let { it to r.ruleName } } +
        fieldTotals.mapNotNull { t -> t.ruleId?.let { it to t.ruleName } },
)

private fun Map<String, String>.labelFor(ruleId: String?, ruleName: String): String = ruleId?.let { get(it) } ?: ruleName

/** The rows of [tab] for [summary]; a deleted rule (null id) keeps its history but has nothing to open. */
@Composable
internal fun rememberBreakdownEntries(tab: InsightsBreakdownTab, summary: InsightsSummary, onEvent: (InsightsEvent) -> Unit): List<BreakdownEntry> {
    val locale = currentLocale()
    val countFormat = rememberIntegerFormat()
    val sumFormats = remember(locale) { FieldSumFormats(locale) }
    val deletedLabel = stringResource(R.string.insights_deleted_rule)
    val ruleLabels = remember(summary.topRules, summary.fieldTotals) { summary.uniqueRuleLabels() }
    return when (tab) {
        InsightsBreakdownTab.RULES -> summary.topRules.mapIndexed { index, rule ->
            BreakdownEntry(
                key = "rule/$index/${rule.ruleId ?: rule.ruleName}",
                title = ruleLabels.labelFor(rule.ruleId, rule.ruleName),
                annotatedSubtitle = if (rule.ruleId == null) AnnotatedString(deletedLabel) else null,
                trailing = pluralStringResource(R.plurals.insights_rule_runs, rule.runCount, rule.runCount),
                onClick = rule.ruleId?.let { id -> { onEvent(InsightsEvent.OnRuleClick(id)) } },
            )
        }
        InsightsBreakdownTab.APPS -> summary.topApps.map { app ->
            BreakdownEntry(
                key = "app/${app.packageName}",
                title = app.appName,
                trailing = formatCount(app.count, countFormat),
                leading = { AppIcon(packageName = app.packageName, appName = app.appName, size = NotificappTheme.tokens.sizes.iconBadgeSmall) },
                onClick = { onEvent(InsightsEvent.OnTopAppClick(app.packageName)) },
            )
        }
        InsightsBreakdownTab.ACTIONS -> summary.actionOutcomes.entries.map { (type, counts) ->
            val typeUi = type.ui()
            BreakdownEntry(
                key = "action/${type.name}",
                title = stringResource(typeUi.labelRes),
                annotatedSubtitle = outcomeCountsText(counts),
                leading = {
                    Icon(
                        imageVector = typeUi.icon,
                        contentDescription = null,
                        tint = NotificappTheme.tokens.colors.textSecondary,
                        modifier = Modifier.size(NotificappTheme.tokens.sizes.icon),
                    )
                },
                onClick = { onEvent(InsightsEvent.OnActionClick(type)) },
            )
        }
        InsightsBreakdownTab.VALUES -> summary.fieldTotals.mapIndexed { index, total ->
            BreakdownEntry(
                key = "value/$index/${total.ruleId}/${total.fieldId ?: total.fieldName}",
                title = stringResource(R.string.insights_total_title, ruleLabels.labelFor(total.ruleId, total.ruleName), total.fieldName),
                annotatedSubtitle = AnnotatedString(
                    pluralStringResource(R.plurals.insights_values_count, total.count, total.count) +
                        if (total.ruleId == null) " · $deletedLabel" else "",
                ),
                trailing = sumFormats.format(total.sum, total.fieldType, total.unit),
                onClick = total.ruleId?.let { id -> { onEvent(InsightsEvent.OnFieldTotalClick(id)) } },
            )
        }
    }
}

@Composable
private fun BreakdownEntry.Row() {
    InsightsRow(
        title = title,
        annotatedSubtitle = annotatedSubtitle,
        trailing = trailing,
        leading = leading,
        onClick = onClick,
        muted = muted,
    )
}

/**
 * One card: the Rules | Apps | Actions | Values tabs and the selected tab's first [PREVIEW_ROWS] rows.
 * "See all" shows when the list is longer; on Values it always shows because it opens the data browser.
 */
@Composable
internal fun InsightsBreakdownCard(
    tab: InsightsBreakdownTab,
    summary: InsightsSummary,
    onEvent: (InsightsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val entries = rememberBreakdownEntries(tab, summary, onEvent)
    val tabs = InsightsBreakdownTab.entries
    val labels = tabs.map { stringResource(it.labelRes()) }
    NotificappCard(modifier = modifier, style = flushCardStyle) {
        SegmentedTabs(
            labels = labels,
            selectedIndex = tabs.indexOf(tab),
            onSelect = { onEvent(InsightsEvent.OnBreakdownTabSelect(tabs[it])) },
            modifier = Modifier.padding(tokens.spacing.sm),
        )
        if (entries.isEmpty()) {
            Text(
                text = stringResource(tab.emptyRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
                modifier = Modifier.padding(tokens.spacing.cardPadding),
            )
        }
        entries.take(PREVIEW_ROWS).forEach { entry ->
            HairlineDivider(modifier = Modifier.padding(horizontal = tokens.spacing.cardPadding))
            entry.Row()
        }
        if (entries.size > PREVIEW_ROWS || tab == InsightsBreakdownTab.VALUES) {
            HairlineDivider(modifier = Modifier.padding(horizontal = tokens.spacing.cardPadding))
            SeeAllRow(onClick = { onEvent(InsightsEvent.OnSeeAllClick) })
        }
    }
}

@Composable
private fun SeeAllRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = tokens.spacing.cardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.insights_see_all),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.colors.textMuted,
            modifier = Modifier.size(tokens.sizes.icon),
        )
    }
}

/** The sheet behind "See all": every entry of [tab] (up to what the summary holds). */
@Composable
internal fun InsightsFullListSheet(tab: InsightsBreakdownTab, summary: InsightsSummary, onEvent: (InsightsEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val entries = rememberBreakdownEntries(tab, summary, onEvent)
    val title = when (tab) {
        InsightsBreakdownTab.RULES -> R.string.insights_full_list_rules
        InsightsBreakdownTab.APPS -> R.string.insights_full_list_apps
        InsightsBreakdownTab.ACTIONS -> R.string.insights_full_list_actions
        InsightsBreakdownTab.VALUES -> R.string.insights_tab_values
    }
    InsightsSheet(title = stringResource(title), onDismiss = { onEvent(InsightsEvent.OnFullListSheetDismiss) }, modifier = modifier) {
        LazyColumn {
            itemsIndexed(entries, key = { _, entry -> entry.key }) { index, entry ->
                if (index > 0) HairlineDivider(modifier = Modifier.padding(horizontal = tokens.spacing.cardPadding))
                entry.Row()
            }
        }
    }
}
