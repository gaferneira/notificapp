package dev.gaferneira.notificapp.features.ruletrace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.ruletrace.contract.RuleTraceContract.TraceStepUi
import dev.gaferneira.notificapp.features.ruletrace.domain.StepOutcome
import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStepKind

/**
 * The vertical timeline of a trace: one row per step, an outcome badge on a connecting line, a title
 * with one line of detail, and details that open under it. Several steps may be open at once.
 */
@Composable
internal fun TraceTimeline(
    steps: List<TraceStepUi>,
    expanded: Set<TraceStepKind>,
    fieldNames: Map<String, String>,
    onToggle: (TraceStepKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        steps.forEachIndexed { index, step ->
            TimelineRow(
                step = step,
                isLast = index == steps.lastIndex,
                isExpanded = step.kind in expanded,
                fieldNames = fieldNames,
                onToggle = { onToggle(step.kind) },
            )
        }
    }
}

@Composable
private fun TimelineRow(
    step: TraceStepUi,
    isLast: Boolean,
    isExpanded: Boolean,
    fieldNames: Map<String, String>,
    onToggle: () -> Unit,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag(RuleTraceTestTags.step(step.kind)),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OutcomeBadge(step.outcome)
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.spacing.md)
                        .width(tokens.border.hairline * 2)
                        .background(tokens.colors.hairline)
                        .clearAndSetSemantics {},
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) tokens.spacing.none else tokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            StepHeader(step = step, isExpanded = isExpanded, onToggle = onToggle)
            if (isExpanded) {
                NotificappCard {
                    StepDetails(step = step, fieldNames = fieldNames)
                }
            }
        }
    }
}

@Composable
private fun StepHeader(step: TraceStepUi, isExpanded: Boolean, onToggle: () -> Unit) {
    val tokens = NotificappTheme.tokens
    val expandedLabel = stringResource(if (isExpanded) R.string.rule_trace_collapse else R.string.rule_trace_expand)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.iconBadgeSmall)
            .clickable(onClickLabel = expandedLabel, role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = expandedLabel },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(step.kind.titleRes()),
                style = MaterialTheme.typography.titleSmall,
                color = if (step.outcome == StepOutcome.NOT_EVALUATED) tokens.colors.textMuted else tokens.colors.textPrimary,
            )
            Text(
                text = step.summary(),
                style = MaterialTheme.typography.bodySmall,
                color = if (step.outcome == StepOutcome.FAILED) tokens.colorScheme.error else tokens.colors.textSecondary,
            )
            step.blockedBy?.let { gate ->
                Text(
                    text = stringResource(R.string.rule_trace_blocked, gate.gateText()),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textMuted,
                )
            }
        }
        Icon(
            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = tokens.colors.textMuted,
        )
    }
}
