package dev.gaferneira.notificapp.features.insights.ui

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.OutcomeCounts

/** Only the non-zero outcome counts, joined with a dot; the failed count is highlighted in the error color. */
@Composable
internal fun outcomeCountsText(counts: OutcomeCounts, prefix: String? = null): AnnotatedString {
    val errorColor = MaterialTheme.colorScheme.error
    val succeeded = if (counts.success > 0) pluralStringResource(R.plurals.insights_outcome_succeeded, counts.success, counts.success) else null
    val failed = if (counts.failed > 0) pluralStringResource(R.plurals.insights_tile_actions_failed, counts.failed, counts.failed) else null
    val skipped = if (counts.skipped > 0) pluralStringResource(R.plurals.insights_outcome_skipped, counts.skipped, counts.skipped) else null
    return buildAnnotatedString {
        val parts = listOfNotNull(prefix, succeeded, failed, skipped)
        parts.forEachIndexed { index, part ->
            if (index > 0) append(" · ")
            if (part == failed) {
                withStyle(SpanStyle(color = errorColor, fontWeight = FontWeight.SemiBold)) { append(part) }
            } else {
                append(part)
            }
        }
    }
}

/**
 * A title (+ optional subtitle, plain or [annotatedSubtitle]) row with an optional leading icon (or
 * custom [leading] content) and trailing value; clickable (with a trailing chevron) when [onClick] is set; [muted] dims the title. Rows own their
 * horizontal padding so they sit inside a `GroupedListCard` and ripples fill the whole row.
 */
@Composable
internal fun InsightsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    annotatedSubtitle: AnnotatedString? = null,
    trailing: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    muted: Boolean = false,
) {
    val tokens = NotificappTheme.tokens
    val clickable = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickable)
            .heightIn(min = tokens.sizes.minTouchTarget)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        if (leading != null) {
            leading()
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.colors.textSecondary,
                modifier = Modifier.size(tokens.sizes.icon),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (muted) tokens.colors.textSecondary else tokens.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val supporting = annotatedSubtitle ?: subtitle?.let { AnnotatedString(it) }
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
                maxLines = 1,
            )
        }
        // A chevron marks the rows that open something; rows without one (e.g. a deleted rule) are inert.
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.colors.textSecondary,
                modifier = Modifier.size(tokens.sizes.icon),
            )
        }
    }
}
