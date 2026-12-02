@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.InlineGlyphHint
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotInlineGlyphHint() = InlineGlyphHintPreview()

@Composable
private fun InlineGlyphHintPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(modifier = Modifier.padding(tokens.spacing.lg)) {
            InlineGlyphHint(template = "Tap %1\$s to create your first rule", contentDescription = "Tap the Create rule button")
            InlineGlyphHint(
                template = "Tap %1\$s to create your first rule",
                contentDescription = "Tap the Create rule button",
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
private fun InlineGlyphHintPreview() = InlineGlyphHintPreviewContent()

@Composable
private fun InlineGlyphHintPreviewDark() = InlineGlyphHintPreviewContent()

@Composable
private fun InlineGlyphHintPreviewLargeFont() = InlineGlyphHintPreviewContent()
