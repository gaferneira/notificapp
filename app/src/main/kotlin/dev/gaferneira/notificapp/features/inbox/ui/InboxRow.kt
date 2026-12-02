@file:Suppress("MatchingDeclarationName") // the row composable shares its file with the small position enum

package dev.gaferneira.notificapp.features.inbox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.AppIcon
import dev.gaferneira.notificapp.features.inbox.contract.InboxOutcome
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Where a row sits in its day's card; picks the corner shape and which edges are shared with a neighbour. */
internal enum class RowPosition(val hasAbove: Boolean, val hasBelow: Boolean) {
    Single(hasAbove = false, hasBelow = false),
    Top(hasAbove = false, hasBelow = true),
    Middle(hasAbove = true, hasBelow = true),
    Bottom(hasAbove = true, hasBelow = false),
}

internal fun rowPosition(hasRowAbove: Boolean, hasRowBelow: Boolean): RowPosition = when {
    hasRowAbove && hasRowBelow -> RowPosition.Middle
    hasRowAbove -> RowPosition.Bottom
    hasRowBelow -> RowPosition.Top
    else -> RowPosition.Single
}

/**
 * One notification, compact (about 72dp): app icon | title and time / "App · preview" | outcome
 * indicator. Rows of the same day are drawn as one grouped card: [position] picks the corners, and
 * the shared edges become an inset hairline divider. Every text line is single-line so long titles
 * or large font scales never grow the row without bound.
 */
@Composable
internal fun InboxRow(
    notification: NotificationItem,
    position: RowPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val shape = position.shape(tokens.radius.card)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.colors.card)
            .clickable(onClick = onClick)
            .groupedBorder(shape, position, GroupedBorderStyle(tokens.colors.hairline, tokens.colors.card, tokens.border.hairline, tokens.spacing.cardPadding))
            .heightIn(min = tokens.sizes.minTouchTarget + tokens.spacing.xl)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(packageName = notification.appPackageName, appName = notification.appName, size = tokens.sizes.iconBadge)
        InboxRowText(notification = notification, modifier = Modifier.weight(1f))
        OutcomeIndicator(outcome = notification.outcome)
    }
}

@Composable
private fun InboxRowText(notification: NotificationItem, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val secondary = notification.content?.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.inbox_row_app_and_preview, notification.appName, it) }
        ?: notification.appName
    Column(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = notification.title.orEmpty().ifBlank { notification.appName },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = rememberRowTime(notification.timestamp),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.textMuted,
                maxLines = 1,
            )
        }
        Text(
            text = secondary,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Trailing status of a row: handled (green check, "N rules"), dry run only (amber flask), failed
 * (red alert). A notification no rule touched shows nothing: that is the normal, quiet state.
 * Icon and label always travel together so the state never relies on color alone.
 */
@Composable
private fun OutcomeIndicator(outcome: InboxOutcome, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val (icon, color, label) = when (outcome) {
        InboxOutcome.NotHandled -> return
        is InboxOutcome.Handled -> Triple(
            Icons.Filled.CheckCircle,
            tokens.colors.success,
            if (outcome.ruleCount > 0) {
                pluralStringResource(R.plurals.inbox_outcome_rules, outcome.ruleCount, outcome.ruleCount)
            } else {
                stringResource(R.string.inbox_outcome_handled)
            },
        )
        InboxOutcome.DryRunOnly -> Triple(Icons.Outlined.Science, tokens.colors.warning, stringResource(R.string.inbox_outcome_dry_run))
        InboxOutcome.Failed -> Triple(Icons.Outlined.ErrorOutline, tokens.colorScheme.error, stringResource(R.string.inbox_outcome_failed))
    }
    OutcomeLabel(icon = icon, label = label, color = color, modifier = modifier)
}

@Composable
private fun OutcomeLabel(icon: ImageVector, label: String, color: Color, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(tokens.sizes.iconSmall))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

private fun RowPosition.shape(radius: Dp): Shape = RoundedCornerShape(
    topStart = if (hasAbove) Dp.Hairline else radius,
    topEnd = if (hasAbove) Dp.Hairline else radius,
    bottomEnd = if (hasBelow) Dp.Hairline else radius,
    bottomStart = if (hasBelow) Dp.Hairline else radius,
)

/** Colors and metrics of the grouped-row outline. */
private data class GroupedBorderStyle(val color: Color, val cardColor: Color, val width: Dp, val inset: Dp)

/**
 * Hairline outline of a grouped row. The outline is drawn whole (sides included, so neighbours join
 * without notches); on edges shared with a neighbour the horizontal line is painted over with the
 * card color and, below, replaced by a divider inset by [inset] (same look as `GroupedListCard`).
 */
private fun Modifier.groupedBorder(shape: Shape, position: RowPosition, style: GroupedBorderStyle): Modifier = drawWithContent {
    drawContent()
    val color = style.color
    val cardColor = style.cardColor
    val inset = style.inset
    val stroke = style.width.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)
    clipRect {
        drawOutline(outline, color, style = Stroke(stroke * 2))
    }
    val spanStart = Offset(stroke, 0f)
    val span = Size(size.width - 2 * stroke, stroke)
    if (position.hasAbove) drawRect(cardColor, topLeft = spanStart, size = span)
    if (position.hasBelow) {
        drawRect(cardColor, topLeft = Offset(stroke, size.height - stroke), size = span)
        drawRect(
            color = color,
            topLeft = Offset(inset.toPx(), size.height - stroke),
            size = Size(size.width - 2 * inset.toPx(), stroke),
        )
    }
}

/** Locale short time (e.g. 21:56 or 9:56 PM); the day header above the row carries the date. */
@Composable
internal fun rememberRowTime(timestamp: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(timestamp, locale) { formatRowTime(timestamp, locale, ZoneId.systemDefault()) }
}

internal fun formatRowTime(timestamp: Long, locale: Locale, zone: ZoneId): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(Instant.ofEpochMilli(timestamp).atZone(zone))
