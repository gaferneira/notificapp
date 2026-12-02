@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.DropdownPill
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotDropdownPill() = DropdownPillPreview()

@Composable
private fun DropdownPillPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            DropdownPill(selected = "7 days", options = listOf("7 days", "30 days", "All time"), optionLabel = { it }, onSelect = {})
            DropdownPill(
                selected = "Rule runs",
                options = listOf("Rule runs", "Captured"),
                optionLabel = { it },
                onSelect = {},
                leadingIcon = Icons.Outlined.Bolt,
            )
            DropdownPill(selected = "30 days", options = listOf("7 days", "30 days"), optionLabel = { it }, onSelect = {}, loading = true)
        }
    }
}

@Composable
private fun DropdownPillPreview() = DropdownPillPreviewContent()

@Composable
private fun DropdownPillPreviewDark() = DropdownPillPreviewContent()

@Composable
private fun DropdownPillPreviewLargeFont() = DropdownPillPreviewContent()
