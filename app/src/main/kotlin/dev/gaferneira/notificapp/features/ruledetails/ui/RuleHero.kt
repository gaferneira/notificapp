package dev.gaferneira.notificapp.features.ruledetails.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.AttentionRow
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.StatusPill
import dev.gaferneira.notificapp.core.designsystem.component.StatusPillTone
import dev.gaferneira.notificapp.core.designsystem.component.StatusToggleRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.utils.getCategoryIcon
import dev.gaferneira.notificapp.domain.model.Rule
import dev.gaferneira.notificapp.features.ruledetails.domain.RuleHealthIssue

private const val COLLAPSED_DESCRIPTION_LINES = 2

/**
 * Top card of the details screen: name (+ dry-run badge), category, a two-line description that
 * expands on tap when it overflows, the status toggle row, the "Go live" row in dry run and the health attention rows.
 */
@Composable
internal fun RuleHero(
    rule: Rule,
    testModeMatches: Int,
    onToggleActive: () -> Unit,
    onGoLive: () -> Unit,
    healthIssues: List<RuleHealthIssue>,
    onHealthIssueClick: (RuleHealthIssue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier.testTag(RuleDetailsTestTags.HERO)) {
        Row(
            modifier = Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            Text(
                text = rule.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        rule.category?.let { category ->
            StatusPill(
                icon = getCategoryIcon(category),
                text = category,
                modifier = Modifier.padding(top = tokens.spacing.sm),
            )
        }
        rule.description?.takeIf { it.isNotBlank() }?.let { description ->
            ExpandableDescription(
                text = description,
                modifier = Modifier.padding(top = tokens.spacing.sm),
            )
        }
        RuleStatusToggle(
            rule = rule,
            onToggleActive = onToggleActive,
            modifier = Modifier.padding(top = tokens.spacing.sm),
        )
        if (rule.isDryRun) {
            val text = if (testModeMatches > 0) {
                pluralStringResource(R.plurals.rule_details_go_live_row, testModeMatches, testModeMatches)
            } else {
                stringResource(R.string.rule_details_go_live)
            }
            AttentionRow(
                text = text,
                onClick = onGoLive,
                modifier = Modifier
                    .padding(top = tokens.spacing.sm)
                    .testTag(RuleDetailsTestTags.GO_LIVE_ROW),
            )
        }
        RuleHealthRows(
            issues = healthIssues,
            onIssueClick = onHealthIssueClick,
            modifier = Modifier.padding(top = tokens.spacing.sm),
        )
    }
}

@Composable
private fun RuleStatusToggle(rule: Rule, onToggleActive: () -> Unit, modifier: Modifier = Modifier) {
    val dryRunActive = rule.isActive && rule.isDryRun
    val (icon, tone, title) = when {
        !rule.isActive -> Triple(Icons.Default.PauseCircle, StatusPillTone.Warning, R.string.rule_details_status_off)
        dryRunActive -> Triple(Icons.Default.Science, StatusPillTone.Warning, R.string.rule_details_status_testing)
        else -> Triple(Icons.Default.CheckCircle, StatusPillTone.Positive, R.string.rule_details_status_active)
    }
    StatusToggleRow(
        icon = icon,
        title = stringResource(title),
        subtitle = if (dryRunActive) stringResource(R.string.rule_details_status_testing_subtitle) else null,
        tone = tone,
        checked = rule.isActive,
        onCheckedChange = { onToggleActive() },
        modifier = modifier.testTag(RuleDetailsTestTags.TOGGLE_ROW),
    )
}

/** Two lines of [text]; when it overflows, tapping toggles between collapsed and fully expanded. */
@Composable
private fun ExpandableDescription(text: String, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by rememberSaveable(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = NotificappTheme.tokens.colors.textSecondary,
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_DESCRIPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!expanded) overflowing = it.hasVisualOverflow },
        modifier = modifier.then(
            if (overflowing || expanded) {
                Modifier.clickable(role = Role.Button) { expanded = !expanded }
            } else {
                Modifier
            },
        ),
    )
}
