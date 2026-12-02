@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.SegmentedTabs
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotSegmentedTabs() = SegmentedTabsPreview()

@Composable
private fun SegmentedTabsPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md), modifier = Modifier.padding(tokens.spacing.lg)) {
            SegmentedTabs(labels = listOf("All", "Income", "Spendings"), selectedIndex = 0, onSelect = {})
            SegmentedTabs(labels = listOf("Rules", "Apps", "Actions", "Values"), selectedIndex = 2, onSelect = {})
        }
    }
}

@Composable
private fun SegmentedTabsPreview() = SegmentedTabsPreviewContent()

@Composable
private fun SegmentedTabsPreviewDark() = SegmentedTabsPreviewContent()

@Composable
private fun SegmentedTabsPreviewLargeFont() = SegmentedTabsPreviewContent()
