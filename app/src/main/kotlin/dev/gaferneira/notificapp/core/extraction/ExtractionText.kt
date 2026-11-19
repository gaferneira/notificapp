package dev.gaferneira.notificapp.core.extraction

import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.Notification

/**
 * Builds the text a field extracts from. Shared by [RuleEngine] and the rule editor preview so
 * both always see exactly the same text.
 *
 * [ExtractionSource.TITLE_AND_CONTENT] joins the non-blank parts with a newline (title first), so
 * line-based methods see the title as line 1 and the content from line 2.
 */
fun extractionText(title: String?, content: String?, source: ExtractionSource): String = when (source) {
    ExtractionSource.TITLE -> title.orEmpty()
    ExtractionSource.CONTENT -> content.orEmpty()
    ExtractionSource.TITLE_AND_CONTENT -> listOfNotNull(title, content).filter { it.isNotBlank() }.joinToString("\n")
}

/** Convenience overload of [extractionText] for a [Notification]. */
fun extractionText(notification: Notification, source: ExtractionSource): String = extractionText(notification.title, notification.content, source)
