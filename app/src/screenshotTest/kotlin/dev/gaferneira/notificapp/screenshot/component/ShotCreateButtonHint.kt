package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.CreateButtonHint
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotCreateButtonHint() {
    NotificappTheme { CreateButtonHint(modifier = Modifier.padding(16.dp)) }
}
