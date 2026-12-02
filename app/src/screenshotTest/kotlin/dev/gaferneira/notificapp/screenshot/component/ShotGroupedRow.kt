package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.GroupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowBackground
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowBorder
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotGroupedRow() {
    NotificappTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            Row3()
            Spacer(Modifier.height(12.dp))
            Text("Single", modifier = Modifier.groupedRowBackground(GroupedRowPosition.Single).groupedRowBorder(GroupedRowPosition.Single).padding(16.dp))
        }
    }
}

@Composable
private fun Row3() {
    Column {
        listOf(GroupedRowPosition.Top, GroupedRowPosition.Middle, GroupedRowPosition.Bottom).forEach { p ->
            Text(p.name, modifier = Modifier.groupedRowBackground(p).groupedRowBorder(p).padding(16.dp))
        }
    }
}
