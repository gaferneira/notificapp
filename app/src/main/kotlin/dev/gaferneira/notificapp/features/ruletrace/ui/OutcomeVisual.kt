package dev.gaferneira.notificapp.features.ruletrace.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.Style
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.features.ruletrace.domain.StepOutcome

/** How one [StepOutcome] looks: icon, tonal container, content color and its spoken label. */
@Immutable
internal data class OutcomeVisual(
    val icon: ImageVector,
    val container: Color,
    val content: Color,
    @StringRes val labelRes: Int,
)

@Composable
internal fun StepOutcome.visual(): OutcomeVisual {
    val tokens = NotificappTheme.tokens
    return when (this) {
        StepOutcome.PASSED -> OutcomeVisual(Icons.Filled.Check, tokens.colors.successContainer, tokens.colors.onSuccessContainer, R.string.rule_trace_outcome_passed)
        StepOutcome.FAILED -> OutcomeVisual(
            Icons.Filled.Close,
            tokens.colorScheme.errorContainer,
            tokens.colorScheme.onErrorContainer,
            R.string.rule_trace_outcome_failed,
        )
        StepOutcome.NOT_EVALUATED -> OutcomeVisual(Icons.Filled.Remove, tokens.colors.tile, tokens.colors.textMuted, R.string.rule_trace_outcome_not_evaluated)
        StepOutcome.WARNING -> OutcomeVisual(Icons.Filled.Warning, tokens.colors.warningContainer, tokens.colors.onWarningContainer, R.string.rule_trace_outcome_warning)
        StepOutcome.INFO -> OutcomeVisual(
            Icons.Filled.Info,
            tokens.colorScheme.secondaryContainer,
            tokens.colorScheme.onSecondaryContainer,
            R.string.rule_trace_outcome_info,
        )
    }
}

/** The round status badge on the timeline; announces the outcome since the icon alone says nothing to TalkBack. */
@Composable
internal fun OutcomeBadge(outcome: StepOutcome, modifier: Modifier = Modifier) {
    val visual = outcome.visual()
    val label = stringResource(visual.labelRes)
    IconBadge(
        icon = visual.icon,
        modifier = modifier.semantics { contentDescription = label },
        style = Style {
            background(visual.container)
            size(tokens.sizes.iconBadgeSmall)
        },
        iconTint = visual.content,
    )
}

/** A bare outcome glyph for rows inside a step (conditions, actions). */
@Composable
internal fun OutcomeGlyph(outcome: StepOutcome, modifier: Modifier = Modifier) {
    val visual = outcome.visual()
    val tint = when (outcome) {
        StepOutcome.PASSED -> NotificappTheme.tokens.colors.success
        StepOutcome.FAILED -> NotificappTheme.tokens.colorScheme.error
        StepOutcome.WARNING -> NotificappTheme.tokens.colors.warning
        StepOutcome.NOT_EVALUATED -> NotificappTheme.tokens.colors.textMuted
        StepOutcome.INFO -> NotificappTheme.tokens.colorScheme.secondary
    }
    Icon(
        imageVector = visual.icon,
        contentDescription = stringResource(visual.labelRes),
        tint = tint,
        modifier = modifier.size(NotificappTheme.tokens.sizes.iconSmall),
    )
}
