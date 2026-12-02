package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.FlowStepRow
import dev.gaferneira.notificapp.core.designsystem.component.rememberFlowChipWidth
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotFlowStepRow() {
    NotificappTheme {
        val colors = NotificappTheme.tokens.colorScheme
        val width = rememberFlowChipWidth()
        Column(modifier = Modifier.padding(16.dp)) {
            FlowStepRow(
                label = "When",
                container = colors.primaryContainer,
                content = colors.onPrimaryContainer,
                chipMinWidth = width.width,
                onChipMeasured = width::onMeasured,
                showConnector = true,
            ) { Text("Notification from Bank contains \"payment\"") }
            FlowStepRow(
                label = "Then",
                container = colors.secondaryContainer,
                content = colors.onSecondaryContainer,
                chipMinWidth = width.width,
                onChipMeasured = width::onMeasured,
                showConnector = false,
                onClick = {},
                onClickLabel = "Edit",
            ) { Text("Dismiss and extract amount") }
        }
    }
}
