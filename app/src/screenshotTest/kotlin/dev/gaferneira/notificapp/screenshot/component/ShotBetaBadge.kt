@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.BetaBadge
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotBetaBadge() = BetaBadgePreview()

@Composable
private fun BetaBadgePreviewContent() {
    NotificappTheme {
        BetaBadge(modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg))
    }
}

@Composable
private fun BetaBadgePreview() = BetaBadgePreviewContent()

@Composable
private fun BetaBadgePreviewDark() = BetaBadgePreviewContent()
