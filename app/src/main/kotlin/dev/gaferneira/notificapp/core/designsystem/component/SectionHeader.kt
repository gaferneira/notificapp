package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Dashboard section header: an uppercase "eyebrow" [title] (announced as a heading) with an optional
 * optional one-line [subtitle] saying what the section measures, and an optional
 * trailing text action such as "See all". The action is shown only when both [actionLabel] and
 * [onActionClick] are provided; the row fills the width only in that case.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showAccentDot: Boolean = false,
) {
    val tokens = NotificappTheme.tokens
    val hasAction = actionLabel != null && onActionClick != null
    Row(
        // Only stretch when there is an action to push to the end; otherwise the header stays
        // wrap-content so it can sit inside a parent Row next to other content.
        modifier = if (hasAction) modifier.fillMaxWidth() else modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
            ) {
                Text(
                    text = title.uppercase(Locale.current.platformLocale),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.semantics { heading() },
                )
                if (showAccentDot) {
                    // Decorative "new" marker in the icon's coral; the section content says what is new.
                    Box(
                        modifier = Modifier
                            .size(tokens.sizes.indicatorDot)
                            .background(tokens.colors.accent, CircleShape),
                    )
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) { Text(actionLabel) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SectionHeaderPreview() {
    NotificappTheme {
        SectionHeader(title = "Suggested for you", actionLabel = "See all", onActionClick = {}, showAccentDot = true)
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SectionHeaderPreviewDark() {
    NotificappTheme {
        SectionHeader(title = "Activity", subtitle = "Rule runs per day")
    }
}
