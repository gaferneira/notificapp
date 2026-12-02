package dev.gaferneira.notificapp.features.inbox.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.GroupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowBackground
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowBorder
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.app.AppIcon
import dev.gaferneira.notificapp.core.ui.text.rememberRowTime
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem

/**
 * One run of [count] consecutive notifications from the same app: app icon | app name and time span /
 * "N notifications · latest title" | expand or collapse chevron. Tapping toggles the run in place.
 */
@Composable
internal fun RunSummaryRow(
    latest: NotificationItem,
    earliest: NotificationItem,
    count: Int,
    expanded: Boolean,
    position: GroupedRowPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val countLabel = pluralStringResource(R.plurals.inbox_run_count, count, count)
    val preview = latest.title.orEmpty().ifBlank { latest.content.orEmpty() }
    val secondary = if (preview.isBlank()) countLabel else stringResource(R.string.inbox_run_count_and_preview, countLabel, preview)
    val latestTime = rememberRowTime(latest.timestamp)
    val earliestTime = rememberRowTime(earliest.timestamp)
    val time = if (earliestTime == latestTime) latestTime else stringResource(R.string.inbox_run_time_span, earliestTime, latestTime)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .groupedRowBackground(position)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button }
            .groupedRowBorder(position)
            .heightIn(min = tokens.sizes.minTouchTarget + tokens.spacing.xl)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(packageName = latest.appPackageName, appName = latest.appName, size = tokens.sizes.iconBadge)
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = latest.appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(text = time, style = MaterialTheme.typography.labelMedium, color = tokens.colors.textMuted, maxLines = 1)
            }
            Text(
                text = if (expanded) stringResource(R.string.inbox_run_show_less, countLabel) else secondary,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = tokens.colors.textMuted,
            modifier = Modifier.size(tokens.sizes.iconSmall),
        )
    }
}
