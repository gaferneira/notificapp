@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.SheetOptionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotSheetOptionRow() = SheetOptionRowPreview()

@Composable
private fun SheetOptionRowPreviewContent() {
    NotificappTheme {
        SheetOptionRow(
            icon = Icons.Outlined.Edit,
            title = "Start from scratch",
            supportingText = "Pick the apps and conditions yourself",
            onClick = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.sm),
        )
    }
}

@Composable
private fun SheetOptionRowPreview() = SheetOptionRowPreviewContent()

@Composable
private fun SheetOptionRowPreviewDark() = SheetOptionRowPreviewContent()
