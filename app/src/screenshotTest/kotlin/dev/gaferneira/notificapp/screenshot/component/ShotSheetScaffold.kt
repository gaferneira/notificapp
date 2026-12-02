@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.SheetAction
import dev.gaferneira.notificapp.core.designsystem.component.SheetScaffold
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotSheetScaffold() = SheetScaffoldPreview()

@Composable
private fun SheetScaffoldPreviewContent() {
    NotificappTheme {
        SheetScaffold(
            title = "Flash alert",
            subtitle = "Blink the camera light when the rule matches.",
            primaryAction = SheetAction(label = "Add", onClick = {}),
            secondaryAction = SheetAction(label = "Cancel", onClick = {}),
        ) {
            Text("Sheet content", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun SheetScaffoldPreview() = SheetScaffoldPreviewContent()

@Composable
private fun SheetScaffoldPreviewDark() = SheetScaffoldPreviewContent()
