@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotSectionHeader() = SectionHeaderPreview()

@Composable
private fun SectionHeaderPreview() {
    NotificappTheme {
        SectionHeader(title = "Suggested for you", actionLabel = "See all", onActionClick = {}, showAccentDot = true)
    }
}

@Composable
private fun SectionHeaderPreviewDark() {
    NotificappTheme {
        SectionHeader(title = "Activity", subtitle = "Rule runs per day")
    }
}
