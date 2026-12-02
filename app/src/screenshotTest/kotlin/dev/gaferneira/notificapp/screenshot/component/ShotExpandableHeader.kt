package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.ExpandableHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotExpandableHeader() {
    NotificappTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            ExpandableHeader(title = "Conditions", expanded = false, actionLabel = "Expand", onClick = {}, summary = "3 conditions")
            ExpandableHeader(title = "Conditions", expanded = true, actionLabel = "Collapse", onClick = {})
        }
    }
}
