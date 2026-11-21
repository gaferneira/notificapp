package dev.gaferneira.notificapp.features.backup.ui

import android.content.res.Configuration
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.backup.BackupFile
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.core.ui.components.TonalCard
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.BackupHistoryEstimate
import dev.gaferneira.notificapp.domain.model.BackupManifest
import dev.gaferneira.notificapp.domain.model.BackupSection
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.MIN_PASSWORD_LENGTH
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.Operation
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiEffect
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiEvent
import dev.gaferneira.notificapp.features.backup.contract.BackupContract.UiState
import dev.gaferneira.notificapp.features.backup.viewmodel.BackupViewModel

/** Backup & restore screen: create an encrypted backup of the app, or restore one (replacing all current data). */
@Composable
fun BackupScreen(
    modifier: Modifier = Modifier,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val createLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFile.MIME_TYPE),
    ) { uri -> viewModel.onEvent(UiEvent.OnCreateDestinationChosen(uri?.toString())) }
    // "*/*": providers often hide the custom type; the file is sniffed by its magic header instead.
    val openLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> viewModel.onEvent(UiEvent.OnRestoreFileChosen(uri?.toString())) }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is UiEffect.LaunchCreateDocument -> createLauncher.launch(effect.fileName)
            UiEffect.LaunchOpenDocument -> openLauncher.launch(arrayOf("*/*"))
        }
    }

    // Leaving mid-operation would orphan a half-written file or a transaction in flight.
    BackHandler(enabled = uiState.isBusy) {}

    BackupScreenContent(uiState = uiState, onEvent = viewModel::onEvent, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = {
                    IconButton(onClick = { onEvent(UiEvent.OnBackClicked) }, enabled = !uiState.isBusy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.backup_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item { CreateSection(uiState = uiState, onEvent = onEvent) }
            item { RestoreSection(uiState = uiState, onEvent = onEvent) }
        }
    }

    if (uiState.showRestoreConfirmation) {
        RestoreConfirmationDialog(
            includesHistory = uiState.restoreHistory,
            onConfirm = { onEvent(UiEvent.OnRestoreConfirmed) },
            onDismiss = { onEvent(UiEvent.OnRestoreDismissed) },
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun CreateSection(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val creating = uiState.operation == Operation.CREATING
    TonalCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(stringResource(R.string.backup_create_title))
            Text(
                text = stringResource(R.string.backup_create_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            CheckboxRow(
                checked = uiState.includeHistory,
                enabled = !uiState.isBusy,
                label = stringResource(R.string.backup_include_history),
                supporting = historyHint(uiState.historyEstimate),
                onCheckedChange = { onEvent(UiEvent.OnIncludeHistoryChanged(it)) },
            )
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
            Text(
                text = stringResource(R.string.backup_password_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (creating) ProgressRow(label = stringResource(R.string.backup_creating), progress = uiState.progress)
            Button(
                onClick = { onEvent(UiEvent.OnCreateClicked) },
                enabled = uiState.canCreate,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.backup_create_action)) }
        }
    }
}

@Composable
private fun RestoreSection(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    TonalCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(stringResource(R.string.backup_restore_title))
            Text(
                text = stringResource(R.string.backup_restore_body),
                style = MaterialTheme.typography.bodyMedium,
            )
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

@Composable
private fun UnlockControls(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.backup_file_selected),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        PasswordField(
            value = uiState.restorePassword,
            label = stringResource(R.string.backup_password),
            enabled = !uiState.isBusy,
            error = null,
            onValueChange = { onEvent(UiEvent.OnRestorePasswordChanged(it)) },
        )
        if (uiState.operation == Operation.INSPECTING) ProgressRow(label = stringResource(R.string.backup_unlocking), progress = null)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onEvent(UiEvent.OnRestoreFileCleared) }, enabled = !uiState.isBusy) {
                Text(stringResource(R.string.backup_choose_other_file))
            }
            Button(onClick = { onEvent(UiEvent.OnUnlockClicked) }, enabled = uiState.canUnlock) {
                Text(stringResource(R.string.backup_unlock))
            }
        }
    }
}

@Composable
private fun PreviewControls(
    manifest: BackupManifest,
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        Text(
            text = stringResource(R.string.backup_restore_warning),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        if (uiState.operation == Operation.RESTORING) ProgressRow(label = stringResource(R.string.backup_restoring), progress = uiState.progress)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onEvent(UiEvent.OnRestoreFileCleared) }, enabled = !uiState.isBusy) {
                Text(stringResource(R.string.backup_choose_other_file))
            }
            Button(onClick = { onEvent(UiEvent.OnRestoreClicked) }, enabled = uiState.canRestore) {
                Text(stringResource(R.string.backup_restore_action))
            }
        }
    }
}

@Composable
private fun ManifestSummary(manifest: BackupManifest, modifier: Modifier = Modifier) {
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        manifest.createdAt,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR,
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.backup_preview_date, date), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(stringResource(R.string.backup_preview_version, manifest.appVersion), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.backup_preview_rules, manifest.count(BackupSection.RULES)), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.backup_preview_webhooks, manifest.count(BackupSection.WEBHOOKS)), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.backup_preview_apps, manifest.count(BackupSection.SELECTED_APPS)), style = MaterialTheme.typography.bodyMedium)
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
            style = MaterialTheme.typography.bodyMedium,
        )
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

@Composable
private fun CheckboxRow(
    checked: Boolean,
    enabled: Boolean,
    label: String,
    supporting: String?,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    label: String,
    enabled: Boolean,
    error: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun ProgressRow(label: String, progress: Float?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        if (progress == null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RestoreConfirmationDialog(
    includesHistory: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_restore_dialog_title)) },
        text = {
            Text(
                stringResource(
                    if (includesHistory) R.string.backup_restore_dialog_body_history else R.string.backup_restore_dialog_body,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.backup_restore_dialog_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_cancel)) } },
    )
}

private val PreviewManifest = BackupManifest(
    formatVersion = 1,
    appVersion = "1.0.0",
    dbSchemaVersion = 1,
    createdAt = 1_760_000_000_000L,
    includesHistory = true,
    counts = mapOf("rules" to 6, "webhooks" to 2, "selectedApps" to 9, "notifications" to 1200, "executions" to 800),
)

@Preview(showBackground = true)
@Composable
private fun BackupScreenCreatePreview() {
    NotificappTheme(dynamicColor = false) {
        BackupScreenContent(
            uiState = UiState(
                includeHistory = true,
                historyEstimate = BackupHistoryEstimate(1200, 800, 2000, 1_400_000),
                password = "hunter22!",
                confirmPassword = "hunter2",
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackupScreenCreatePreviewDark() {
    NotificappTheme(dynamicColor = false) {
        BackupScreenContent(
            uiState = UiState(historyEstimate = BackupHistoryEstimate(0, 0, 0, 0), operation = Operation.CREATING, progress = 0.4f),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BackupScreenRestorePreview() {
    NotificappTheme(dynamicColor = false) {
        BackupScreenContent(
            uiState = UiState(restoreFileUri = "content://x", preview = PreviewManifest, restoreHistory = true),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackupScreenRestorePreviewDark() {
    NotificappTheme(dynamicColor = false) {
        BackupScreenContent(
            uiState = UiState(
                restoreFileUri = "content://x",
                restorePassword = "wrong",
                restoreError = UiText.StringResource(R.string.backup_error_wrong_password),
            ),
            onEvent = {},
        )
    }
}
