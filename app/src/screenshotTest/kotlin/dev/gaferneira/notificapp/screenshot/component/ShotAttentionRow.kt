@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.AttentionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotAttentionRow() = AttentionRowPreview()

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

@Composable
private fun AttentionRowPreview() = AttentionRowPreviewContent()

@Composable
private fun AttentionRowPreviewDark() = AttentionRowPreviewContent()

@Composable
private fun AttentionRowPreviewLargeFont() = AttentionRowPreviewContent()
