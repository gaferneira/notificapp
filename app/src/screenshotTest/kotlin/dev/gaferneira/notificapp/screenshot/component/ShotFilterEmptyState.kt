@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.FilterEmptyState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotFilterEmptyState() = FilterEmptyStatePreview()

@Composable
private fun FilterEmptyStatePreview() {
    NotificappTheme {
        FilterEmptyState(onClearFilters = {})
    }
}

@Composable
private fun FilterEmptyStateDarkPreview() {
    NotificappTheme(darkTheme = true) {
        FilterEmptyState(onClearFilters = {})
    }
}
