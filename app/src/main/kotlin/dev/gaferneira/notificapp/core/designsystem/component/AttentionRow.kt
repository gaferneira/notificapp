package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * A compact clickable card row for something that needs attention: a warning icon, one line of
 * [text] and a chevron. The whole row is a button with a 48dp minimum height.
 */
@Composable
fun AttentionRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.radius.card),
        color = tokens.colors.card,
        border = BorderStroke(tokens.border.hairline, tokens.colors.hairline),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = tokens.sizes.minTouchTarget)
                .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = tokens.colors.warning,
                modifier = Modifier.size(tokens.sizes.iconSmall),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(tokens.sizes.iconSmall),
            )
        }
    }
}

@Composable
private fun AttentionRowPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
            modifier = Modifier.padding(tokens.spacing.lg),
        ) {
            AttentionRow(text = "2 webhooks failing · 3 quiet rules", onClick = {})
            AttentionRow(text = "A very long attention message that has to be cut to a single line", onClick = {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun AttentionRowPreview() = AttentionRowPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AttentionRowPreviewDark() = AttentionRowPreviewContent()

@Preview(showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun AttentionRowPreviewLargeFont() = AttentionRowPreviewContent()
