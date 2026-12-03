package dev.gaferneira.notificapp.features.backup.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.StatTile
import dev.gaferneira.notificapp.core.designsystem.component.StatTileVariant
import dev.gaferneira.notificapp.core.designsystem.component.StatusPill
import dev.gaferneira.notificapp.core.designsystem.component.StatusPillTone
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.domain.model.BackupSection
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.Operation
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiEvent
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiState

/**
 * "Restore a backup": pick a file, unlock it with its password, review what it contains, then
 * restore (after a confirmation, since it replaces everything).
 */
@Composable
internal fun RestoreSection(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = NotificappTheme.tokens.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.headerGap)) {
        SectionHeader(
            title = stringResource(R.string.backup_restore_title),
            subtitle = stringResource(R.string.backup_restore_body),
        )
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                when {
                    uiState.restoreFileUri == null -> OutlinedButton(
                        onClick = { onEvent(UiEvent.OnChooseRestoreFileClicked) },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.backup_choose_file)) }
                    uiState.preview == null -> UnlockControls(uiState = uiState, onEvent = onEvent)
                    else -> PreviewControls(manifest = uiState.preview, uiState = uiState, onEvent = onEvent)
                }
                uiState.restoreError?.let { error ->
                    Text(
                        text = error.asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlockControls(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.md)) {
        StatusPill(
            icon = Icons.Default.CheckCircle,
            text = stringResource(R.string.backup_file_selected),
            tone = StatusPillTone.Positive,
        )
        if (uiState.restoreNeedsPassword) {
            uiState.restoreEnvelope?.passwordHint?.let { hint ->
                Text(
                    text = stringResource(R.string.backup_restore_hint, hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NotificappTheme.tokens.colors.textSecondary,
                )
            }
            PasswordField(
                value = uiState.restorePassword,
                label = stringResource(R.string.backup_password),
                enabled = !uiState.isBusy,
                error = null,
                onValueChange = { onEvent(UiEvent.OnRestorePasswordChanged(it)) },
            )
        } else {
            WarningNote(text = stringResource(R.string.backup_restore_unencrypted_note))
        }
        if (uiState.operation == Operation.INSPECTING) {
            ProgressRow(label = stringResource(R.string.backup_unlocking), progress = null)
        }
        ActionRow(
            otherEnabled = !uiState.isBusy,
            onOther = { onEvent(UiEvent.OnRestoreFileCleared) },
            actionLabel = stringResource(if (uiState.restoreNeedsPassword) R.string.backup_unlock else R.string.backup_show_contents),
            actionEnabled = uiState.canUnlock,
            onAction = { onEvent(UiEvent.OnUnlockClicked) },
        )
    }
}

@Composable
private fun PreviewControls(manifest: BackupManifest, uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.md)) {
        ManifestSummary(manifest = manifest)
        if (manifest.includesHistory) {
            CheckboxRow(
                checked = uiState.restoreHistory,
                enabled = !uiState.isBusy,
                label = stringResource(R.string.backup_restore_history),
                supporting = null,
                onCheckedChange = { onEvent(UiEvent.OnRestoreHistoryChanged(it)) },
            )
        }
        WarningNote(text = stringResource(R.string.backup_restore_warning), isError = true)
        if (uiState.operation == Operation.RESTORING) {
            ProgressRow(label = stringResource(R.string.backup_restoring), progress = uiState.progress)
        }
        ActionRow(
            otherEnabled = !uiState.isBusy,
            onOther = { onEvent(UiEvent.OnRestoreFileCleared) },
            actionLabel = stringResource(R.string.backup_restore_action),
            actionEnabled = uiState.canRestore,
            onAction = { onEvent(UiEvent.OnRestoreClicked) },
        )
    }
}

/** "Choose another file" next to the primary action of the current restore step. */
@Composable
private fun ActionRow(
    otherEnabled: Boolean,
    onOther: () -> Unit,
    actionLabel: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
        OutlinedButton(onClick = onOther, enabled = otherEnabled, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.backup_choose_other_file))
        }
        Button(onClick = onAction, enabled = actionEnabled, modifier = Modifier.weight(1f)) { Text(actionLabel) }
    }
}

/** When and by which version the backup was made, the three main counts as tiles, then what the history holds. */
@Composable
private fun ManifestSummary(manifest: BackupManifest, modifier: Modifier = Modifier) {
    val spacing = NotificappTheme.tokens.spacing
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        manifest.createdAt,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR,
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Column {
            Text(
                text = stringResource(R.string.backup_preview_date, date),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.backup_preview_version, manifest.appVersion),
                style = MaterialTheme.typography.bodySmall,
                color = NotificappTheme.tokens.colors.textSecondary,
            )
        }
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            CountTile(manifest.count(BackupSection.RULES), stringResource(R.string.backup_stat_rules), Modifier.weight(1f))
            CountTile(manifest.count(BackupSection.WEBHOOKS), stringResource(R.string.backup_stat_webhooks), Modifier.weight(1f))
            CountTile(manifest.count(BackupSection.SELECTED_APPS), stringResource(R.string.backup_stat_apps), Modifier.weight(1f))
        }
        Text(
            text = if (manifest.includesHistory) {
                stringResource(
                    R.string.backup_preview_history,
                    manifest.count(BackupSection.NOTIFICATIONS),
                    manifest.count(BackupSection.EXECUTIONS),
                )
            } else {
                stringResource(R.string.backup_preview_no_history)
            },
            style = MaterialTheme.typography.bodySmall,
            color = NotificappTheme.tokens.colors.textSecondary,
        )
    }
}

@Composable
private fun CountTile(count: Int, label: String, modifier: Modifier = Modifier) {
    StatTile(
        value = count.toString(),
        label = label,
        variant = StatTileVariant.Inset,
        modifier = modifier.fillMaxHeight(),
    )
}
