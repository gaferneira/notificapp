package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** A 1dp hairline divider in the design system's hairline color. */
@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    HorizontalDivider(modifier = modifier, thickness = tokens.border.hairline, color = tokens.colors.hairline)
}

/**
 * One card holding a list of rows separated by [HairlineDivider]s, inset from the card's edge
 * (grouped-list pattern). Rows own their own padding and click handling, so ripples fill the row.
 */
@Composable
fun <T> GroupedListCard(
    items: List<T>,
    modifier: Modifier = Modifier,
    row: @Composable (T) -> Unit,
) {
    val tokens = NotificappTheme.tokens
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.radius.card),
        color = tokens.colors.card,
        border = BorderStroke(tokens.border.hairline, tokens.colors.hairline),
    ) {
        Column {
            items.forEachIndexed { index, item ->
                row(item)
                if (index < items.lastIndex) {
                    HairlineDivider(modifier = Modifier.padding(horizontal = tokens.spacing.cardPadding))
                }
            }
        }
    }
}

@Composable
private fun GroupedListCardPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        GroupedListCard(
            items = listOf("Bank · Payment received", "Courier · Out for delivery", "A much longer row title that wraps"),
            modifier = Modifier.padding(tokens.spacing.lg),
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(tokens.spacing.cardPadding),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GroupedListCardPreview() = GroupedListCardPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GroupedListCardPreviewDark() = GroupedListCardPreviewContent()
