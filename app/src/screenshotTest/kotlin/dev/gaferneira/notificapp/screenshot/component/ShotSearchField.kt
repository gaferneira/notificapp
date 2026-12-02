@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.SearchField
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotSearchField() = SearchFieldPreview()

@Composable
private fun SearchFieldPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md), modifier = Modifier.padding(tokens.spacing.lg)) {
            SearchField(query = "", onQueryChange = {}, placeholder = "Search rules", clearContentDescription = "Clear search")
            SearchField(query = "Klarna", onQueryChange = {}, placeholder = "Search rules", clearContentDescription = "Clear search")
        }
    }
}

@Composable
private fun SearchFieldPreview() = SearchFieldPreviewContent()

@Composable
private fun SearchFieldPreviewDark() = SearchFieldPreviewContent()

@Composable
private fun SearchFieldPreviewLargeFont() = SearchFieldPreviewContent()
