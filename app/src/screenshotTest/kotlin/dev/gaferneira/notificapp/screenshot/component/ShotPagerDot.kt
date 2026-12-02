@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.PagerDot
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotPagerDot() = PagerDotPreview()

@Composable
private fun PagerDotPreview() {
    NotificappTheme {
        Row {
            PagerDot(selected = true)
            PagerDot(selected = false)
        }
    }
}

@Composable
private fun PagerDotPreviewDark() {
    NotificappTheme {
        Row {
            PagerDot(selected = true)
            PagerDot(selected = false)
        }
    }
}
