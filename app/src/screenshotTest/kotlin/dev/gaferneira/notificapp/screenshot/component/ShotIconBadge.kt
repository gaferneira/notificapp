@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotIconBadge() = IconBadgePreview()

@Composable
private fun IconBadgePreview() {
    NotificappTheme {
        IconBadge(icon = Icons.Default.Notifications)
    }
}

@Composable
private fun IconBadgePreviewDark() {
    NotificappTheme {
        IconBadge(icon = Icons.Default.Notifications)
    }
}
