@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.ProgressBar
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotProgressBar() = ProgressBarPreview()

@Composable
private fun ProgressBarPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(
            modifier = Modifier.padding(tokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            ProgressBar(progress = 0f)
            ProgressBar(progress = 0.5f)
            ProgressBar(progress = 1f)
        }
    }
}

@Composable
private fun ProgressBarPreview() = ProgressBarPreviewContent()

@Composable
private fun ProgressBarPreviewDark() = ProgressBarPreviewContent()
