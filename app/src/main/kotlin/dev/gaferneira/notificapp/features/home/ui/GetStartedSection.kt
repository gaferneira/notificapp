package dev.gaferneira.notificapp.features.home.ui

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.ProgressBar
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappStyles
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplateInfo
import dev.gaferneira.notificapp.features.home.contract.MonitoringStatus
import kotlinx.collections.immutable.ImmutableList

private const val STEP_COUNT = 3

/**
 * First-run checklist: notification access, monitored apps, first rule. Steps 1-2 are derived from
 * [MonitoringStatus] (no persisted state) and collapse into one-line rows; step 3 is the active
 * step and hosts the starter templates plus a hint pointing at the bottom bar's create button. It replaces the monitoring banner while no rule exists.
 *
 * Step 3 is deliberately not gated on steps 1-2: people can explore templates before granting access.
 */
@Composable
internal fun GetStartedSection(
    monitoring: MonitoringStatus,
    templates: ImmutableList<RuleTemplateInfo>,
    onEnableAccess: () -> Unit,
    onManageApps: () -> Unit,
    onCreateFromTemplate: (RuleTemplateInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val hasApps = monitoring.monitoredAppCount > 0
    val completedSteps = listOf(monitoring.isListenerEnabled, hasApps).count { it }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
        ChecklistHeader(completedSteps = completedSteps)

        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                ChecklistStepRow(
                    done = monitoring.isListenerEnabled,
                    title = stringResource(
                        if (monitoring.isListenerEnabled) R.string.home_checklist_access_done else R.string.home_checklist_access_todo,
                    ),
                    actionLabel = if (monitoring.isListenerEnabled) null else stringResource(R.string.home_checklist_access_action),
                    onClick = if (monitoring.isListenerEnabled) null else onEnableAccess,
                )
                ChecklistStepRow(
                    done = hasApps,
                    title = if (hasApps) {
                        pluralStringResource(R.plurals.home_banner_apps_monitored, monitoring.monitoredAppCount, monitoring.monitoredAppCount)
                    } else {
                        stringResource(R.string.home_checklist_apps_todo)
                    },
                    actionLabel = if (hasApps) null else stringResource(R.string.home_checklist_apps_action),
                    onClick = onManageApps,
                )
                ChecklistStepRow(
                    done = false,
                    current = true,
                    title = stringResource(R.string.home_checklist_rule_title),
                    actionLabel = null,
                    onClick = null,
                )
                CurrentStepContent(
                    templates = templates,
                    onCreateFromTemplate = onCreateFromTemplate,
                )
            }
        }
    }
}

/** Expanded body of the current step, indented under its icon and joined to it by a vertical connector. */
@Composable
private fun CurrentStepContent(
    templates: ImmutableList<RuleTemplateInfo>,
    onCreateFromTemplate: (RuleTemplateInfo) -> Unit,
) {
    val tokens = NotificappTheme.tokens
    val connectorColor = tokens.colors.hairline
    val stepIconSize = tokens.sizes.icon
    val connectorWidth = tokens.border.hairline * 2
    Column(
        modifier = Modifier
            .drawBehind {
                val x = stepIconSize.toPx() / 2
                drawLine(connectorColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = connectorWidth.toPx())
            }
            .padding(start = stepIconSize + tokens.spacing.md, top = tokens.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        Text(
            text = stringResource(R.string.home_starter_rules_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
        StarterTemplates(
            templates = templates,
            onCreateFromTemplate = onCreateFromTemplate,
            cardStyle = NotificappStyles.innerPanelStyle,
            cardShape = MaterialTheme.shapes.medium,
        )
    }
}

@Composable
private fun ChecklistHeader(completedSteps: Int) {
    val tokens = NotificappTheme.tokens
    val progressText = stringResource(R.string.home_checklist_progress, completedSteps, STEP_COUNT)
    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(title = stringResource(R.string.home_checklist_title))
            Text(
                text = progressText,
                style = tokens.textStyles.numeric,
                color = tokens.colors.textSecondary,
            )
        }
        ProgressBar(
            progress = completedSteps / STEP_COUNT.toFloat(),
            modifier = Modifier.semantics { contentDescription = progressText },
        )
    }
}

/**
 * One-line checklist row. Tappable when [onClick] is set; shows [actionLabel] or a chevron as the
 * affordance. [current] marks the active step with the primary color and a bolder title.
 */
@Composable
private fun ChecklistStepRow(
    done: Boolean,
    title: String,
    actionLabel: String?,
    onClick: (() -> Unit)?,
    current: Boolean = false,
) {
    val tokens = NotificappTheme.tokens
    val currentStepLabel = if (current) stringResource(R.string.home_checklist_current_step) else null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = actionLabel ?: title, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {
                if (currentStepLabel != null) stateDescription = currentStepLabel
            }
            .heightIn(min = tokens.sizes.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        Icon(
            imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = when {
                done -> tokens.colors.success
                current -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            },
            modifier = Modifier.size(tokens.sizes.icon),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (current) FontWeight.Bold else null,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        when {
            actionLabel != null -> Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )

            onClick != null -> Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
