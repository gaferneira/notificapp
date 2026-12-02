@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotSkeletonBlock() = SkeletonBlockPreview()

@Composable
private fun SkeletonBlockPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        val shimmer = rememberShimmerState()
        Column(modifier = Modifier.padding(tokens.spacing.lg), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            SkeletonBlock(modifier = Modifier.fillMaxWidth().height(tokens.sizes.actionButton), shimmer = shimmer)
            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f).height(tokens.sizes.iconSmall), shimmer = shimmer)
        }
    }
}

@Composable
private fun SkeletonBlockPreview() = SkeletonBlockPreviewContent()

@Composable
private fun SkeletonBlockPreviewDark() = SkeletonBlockPreviewContent()
