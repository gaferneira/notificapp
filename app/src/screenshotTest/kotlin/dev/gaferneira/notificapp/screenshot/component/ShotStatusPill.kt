@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.StatusPill
import dev.gaferneira.notificapp.core.designsystem.component.StatusPillTone
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotStatusPill() = StatusPillPreview()

@Composable
private fun StatusPillPreview() {
    NotificappTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp)) {
            StatusPill(icon = Icons.Default.Settings, text = "Enabled")
            StatusPill(icon = Icons.Default.Settings, text = "Active", tone = StatusPillTone.Positive)
            StatusPill(icon = Icons.Default.Settings, text = "Paused", tone = StatusPillTone.Warning)
            StatusPill(icon = Icons.Default.Settings, text = "No access", tone = StatusPillTone.Error)
        }
    }
}

@Composable
private fun StatusPillPreviewDark() {
    NotificappTheme {
        StatusPill(icon = Icons.Default.Settings, text = "Enabled")
    }
}
