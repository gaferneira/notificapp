package dev.gaferneira.notificapp.features.backup.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.Operation
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiState

private val previewManifest = BackupManifest(
    formatVersion = 1,
    appVersion = "1.0.0",
    dbSchemaVersion = 1,
    createdAt = 1_760_000_000_000L,
    includesHistory = true,
    counts = mapOf("rules" to 6, "webhooks" to 2, "selectedApps" to 9, "notifications" to 1200, "executions" to 800),
)

@Composable
private fun ScreenPreviewContent(uiState: UiState) {
    NotificappTheme {
        BackupScreenContent(uiState = uiState, onEvent = {})
    }
}

private val createState = UiState(
    includeHistory = true,
    historyEstimate = BackupHistoryEstimate(1200, 800, 2000, 1_400_000),
    password = "hunter22!",
    confirmPassword = "hunter2",
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun BackupCreatePreview() = ScreenPreviewContent(createState)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackupCreatingPreview() = ScreenPreviewContent(
    UiState(historyEstimate = BackupHistoryEstimate(0, 0, 0, 0), operation = Operation.CREATING, progress = 0.4f),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun BackupUnlockPreview() = ScreenPreviewContent(
    UiState(
        restoreFileUri = "content://x",
        restorePassword = "wrong",
        restoreError = UiText.StringResource(R.string.backup_error_wrong_password),
    ),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun BackupRestorePreviewPreview() = ScreenPreviewContent(
    UiState(restoreFileUri = "content://x", preview = previewManifest, restoreHistory = true),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackupRestoringPreview() = ScreenPreviewContent(
    UiState(restoreFileUri = "content://x", preview = previewManifest, operation = Operation.RESTORING, progress = 0.6f),
)

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackupConfirmDialogPreview() = ScreenPreviewContent(
    UiState(restoreFileUri = "content://x", preview = previewManifest, showRestoreConfirmation = true),
)
