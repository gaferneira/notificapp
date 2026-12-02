@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.AppLogo
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotAppLogo() = AppLogoPreview()

@Composable
private fun AppLogoPreview() {
    NotificappTheme {
        AppLogo(size = 64.dp)
    }
}

@Composable
private fun AppLogoPreviewDark() {
    NotificappTheme {
        AppLogo(size = 64.dp)
    }
}
