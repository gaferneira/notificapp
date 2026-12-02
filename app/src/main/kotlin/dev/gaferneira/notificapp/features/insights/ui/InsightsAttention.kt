package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Webhook
import androidx.compose.material.icons.outlined.BedtimeOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.AttentionRow
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.insights.contract.InsightsAttention
import dev.gaferneira.notificapp.features.insights.contract.InsightsEvent

/** What needs a look, in one line: "2 webhooks failing · 3 quiet rules · 4 failed actions". Only the non-empty parts. */
@Composable
internal fun attentionSummaryText(attention: InsightsAttention): String {
    val webhooks = attention.failingWebhooks.size
    val quiet = attention.quietRules.size
    val failed = attention.failedActions
    return listOfNotNull(
        if (webhooks > 0) pluralStringResource(R.plurals.insights_attention_webhooks, webhooks, webhooks) else null,
        if (quiet > 0) pluralStringResource(R.plurals.insights_attention_quiet_rules, quiet, quiet) else null,
        if (failed > 0) pluralStringResource(R.plurals.insights_attention_failed_actions, failed, failed) else null,
    ).joinToString(" · ")
}

/** The one-line summary under the stats; shown only when [attention] has issues. */
@Composable
internal fun InsightsAttentionRow(attention: InsightsAttention, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (!attention.hasIssues) return
    AttentionRow(text = attentionSummaryText(attention), onClick = onClick, modifier = modifier)
}

/** One row per problem: failing webhooks, each quiet rule, failed actions; each leads to its existing destination. */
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
    }
}

/** The list is scrollable past this many rows' height. */
private const val ATTENTION_LIST_MAX_ROWS = 8

private sealed interface AttentionItem {
    @Composable
    fun Content(onEvent: (InsightsEvent) -> Unit)
}

private fun InsightsAttention.rows(): List<AttentionItem> = buildList {
    if (failingWebhooks.isNotEmpty()) add(WebhooksItem(failingWebhooks.map { it.name }))
    if (failedActions > 0) add(FailedActionsItem(failedActions))
    quietRules.forEach { add(QuietRuleItem(it.ruleId, it.ruleName, it.quietDays)) }
}

private class WebhooksItem(private val names: List<String>) : AttentionItem {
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

private class FailedActionsItem(private val count: Int) : AttentionItem {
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

private class QuietRuleItem(private val ruleId: String, private val ruleName: String, private val quietDays: Int) : AttentionItem {
    @Composable
    override fun Content(onEvent: (InsightsEvent) -> Unit) {
        InsightsRow(
            title = ruleName,
            subtitle = pluralStringResource(R.plurals.insights_quiet_rule_hint, quietDays, quietDays),
            icon = Icons.Outlined.BedtimeOff,
            onClick = { onEvent(InsightsEvent.OnRuleClick(ruleId)) },
        )
    }
}
