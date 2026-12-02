package dev.gaferneira.notificapp.features.alarm.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.AlarmBackgroundType

@Composable
private fun AlarmScreenPreviewContent() {
    NotificappTheme {
        AlarmScreenContent(
            ui = AlarmCallUi(
                content = AlarmUi(title = "Payment received", text = "You got \$50 from Alex", appName = "Bank"),
                snooze = AlarmSnoozeUi(enabled = true, durationMinutes = 5, count = 0, maxCount = 3),
                background = AlarmBackgroundUi(type = AlarmBackgroundType.NONE, presetId = null, imageUri = null, imageIsDark = true),
            ),
            onDismiss = {},
            onSnooze = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AlarmScreenPreview() = AlarmScreenPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AlarmScreenPreviewDark() = AlarmScreenPreviewContent()

@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun AlarmScreenPreviewLargeFont() = AlarmScreenPreviewContent()
