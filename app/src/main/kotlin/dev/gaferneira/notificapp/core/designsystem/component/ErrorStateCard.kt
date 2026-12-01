package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.Style
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens

/** The spinner's stroke, in hairline units. */
private const val SPINNER_STROKE_UNITS = 2

private val errorBadgeStyle = Style { background(tokens.colorScheme.errorContainer) }

/**
 * A full-width failure card: an error-tinted icon badge, a [title], a reassuring [message] and a Retry
 * button. While [isRetrying] the card stays on screen and the button shows a spinner and is disabled,
 * so a retry never swaps the card for a loading skeleton. [style] adjusts the card (e.g. a hero's shape).
 */
@Composable
fun ErrorStateCard(
    title: String,
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    isRetrying: Boolean,
    modifier: Modifier = Modifier,
    style: Style = Style,
) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier, style = style) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            IconBadge(icon = Icons.Outlined.CloudOff, style = errorBadgeStyle, iconTint = MaterialTheme.colorScheme.error)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.colors.textPrimary,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            modifier = Modifier.padding(top = tokens.spacing.md),
        )
        Button(
            onClick = onRetry,
            enabled = !isRetrying,
            modifier = Modifier
                .padding(top = tokens.spacing.md)
                .fillMaxWidth()
                .heightIn(min = tokens.sizes.minTouchTarget),
        ) {
            if (isRetrying) {
                CircularProgressIndicator(
                    modifier = Modifier.size(tokens.sizes.iconSmall),
                    strokeWidth = tokens.border.hairline * SPINNER_STROKE_UNITS,
                )
                Text(text = retryLabel, modifier = Modifier.padding(start = tokens.spacing.sm))
            } else {
                Text(text = retryLabel)
            }
        }
    }
}

@Composable
private fun ErrorStateCardPreviewContent() {
    NotificappTheme {
        Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.md), modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg)) {
            ErrorStateCard(
                title = "Couldn't load your insights",
                message = "Your data is safe on this device. Try again in a moment.",
                retryLabel = "Retry",
                onRetry = {},
                isRetrying = false,
            )
            ErrorStateCard(
                title = "Couldn't load your insights",
                message = "Your data is safe on this device. Try again in a moment.",
                retryLabel = "Retry",
                onRetry = {},
                isRetrying = true,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ErrorStateCardPreview() = ErrorStateCardPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorStateCardPreviewDark() = ErrorStateCardPreviewContent()

@Preview(showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun ErrorStateCardPreviewLargeFont() = ErrorStateCardPreviewContent()
