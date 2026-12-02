@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.ErrorStateCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotErrorStateCard() = ErrorStateCardPreview()

@Composable
private fun ErrorStateCardPreviewContent() {
    NotificappTheme {
        Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.md), modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg)) {
            ErrorStateCard(
                title = "Couldn't load your insights",
                message = "Your data is safe on this device. Try again in a moment.",
                retryLabel = "Retry",
                onRetry = {},
                isRetrying = false,
            )
            ErrorStateCard(
                title = "Couldn't load your insights",
                message = "Your data is safe on this device. Try again in a moment.",
                retryLabel = "Retry",
                onRetry = {},
                isRetrying = true,
            )
        }
    }
}

@Composable
private fun ErrorStateCardPreview() = ErrorStateCardPreviewContent()

@Composable
private fun ErrorStateCardPreviewDark() = ErrorStateCardPreviewContent()

@Composable
private fun ErrorStateCardPreviewLargeFont() = ErrorStateCardPreviewContent()
