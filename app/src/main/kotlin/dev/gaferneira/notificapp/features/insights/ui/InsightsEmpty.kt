package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.InlineGlyphHint
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.rememberStaticShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** The ghost dashboard is dimmed to this opacity so it reads as a preview, not as data. */
private const val GHOST_ALPHA = 0.5f

/** Rows of the ghost breakdown card: enough to suggest a list without pushing the message card off screen. */
private const val GHOST_BREAKDOWN_ROWS = 2

/**
 * Nothing to show yet (no rules, no data): a dimmed, non-interactive ghost of the dashboard around a card
 * that says when insights appear and where to create the first rule, plus an arrow at the bottom centre
 * pointing at the bottom bar's create button.
 */
@Composable
internal fun InsightsEmptyState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val shimmer = rememberStaticShimmerState()
    Column(modifier = modifier) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap),
        ) {
            Ghost { StatStripSkeleton(shimmer) }
            InsightsEmptyCard()
            Ghost {
                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap)) {
                    ActivitySkeleton(shimmer)
                    BreakdownSkeleton(shimmer, rows = GHOST_BREAKDOWN_ROWS)
                }
            }
        }
        // The create button is centred in the bottom bar, right under this arrow.
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = tokens.spacing.sm), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = null,
                tint = tokens.colors.textMuted,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/** Decorative and invisible to screen readers: it only suggests what the dashboard will look like. */
@Composable
private fun Ghost(content: @Composable () -> Unit) {
    Box(modifier = Modifier.graphicsLayer { alpha = GHOST_ALPHA }.clearAndSetSemantics {}) { content() }
}

@Composable
private fun InsightsEmptyCard(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            IconBadge(icon = Icons.Outlined.Insights)
            Text(
                text = stringResource(R.string.insights_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.colors.textPrimary,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Text(
            text = stringResource(R.string.insights_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            modifier = Modifier.padding(top = tokens.spacing.md),
        )
        InlineGlyphHint(
            template = stringResource(R.string.insights_create_hint),
            contentDescription = stringResource(R.string.insights_create_hint_a11y),
            modifier = Modifier.padding(top = tokens.spacing.md),
            textAlign = TextAlign.Start,
        )
    }
}
