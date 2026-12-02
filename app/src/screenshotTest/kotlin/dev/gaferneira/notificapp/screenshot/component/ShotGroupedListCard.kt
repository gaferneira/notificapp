@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotGroupedListCard() = GroupedListCardPreview()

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

@Composable
private fun GroupedListCardPreview() = GroupedListCardPreviewContent()

@Composable
private fun GroupedListCardPreviewDark() = GroupedListCardPreviewContent()
