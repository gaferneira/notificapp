@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.ChipOption
import dev.gaferneira.notificapp.core.designsystem.component.ChipSelector
import dev.gaferneira.notificapp.core.designsystem.component.CustomChip
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotChipSelector() = ChipSelectorPreview()

private val previewOptions = listOf(
    ChipOption(30, "30 s"),
    ChipOption(60, "1 min"),
    ChipOption(300, "5 min"),
)

@Composable
private fun ChipSelectorPreviewContent() {
    NotificappTheme {
        Column(modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg)) {
            ChipSelector(
                label = "Cooldown",
                options = previewOptions,
                selected = 60,
                onSelect = {},
                supportingText = "Ignore repeat matches inside this window.",
                custom = CustomChip(label = "Custom", selected = false, onClick = {}),
            )
        }
    }
}

@Composable
private fun ChipSelectorPreview() = ChipSelectorPreviewContent()

@Composable
private fun ChipSelectorPreviewDark() = ChipSelectorPreviewContent()
