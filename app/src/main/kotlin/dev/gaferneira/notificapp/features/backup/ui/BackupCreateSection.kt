package dev.gaferneira.notificapp.features.backup.ui

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.BackupHint
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.MIN_PASSWORD_LENGTH
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.Operation
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiEvent
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiState

/** "Create a backup": what is included, the password (twice), the no-recovery warning and the create action. */
@Composable
internal fun CreateSection(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = NotificappTheme.tokens.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.headerGap)) {
        SectionHeader(
            title = stringResource(R.string.backup_create_title),
            subtitle = stringResource(R.string.backup_create_body),
        )
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                CheckboxRow(
                    checked = uiState.includeHistory,
                    enabled = !uiState.isBusy,
                    label = stringResource(R.string.backup_include_history),
                    supporting = historyHint(uiState.historyEstimate),
                    onCheckedChange = { onEvent(UiEvent.OnIncludeHistoryChanged(it)) },
                )
                UnencryptedOptOut(uiState = uiState, onEvent = onEvent)
                if (uiState.unencrypted) {
                    WarningNote(text = stringResource(R.string.backup_unencrypted_warning), isError = true)
                    CheckboxRow(
                        checked = uiState.unencryptedAcknowledged,
                        enabled = !uiState.isBusy,
                        label = stringResource(R.string.backup_unencrypted_acknowledge),
                        supporting = null,
                        onCheckedChange = { onEvent(UiEvent.OnUnencryptedAcknowledgedChanged(it)) },
                    )
                } else {
                    PasswordFields(uiState = uiState, onEvent = onEvent)
                }
                if (uiState.operation == Operation.CREATING) {
                    ProgressRow(label = stringResource(R.string.backup_creating), progress = uiState.progress)
                }
                Button(
                    onClick = { onEvent(UiEvent.OnCreateClicked) },
                    enabled = uiState.canCreate,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.backup_create_action)) }
            }
        }
    }
}

@Composable
private fun UnencryptedOptOut(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    CheckboxRow(
        checked = uiState.unencrypted,
        enabled = !uiState.isBusy,
        label = stringResource(R.string.backup_unencrypted_option),
        supporting = stringResource(R.string.backup_unencrypted_option_hint),
        onCheckedChange = { onEvent(UiEvent.OnUnencryptedChanged(it)) },
        modifier = modifier,
    )
}

/** Password twice, the optional hint (stored in plaintext) and the no-recovery warning. */
@Composable
private fun PasswordFields(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.md)) {
        PasswordField(
            value = uiState.password,
            label = stringResource(R.string.backup_password),
            enabled = !uiState.isBusy,
            error = if (uiState.passwordTooShort) stringResource(R.string.backup_password_too_short, MIN_PASSWORD_LENGTH) else null,
            onValueChange = { onEvent(UiEvent.OnPasswordChanged(it)) },
        )
        PasswordField(
            value = uiState.confirmPassword,
            label = stringResource(R.string.backup_password_confirm),
            enabled = !uiState.isBusy,
            error = if (uiState.passwordsMismatch) stringResource(R.string.backup_password_mismatch) else null,
            onValueChange = { onEvent(UiEvent.OnConfirmPasswordChanged(it)) },
        )
        HintField(
            value = uiState.passwordHint,
            label = stringResource(R.string.backup_password_hint),
            enabled = !uiState.isBusy,
            supporting = stringResource(R.string.backup_password_hint_supporting, BackupHint.MAX_LENGTH),
            error = when (uiState.hintProblem) {
                BackupHint.Problem.TOO_LONG -> stringResource(R.string.backup_error_hint_too_long, BackupHint.MAX_LENGTH)
                BackupHint.Problem.CONTAINS_PASSWORD -> stringResource(R.string.backup_error_hint_contains_password)
                null -> null
            },
            onValueChange = { onEvent(UiEvent.OnPasswordHintChanged(it)) },
        )
        WarningNote(text = stringResource(R.string.backup_password_warning))
    }
}

@Composable
private fun historyHint(estimate: BackupHistoryEstimate?): String? {
    val size = Formatter.formatShortFileSize(LocalContext.current, estimate?.approximateBytes ?: 0L)
    return when {
        estimate == null -> null
        estimate.isEmpty -> stringResource(R.string.backup_include_history_empty)
        else -> stringResource(R.string.backup_include_history_hint, estimate.notifications, estimate.executions, size)
    }
}
