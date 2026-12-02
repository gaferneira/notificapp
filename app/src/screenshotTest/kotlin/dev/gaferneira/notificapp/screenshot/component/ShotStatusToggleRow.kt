@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.StatusPillTone
import dev.gaferneira.notificapp.core.designsystem.component.StatusToggleRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotStatusToggleRow() = StatusToggleRowPreview()

@Composable
private fun StatusToggleRowPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            StatusToggleRow(
                icon = Icons.Default.CheckCircle,
                title = "Active",
                subtitle = "3 apps monitored",
                tone = StatusPillTone.Positive,
                checked = true,
                onCheckedChange = {},
            )
            StatusToggleRow(
                icon = Icons.Default.PauseCircle,
                title = "Paused",
                tone = StatusPillTone.Warning,
                checked = false,
                onCheckedChange = {},
            )
        }
    }
}

@Composable
private fun StatusToggleRowPreview() = StatusToggleRowPreviewContent()

@Composable
private fun StatusToggleRowPreviewDark() = StatusToggleRowPreviewContent()
