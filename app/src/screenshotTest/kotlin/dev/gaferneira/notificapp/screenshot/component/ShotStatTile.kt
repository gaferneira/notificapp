@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.BrandHeroContainer
import dev.gaferneira.notificapp.core.designsystem.component.StatTile
import dev.gaferneira.notificapp.core.designsystem.component.StatTileTone
import dev.gaferneira.notificapp.core.designsystem.component.StatTileVariant
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotStatTile() = StatTilePreview()

@Composable
private fun StatTilePreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            StatTile(value = "128", label = "Captured", icon = Icons.Outlined.Inbox, onClick = {})
            StatTile(
                value = "42",
                label = "Actions run",
                icon = Icons.Outlined.Bolt,
                supportingText = "3 failed",
                supportingTone = StatTileTone.Error,
                onClick = {},
            )
            StatTile(value = "0", label = "Last 7 days", variant = StatTileVariant.Inset)
            BrandHeroContainer {
                StatTile(
                    value = "1,204",
                    label = "Captured",
                    icon = Icons.Outlined.Inbox,
                    onClick = {},
                    variant = StatTileVariant.OnBrand,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun StatTilePreview() = StatTilePreviewContent()

@Composable
private fun StatTilePreviewDark() = StatTilePreviewContent()

@Composable
private fun StatTilePreviewLargeFont() = StatTilePreviewContent()
