package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunRuleUi
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.NotRunStatus
import dev.gaferneira.notificapp.features.notificationdetail.ui.NotificationDetailTestTags

private const val COLLAPSED_ROWS = 5

/**
 * Why the rules that cover this app did not run, found automatically. Shows five, then "+N more". When nothing
 * covers the app at all it offers to create a rule; when every covering rule ran there is nothing to show.
 */
@Composable
internal fun RulesNotRunSection(
    status: NotRunStatus,
    rules: List<NotRunRuleUi>,
    otherRules: List<NotRunRuleUi>,
    appName: String,
    anyRuleRan: Boolean,
    onOpenTrace: (ruleId: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        rules.isNotEmpty() || otherRules.isNotEmpty() -> NotRunList(rules, otherRules, appName, onOpenTrace, modifier)
        status == NotRunStatus.LOADING -> NotRunLoading(modifier.testTag(NotificationDetailTestTags.NOT_RUN_LOADING))
        status == NotRunStatus.FAILED -> NotRunMessageCard(modifier) { FailedRow(onRetry) }
        !anyRuleRan -> NoRulesCoverCard(appName = appName, modifier = modifier)
    }
}

@Composable
private fun NotRunList(
    rules: List<NotRunRuleUi>,
    otherRules: List<NotRunRuleUi>,
    appName: String,
    onOpenTrace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    var expanded by rememberSaveable { mutableStateOf(false) }
    var othersExpanded by rememberSaveable { mutableStateOf(false) }
    val hidden = rules.size - COLLAPSED_ROWS
    Column(
        modifier = modifier.testTag(NotificationDetailTestTags.RULES_NOT_RUN),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap),
    ) {
        SectionHeader(title = stringResource(R.string.notification_detail_not_run_title))
        if (rules.isNotEmpty()) {
            GroupedListCard(items = if (expanded) rules else rules.take(COLLAPSED_ROWS)) { rule ->
                NotRunRow(rule = rule, appName = appName, onClick = { onOpenTrace(rule.ruleId) })
            }
        }
        if (hidden > 0) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.testTag(NotificationDetailTestTags.NOT_RUN_MORE),
            ) {
                Text(
                    stringResource(
                        if (expanded) R.string.notification_detail_show_less else R.string.notification_detail_not_run_more,
                        hidden,
                    ),
                )
            }
        }
        if (otherRules.isNotEmpty()) {
            TextButton(
                onClick = { othersExpanded = !othersExpanded },
                modifier = Modifier.testTag(NotificationDetailTestTags.NOT_RUN_OTHER),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.notification_detail_not_run_other, otherRules.size, otherRules.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
            if (othersExpanded) {
                GroupedListCard(items = otherRules) { rule ->
                    NotRunRow(rule = rule, appName = appName, onClick = { onOpenTrace(rule.ruleId) })
                }
            }
        }
    }
}

@Composable
private fun NotRunRow(rule: NotRunRuleUi, appName: String, onClick: () -> Unit) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.notification_detail_not_run_row_label, rule.ruleName),
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = tokens.sizes.minTouchTarget)
            .padding(tokens.spacing.cardPadding)
            .testTag(NotificationDetailTestTags.RULE_NOT_RUN_ROW),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xxs)) {
            Text(
                text = rule.ruleName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = rule.reason.text(appName),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.colors.textSecondary,
            modifier = Modifier.size(tokens.sizes.iconSmall),
        )
    }
}

/** The section's header with a card holding a transient state (loading, failed). */
@Composable
private fun NotRunMessageCard(modifier: Modifier, content: @Composable () -> Unit) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
        SectionHeader(title = stringResource(R.string.notification_detail_not_run_title))
        NotificappCard { content() }
    }
}

/** The section's header over placeholder rows, so the rest of the screen is not held back by the analysis. */
@Composable
private fun NotRunLoading(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.notification_detail_not_run_loading_cd)
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap),
    ) {
        SectionHeader(title = stringResource(R.string.notification_detail_not_run_title))
        RuleRowsSkeleton(rememberShimmerState())
    }
}

@Composable
private fun FailedRow(onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.notification_detail_not_run_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = NotificappTheme.tokens.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry, modifier = Modifier.testTag(NotificationDetailTestTags.NOT_RUN_RETRY)) {
            Text(stringResource(R.string.notification_detail_retry))
        }
    }
}

@Composable
private fun NoRulesCoverCard(appName: String, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier.testTag(NotificationDetailTestTags.NO_RULES_COVER)) {
        Text(
            text = stringResource(R.string.notification_detail_not_run_empty_title, appName),
            style = MaterialTheme.typography.titleSmall,
            color = tokens.colors.textPrimary,
        )
        Text(
            text = stringResource(R.string.notification_detail_not_run_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            modifier = Modifier.padding(top = tokens.spacing.xs),
        )
    }
}
