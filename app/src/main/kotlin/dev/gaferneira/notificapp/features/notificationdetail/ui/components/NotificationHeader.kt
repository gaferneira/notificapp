package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import android.icu.text.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.AppIcon
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.RuleRef
import dev.gaferneira.notificapp.features.notificationdetail.ui.NotificationDetailTestTags
import dev.gaferneira.notificapp.util.timeAgo
import java.util.Date
import java.util.Locale

private const val COLLAPSED_CONTENT_LINES = 3

/**
 * The captured notification, compact: source app, absolute + relative time, title and text (three lines,
 * tap to expand). When a rule scrubbed the content it explains why the text is gone instead.
 */
@Composable
internal fun NotificationHeader(
    notification: Notification,
    redactedByRule: RuleRef?,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier.testTag(NotificationDetailTestTags.HEADER)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(packageName = notification.packageName, appName = notification.appName, size = tokens.sizes.appIcon)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = rememberPostedAt(notification.timestamp),
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.colors.textSecondary,
                )
            }
        }
        Column(modifier = Modifier.padding(top = tokens.spacing.md), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            if (notification.isContentRedacted) {
                RedactedNotice(redactedByRule)
            } else {
                NotificationText(notification)
            }
        }
    }
}

@Composable
private fun NotificationText(notification: Notification) {
    val tokens = NotificappTheme.tokens
    val title = notification.title
    val content = notification.content
    if (title == null && content == null) {
        Text(
            text = stringResource(R.string.notification_detail_no_text),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
    }
    if (title != null) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = tokens.colors.textPrimary,
        )
    }
    if (content != null) {
        ExpandableText(text = content)
    }
}

/** Text that shows [COLLAPSED_CONTENT_LINES] lines and toggles by tapping itself, but only when it is cut. */
@Composable
private fun ExpandableText(text: String, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    val toggleLabel = stringResource(if (expanded) R.string.notification_detail_show_less else R.string.notification_detail_show_more)
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = NotificappTheme.tokens.colors.textSecondary,
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_CONTENT_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        modifier = modifier.then(
            if (overflows || expanded) {
                Modifier.clickable(onClickLabel = toggleLabel, role = Role.Button) { expanded = !expanded }
            } else {
                Modifier
            },
        ),
    )
}

@Composable
private fun RedactedNotice(redactedByRule: RuleRef?) {
    val tokens = NotificappTheme.tokens
    Row(
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.VisibilityOff,
            contentDescription = null,
            tint = tokens.colors.textSecondary,
            modifier = Modifier.size(tokens.sizes.iconSmall),
        )
        Text(
            text = if (redactedByRule != null) {
                stringResource(R.string.notification_detail_redacted_by_rule, redactedByRule.name)
            } else {
                stringResource(R.string.notification_detail_redacted_generic)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
    }
}

/** "Oct 5, 2026, 6:42 PM · 3 hours ago", localized for the current (in-app) language. */
@Composable
private fun rememberPostedAt(timestamp: Long): String {
    val locale: Locale = LocalConfiguration.current.locales[0]
    val absolute = remember(timestamp, locale) {
        DateFormat.getInstanceForSkeleton("yMMMdjm", locale).format(Date(timestamp))
    }
    val relative = remember(timestamp, locale) { Date(timestamp).timeAgo(locale = locale) }
    return stringResource(R.string.notification_detail_posted_at, absolute, relative)
}
