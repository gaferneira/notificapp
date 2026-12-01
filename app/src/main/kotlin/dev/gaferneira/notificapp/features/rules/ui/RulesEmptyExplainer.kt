package dev.gaferneira.notificapp.features.rules.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dataset
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.BrandHeroContainer
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.InlineGlyphHint
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.BetaBadge
import dev.gaferneira.notificapp.core.ui.mapping.ui
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.BETA_ACTION_TYPES

/** Every action a rule can run, in the order the explainer lists them. */
private val explainerActions = listOf(
    ActionType.DISMISS_NOTIFICATION,
    ActionType.SNOOZE_NOTIFICATION,
    ActionType.CREATE_ALARM,
    ActionType.FLASH_ALERT,
    ActionType.READ_ALOUD,
    ActionType.COPY_TO_CLIPBOARD,
    ActionType.SEND_WEBHOOK,
    ActionType.SEND_REPLY,
    ActionType.SAVE_DATA,
)

private const val ACTION_GRID_COLUMNS = 2

/** The widest "WHEN"/"DO" label sets the width of both, so the two example lines align. */
private const val ANATOMY_LABEL_WIDTH_UNITS = 2

/**
 * First-run state: the user has no rules at all, so the screen teaches what a rule is, what it can
 * match and do, how to try one safely, and points at the bottom bar's create button to start. The
 * content is static (string resources) and checked against `docs/capabilities.md` in review.
 */
@Composable
internal fun EmptyRulesState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
    ) {
        ExplainerHero()
        ExplainerAnatomy()
        ExplainerMatches()
        ExplainerActions()
        ExplainerSafety()
        ExplainerStart()
    }
}

@Composable
private fun ExplainerHero() {
    val tokens = NotificappTheme.tokens
    BrandHeroContainer {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            Text(
                text = stringResource(R.string.rules_explainer_hero_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.rules_explainer_hero_body),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.onBrandSecondary,
            )
        }
    }
}

/** A titled block: a section header over its content. */
@Composable
private fun ExplainerSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.headerGap)) {
        SectionHeader(title = title)
        content()
    }
}

/**
 * WHEN -> DO, each explained in a sentence: the one idea everything else hangs on. Both chips share
 * the width of the wider one (measured, so translated labels fit). Under the WHEN chip an arrow
 * stretches down the full height of the WHEN explanation and points at the DO chip.
 */
@Composable
private fun ExplainerAnatomy() {
    val tokens = NotificappTheme.tokens
    val density = LocalDensity.current
    var chipWidthPx by remember { mutableIntStateOf(0) }
    val chipWidth = with(density) { chipWidthPx.toDp() }
    val onChipMeasured: (Int) -> Unit = { width -> if (width > chipWidthPx) chipWidthPx = width }
    ExplainerSection(stringResource(R.string.rules_explainer_how_title)) {
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                AnatomyLine(
                    label = stringResource(R.string.rules_explainer_when_label),
                    text = stringResource(R.string.rules_explainer_when_body),
                    container = tokens.colorScheme.primaryContainer,
                    content = tokens.colorScheme.onPrimaryContainer,
                    chipMinWidth = chipWidth,
                    onChipMeasured = onChipMeasured,
                    showConnector = true,
                )
                AnatomyLine(
                    label = stringResource(R.string.rules_explainer_do_label),
                    text = stringResource(R.string.rules_explainer_do_body),
                    container = tokens.colors.accentContainer,
                    content = tokens.colors.onAccentContainer,
                    chipMinWidth = chipWidth,
                    onChipMeasured = onChipMeasured,
                    showConnector = false,
                )
            }
        }
    }
}

/**
 * A chip beside its explanation. With [showConnector] the row takes the text's height and the space
 * under the chip holds a down arrow that fills it, linking this line to the next one.
 */
@Composable
@Suppress("LongParameterList") // Two call sites, each naming every argument
private fun AnatomyLine(
    label: String,
    text: String,
    container: Color,
    content: Color,
    chipMinWidth: Dp,
    onChipMeasured: (Int) -> Unit,
    showConnector: Boolean,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = if (showConnector) Modifier.height(IntrinsicSize.Min) else Modifier,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label.uppercase(Locale.current.platformLocale),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = content,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = maxOf(chipMinWidth, tokens.spacing.xxl * ANATOMY_LABEL_WIDTH_UNITS))
                    .onSizeChanged { onChipMeasured(it.width) }
                    .background(container, CircleShape)
                    .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.xs),
            )
            if (showConnector) {
                ConnectorArrow(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.spacing.xl)
                        .padding(top = tokens.spacing.xs),
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A vertical line with an arrowhead at the bottom, drawn to whatever height it is given. */
@Composable
private fun ConnectorArrow(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val color = tokens.colors.textMuted
    Spacer(
        modifier = modifier
            .width(tokens.spacing.lg)
            .clearAndSetSemantics {}
            .drawBehind {
                val stroke = tokens.spacing.xxs.toPx()
                val head = tokens.spacing.xs.toPx() + stroke
                val centerX = size.width / 2
                val bottom = size.height - stroke / 2
                drawLine(color, Offset(centerX, 0f), Offset(centerX, bottom), stroke, StrokeCap.Round)
                drawLine(color, Offset(centerX - head, bottom - head), Offset(centerX, bottom), stroke, StrokeCap.Round)
                drawLine(color, Offset(centerX + head, bottom - head), Offset(centerX, bottom), stroke, StrokeCap.Round)
            },
    )
}

@Composable
private fun ExplainerMatches() {
    val tokens = NotificappTheme.tokens
    ExplainerSection(stringResource(R.string.rules_explainer_match_title)) {
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                IconTextRow(Icons.Outlined.Apps, stringResource(R.string.rules_explainer_match_apps))
                IconTextRow(Icons.AutoMirrored.Outlined.Notes, stringResource(R.string.rules_explainer_match_text))
                IconTextRow(Icons.Outlined.Pin, stringResource(R.string.rules_explainer_match_numbers))
                IconTextRow(Icons.Outlined.Dataset, stringResource(R.string.rules_explainer_match_values))
                IconTextRow(Icons.Outlined.CalendarMonth, stringResource(R.string.rules_explainer_match_day))
                IconTextRow(Icons.Outlined.Schedule, stringResource(R.string.rules_explainer_match_time))
            }
        }
    }
}

@Composable
private fun IconTextRow(icon: ImageVector, text: String) {
    val tokens = NotificappTheme.tokens
    Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(tokens.sizes.icon),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Two columns of action tiles; each uses the same icon, label and description as the editor's action picker. */
@Composable
private fun ExplainerActions() {
    val tokens = NotificappTheme.tokens
    ExplainerSection(stringResource(R.string.rules_explainer_do_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap)) {
            explainerActions.chunked(ACTION_GRID_COLUMNS).forEach { rowActions ->
                // Tiles size to their own text: an intrinsic-height row under-measures the styled
                // card's padding and clips the description.
                Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap)) {
                    rowActions.forEach { type -> ActionTile(type, Modifier.weight(1f)) }
                    // An odd last row keeps its tile at half width instead of stretching it.
                    if (rowActions.size < ACTION_GRID_COLUMNS) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActionTile(type: ActionType, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val ui = type.ui()
    NotificappCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            IconBadge(icon = ui.icon)
            Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(ui.labelRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.colors.textPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (type in BETA_ACTION_TYPES) BetaBadge()
            }
            Text(
                text = stringResource(ui.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ExplainerSafety() {
    val tokens = NotificappTheme.tokens
    ExplainerSection(stringResource(R.string.rules_explainer_safe_title)) {
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                IconTextRow(Icons.Outlined.History, stringResource(R.string.rules_explainer_safe_history))
                IconTextRow(Icons.Outlined.Science, stringResource(R.string.rules_explainer_safe_dry_run))
            }
        }
    }
}

/**
 * Explains where rules come from and points at the bottom bar's create button (the bar's own
 * arrow bounces above it while there are no rules). No buttons here: "+" is the single way to
 * create a rule.
 */
@Composable
private fun ExplainerStart() {
    val tokens = NotificappTheme.tokens
    ExplainerSection(stringResource(R.string.rules_explainer_start_title)) {
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                Text(
                    text = stringResource(R.string.rules_explainer_start_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textPrimary,
                )
                InlineGlyphHint(
                    template = stringResource(R.string.rules_explainer_start_hint),
                    contentDescription = stringResource(R.string.rules_explainer_start_hint_a11y),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
