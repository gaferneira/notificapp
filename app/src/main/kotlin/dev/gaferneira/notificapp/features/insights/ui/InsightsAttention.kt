package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material.icons.outlined.AppsOutage
import androidx.compose.material.icons.outlined.BedtimeOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.AttentionRow
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.AttentionItem
import dev.gaferneira.notificapp.domain.model.MuteDuration
import dev.gaferneira.notificapp.features.insights.contract.InsightsAttention
import dev.gaferneira.notificapp.features.insights.contract.InsightsEvent

/**
 * What needs a look, in one line: "2 webhooks failing · 3 quiet rules · 1 rule warning · 4 failed actions · 2 muted".
 * Only the non-empty parts.
 */
@Composable
internal fun attentionSummaryText(attention: InsightsAttention): String {
    val webhooks = attention.failingWebhooks.size
    val quiet = attention.items.count { it is AttentionItem.QuietRule }
    val otherWarnings = attention.items.size - quiet
    val failed = attention.failedActions
    val muted = attention.mutedItems.size
    return listOfNotNull(
        if (webhooks > 0) pluralStringResource(R.plurals.insights_attention_webhooks, webhooks, webhooks) else null,
        if (quiet > 0) pluralStringResource(R.plurals.insights_attention_quiet_rules, quiet, quiet) else null,
        if (otherWarnings > 0) pluralStringResource(R.plurals.insights_attention_rule_warnings, otherWarnings, otherWarnings) else null,
        if (failed > 0) pluralStringResource(R.plurals.insights_attention_failed_actions, failed, failed) else null,
        if (muted > 0) pluralStringResource(R.plurals.insights_attention_muted, muted, muted) else null,
    ).joinToString(" · ")
}

/** The one-line summary under the stats; shown only when [attention] has issues or muted warnings. */
@Composable
internal fun InsightsAttentionRow(attention: InsightsAttention, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (!attention.isVisible) return
    AttentionRow(text = attentionSummaryText(attention), onClick = onClick, modifier = modifier)
}

/**
 * One row per problem: failing webhooks, failed actions and each per-rule warning (with a mute menu);
 * each leads to its existing destination. A "N muted" link opens the muted-warnings sheet.
 */
@Composable
internal fun InsightsAttentionSheet(attention: InsightsAttention, onEvent: (InsightsEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    InsightsSheet(
        title = stringResource(R.string.insights_attention_sheet_title),
        onDismiss = { onEvent(InsightsEvent.OnAttentionSheetDismiss) },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = tokens.spacing.gutter)
                .heightIn(max = tokens.sizes.minTouchTarget * ATTENTION_LIST_MAX_ROWS)
                .verticalScroll(rememberScrollState()),
        ) {
            GroupedListCard(items = attention.rows()) { it.Content(onEvent) }
        }
        if (attention.mutedItems.isNotEmpty()) {
            TextButton(
                onClick = { onEvent(InsightsEvent.OnMutedWarningsClick) },
                modifier = Modifier.padding(horizontal = tokens.spacing.sm),
            ) {
                Text(pluralStringResource(R.plurals.insights_attention_muted, attention.mutedItems.size, attention.mutedItems.size))
            }
        }
    }
}

/** Muted warnings, each with an "Unmute" button; unmuting the last one returns to the attention sheet. */
@Composable
internal fun InsightsMutedSheet(muted: List<AttentionItem>, onEvent: (InsightsEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    InsightsSheet(
        title = stringResource(R.string.insights_muted_sheet_title),
        onDismiss = { onEvent(InsightsEvent.OnMutedSheetDismiss) },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = tokens.spacing.gutter)
                .heightIn(max = tokens.sizes.minTouchTarget * ATTENTION_LIST_MAX_ROWS)
                .verticalScroll(rememberScrollState()),
        ) {
            GroupedListCard(items = muted) { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InsightsRow(
                        title = item.ruleName,
                        subtitle = item.reasonText(),
                        icon = item.icon(),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onEvent(InsightsEvent.OnUnmuteWarning(item.type, item.ruleId)) },
                        modifier = Modifier.padding(end = tokens.spacing.sm),
                    ) { Text(stringResource(R.string.insights_attention_unmute)) }
                }
            }
        }
    }
}

/** The list is scrollable past this many rows' height. */
private const val ATTENTION_LIST_MAX_ROWS = 8

private sealed interface AttentionRowItem {
    @Composable
    fun Content(onEvent: (InsightsEvent) -> Unit)
}

private fun InsightsAttention.rows(): List<AttentionRowItem> = buildList {
    if (failingWebhooks.isNotEmpty()) add(WebhooksItem(failingWebhooks.map { it.name }))
    if (failedActions > 0) add(FailedActionsItem(failedActions))
    items.forEach { add(RuleWarningItem(it)) }
}

private class WebhooksItem(private val names: List<String>) : AttentionRowItem {
    @Composable
    override fun Content(onEvent: (InsightsEvent) -> Unit) {
        InsightsRow(
            title = pluralStringResource(R.plurals.insights_attention_webhooks, names.size, names.size),
            subtitle = names.joinToString(", "),
            icon = Icons.Filled.Webhook,
            onClick = { onEvent(InsightsEvent.OnWebhooksClick) },
        )
    }
}

private class FailedActionsItem(private val count: Int) : AttentionRowItem {
    @Composable
    override fun Content(onEvent: (InsightsEvent) -> Unit) {
        InsightsRow(
            title = pluralStringResource(R.plurals.insights_attention_failed_actions, count, count),
            subtitle = stringResource(R.string.insights_attention_failed_actions_hint),
            icon = Icons.Outlined.ErrorOutline,
            onClick = { onEvent(InsightsEvent.OnActionsRunTileClick) },
        )
    }
}

/** A per-rule warning: opens the rule's details; its overflow menu mutes it. */
private class RuleWarningItem(private val item: AttentionItem) : AttentionRowItem {
    @Composable
    override fun Content(onEvent: (InsightsEvent) -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InsightsRow(
                title = item.ruleName,
                subtitle = item.reasonText(),
                icon = item.icon(),
                onClick = { onEvent(InsightsEvent.OnRuleClick(item.ruleId)) },
                modifier = Modifier.weight(1f),
            )
            MuteMenu(onMute = { onEvent(InsightsEvent.OnMuteWarning(item.type, item.ruleId, it)) })
        }
    }
}

@Composable
private fun MuteMenu(onMute: (MuteDuration) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }, modifier = modifier) {
        Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = stringResource(R.string.insights_attention_mute_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.insights_attention_mute_30_days)) },
                onClick = {
                    expanded = false
                    onMute(MuteDuration.THIRTY_DAYS)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.insights_attention_mute_always)) },
                onClick = {
                    expanded = false
                    onMute(MuteDuration.FOREVER)
                },
            )
        }
    }
}

private fun AttentionItem.icon(): ImageVector = when (this) {
    is AttentionItem.QuietRule -> Icons.Outlined.BedtimeOff
    is AttentionItem.UnmonitoredApp -> Icons.Outlined.AppsOutage
    is AttentionItem.LongDryRun -> Icons.Outlined.Science
    is AttentionItem.TooBroad -> Icons.Outlined.FilterAlt
    is AttentionItem.FailingActions -> Icons.Outlined.ErrorOutline
}

/** The one-line reason a warning applies. */
@Composable
private fun AttentionItem.reasonText(): String = when (this) {
    is AttentionItem.QuietRule -> pluralStringResource(R.plurals.insights_quiet_rule_hint, quietDays, quietDays)
    is AttentionItem.UnmonitoredApp -> stringResource(R.string.insights_attention_unmonitored_hint, apps.joinToString(", "))
    is AttentionItem.LongDryRun -> pluralStringResource(R.plurals.insights_attention_dry_run_hint, days, days)
    is AttentionItem.TooBroad -> stringResource(R.string.insights_attention_too_broad_hint, percent, matched, total)
    is AttentionItem.FailingActions -> pluralStringResource(R.plurals.insights_attention_failing_actions_hint, failures, failures)
}
