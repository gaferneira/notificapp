@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotQuickFilterChip() = QuickFilterChipPreview()

@Composable
private fun QuickFilterChipPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            QuickFilterChip(label = "All", count = 12, selected = true, onClick = {})
            QuickFilterChip(label = "Dry run", count = 2, selected = false, onClick = {})
            QuickFilterChip(label = "2 apps", selected = true, onClick = {}, showDismissIcon = true, role = Role.Button)
        }
    }
}

@Composable
private fun QuickFilterChipPreview() = QuickFilterChipPreviewContent()

@Composable
private fun QuickFilterChipPreviewDark() = QuickFilterChipPreviewContent()

@Composable
private fun QuickFilterChipPreviewLargeFont() = QuickFilterChipPreviewContent()
