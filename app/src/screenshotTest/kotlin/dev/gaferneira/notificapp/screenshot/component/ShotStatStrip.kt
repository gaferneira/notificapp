@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.StatStrip
import dev.gaferneira.notificapp.core.designsystem.component.StatStripItem
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotStatStrip() = StatStripPreview()

@Composable
private fun StatStripPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md), modifier = Modifier.padding(tokens.spacing.lg)) {
            StatStrip(
                items = listOf(
                    StatStripItem("128", "Captured", onClick = {}),
                    StatStripItem("94", "Handled", onClick = {}),
                    StatStripItem("12.5k", "Actions", contentDescription = "12,543", onClick = {}),
                    StatStripItem("7", "Values"),
                ),
            )
            StatStrip(items = listOf(StatStripItem("551.009 kWh", "Usage"), StatStripItem("199,81\$", "Cost")))
        }
    }
}

@Composable
private fun StatStripPreview() = StatStripPreviewContent()

@Composable
private fun StatStripPreviewDark() = StatStripPreviewContent()

@Composable
private fun StatStripPreviewLargeFont() = StatStripPreviewContent()
