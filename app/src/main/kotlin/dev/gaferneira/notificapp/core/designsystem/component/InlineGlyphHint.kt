package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.em
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** Glyph size relative to the hint text, so it scales with the user's font size. */
private val GLYPH_SIZE = 1.5.em
private const val GLYPH_ID = "inlineGlyph"
private const val GLYPH_ICON_FRACTION = 0.75f

/** Where [InlineGlyphHint] puts the glyph in its template. */
const val INLINE_GLYPH_PLACEHOLDER = "%1\$s"

/**
 * One line of hint text with a miniature of an accent button inline, e.g. "Tap (+) to create a rule".
 * [template] holds [INLINE_GLYPH_PLACEHOLDER] where the glyph goes; [contentDescription] replaces the
 * whole sentence for screen readers (a glyph has no text of its own).
 */
@Composable
fun InlineGlyphHint(
    template: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Add,
    textAlign: TextAlign = TextAlign.Center,
) {
    val tokens = NotificappTheme.tokens
    val before = template.substringBefore(INLINE_GLYPH_PLACEHOLDER)
    val after = template.substringAfter(INLINE_GLYPH_PLACEHOLDER, missingDelimiterValue = "")
    val text = remember(before, after) {
        buildAnnotatedString {
            append(before)
            appendInlineContent(GLYPH_ID, "+")
            append(after)
        }
    }
    val glyph = InlineTextContent(Placeholder(GLYPH_SIZE, GLYPH_SIZE, PlaceholderVerticalAlign.Center)) {
        Box(
            modifier = Modifier.fillMaxSize().background(tokens.colors.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.colors.onAccent,
                modifier = Modifier.fillMaxSize(GLYPH_ICON_FRACTION),
            )
        }
    }
    Text(
        text = text,
        inlineContent = mapOf(GLYPH_ID to glyph),
        style = MaterialTheme.typography.bodyMedium,
        color = tokens.colors.textSecondary,
        textAlign = textAlign,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    )
}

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

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun InlineGlyphHintPreview() = InlineGlyphHintPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InlineGlyphHintPreviewDark() = InlineGlyphHintPreviewContent()

@Preview(showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun InlineGlyphHintPreviewLargeFont() = InlineGlyphHintPreviewContent()
