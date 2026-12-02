package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappStyles
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Card showing a notification (app name, title, content) followed by its extracted field
 * values as chips. Shared between "Test against history" (one card per historical match) and
 * the Extract-data sheet's live sample-notification preview (one card for the current draft).
 *
 * @param extractedFields resolved fields, in display order
 */
@Composable
fun NotificationPreviewCard(
    appName: String,
    title: String?,
    content: String?,
    extractedFields: List<ExtractedField>,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier, style = NotificappStyles.innerPanelStyle) {
        Text(
            text = appName,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.colors.textSecondary,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = title ?: content ?: stringResource(R.string.notification_preview_no_content),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = tokens.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        content?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        ExtractedFieldChips(fields = extractedFields, modifier = Modifier.padding(top = tokens.spacing.sm))
    }
}

/** Renders resolved fields as suggestion chips; renders nothing when [fields] is empty. */
@Composable
fun ExtractedFieldChips(fields: List<ExtractedField>, modifier: Modifier = Modifier) {
    if (fields.isEmpty()) return

    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        fields.forEach { (name, value) ->
            Text(
                text = stringResource(R.string.notification_preview_field_chip, name, value),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .background(tokens.colorScheme.primaryContainer, CircleShape)
                    .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.xs),
            )
        }
    }
}

@Preview(showBackground = true, name = "PreviewCard Light")
@Preview(showBackground = true, name = "PreviewCard Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NotificationPreviewCardPreview() {
    NotificappTheme {
        NotificationPreviewCard(
            appName = "ICA Bank",
            title = "Purchase confirmed",
            content = "Totalt: 153,50 kr",
            extractedFields = listOf(ExtractedField("Amount", "153,50 kr")),
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}
