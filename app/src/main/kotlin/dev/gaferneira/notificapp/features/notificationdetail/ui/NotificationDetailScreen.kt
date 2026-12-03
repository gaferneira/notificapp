package dev.gaferneira.notificapp.features.notificationdetail.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.domain.model.ExtractionPreview
import dev.gaferneira.notificapp.domain.model.FieldChange
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.LoadStatus
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.Message
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.UiEffect
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.UiEvent
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.UiState
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.NotificationDetailSkeleton
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.NotificationGoneState
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.NotificationHeader
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.NotificationLoadErrorState
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.OutcomeSummaryCard
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.RulesNotRunSection
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.RulesRanSection
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.SavedDataSection
import dev.gaferneira.notificapp.features.notificationdetail.ui.components.TestRulesPreviewSheet
import dev.gaferneira.notificapp.features.notificationdetail.viewmodel.NotificationDetailViewModel

@Composable
fun NotificationDetailScreen(
    modifier: Modifier = Modifier,
    notificationId: String,
    viewModel: NotificationDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(notificationId) {
        viewModel.setNotificationId(notificationId)
    }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is UiEffect.NavigateBack -> viewModel.onEvent(UiEvent.OnBackClicked)
            is UiEffect.OpenApp -> if (!launchApp(context, effect.packageName)) {
                snackbarHostState.showSnackbar(resources.getString(R.string.notification_detail_message_open_app_failed))
            }
            is UiEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message.textRes()))
            is UiEffect.MonitoringChanged -> {
                val message = resources.getString(
                    if (effect.started) R.string.notification_detail_monitoring_started else R.string.notification_detail_monitoring_stopped,
                    effect.appName,
                )
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = resources.getString(R.string.notification_detail_monitoring_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.onEvent(UiEvent.OnUndoMonitoringClicked)
            }
        }
    }

    val packageName = uiState.sourcePackageName
    val isAppLaunchable = remember(packageName) {
        packageName != null && context.packageManager.getLaunchIntentForPackage(packageName) != null
    }

    NotificationDetailScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        isAppLaunchable = isAppLaunchable,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

@StringRes
private fun Message.textRes(): Int = when (this) {
    Message.EXTRACTED_DATA_UPDATED -> R.string.notification_detail_message_updated
    Message.UPDATE_FAILED -> R.string.notification_detail_message_update_failed
    Message.DELETE_FAILED -> R.string.notification_detail_message_delete_failed
    Message.MONITORING_CHANGE_FAILED -> R.string.notification_detail_message_monitoring_failed
}

/** Starts the app's launcher activity; `false` when it can no longer be launched. */
private fun launchApp(context: Context, packageName: String): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    } ?: return false
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotificationDetailScreenContent(
    uiState: UiState,
    snackbarHostState: SnackbarHostState,
    isAppLaunchable: Boolean,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showStopMonitoringDialog by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopBar(
                uiState = uiState,
                isAppLaunchable = isAppLaunchable,
                onEvent = onEvent,
                onStopMonitoring = { showStopMonitoringDialog = true },
                onDelete = { showDeleteDialog = true },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            NotificationDetailBody(uiState = uiState, onEvent = onEvent)
        }
    }

    if (showStopMonitoringDialog) {
        StopMonitoringDialog(
            appName = uiState.notification?.appName.orEmpty(),
            onConfirm = {
                showStopMonitoringDialog = false
                onEvent(UiEvent.OnStopMonitoringConfirmed)
            },
            onDismiss = { showStopMonitoringDialog = false },
        )
    }
    if (showDeleteDialog) {
        DeleteConfirmDialog(
            onConfirm = {
                showDeleteDialog = false
                onEvent(UiEvent.OnDeleteNotificationClicked)
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTopBar(
    uiState: UiState,
    isAppLaunchable: Boolean,
    onEvent: (UiEvent) -> Unit,
    onStopMonitoring: () -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.notification_detail_title)) },
        navigationIcon = {
            IconButton(onClick = { onEvent(UiEvent.OnBackClicked) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
        },
        actions = {
            if (uiState.loadStatus == LoadStatus.LOADED) {
                OverflowMenu(
                    isAppLaunchable = isAppLaunchable,
                    isRerunning = uiState.isPreviewLoading,
                    canRerun = !uiState.isPreviewLoading && !uiState.isApplyingUpdate,
                    onOpenApp = { onEvent(UiEvent.OnOpenSourceAppClicked) },
                    onRerun = { onEvent(UiEvent.OnTestRulesClicked) },
                    showCreateRule = uiState.executions.isNotEmpty(),
                    onCreateRule = { onEvent(UiEvent.OnCreateRuleClicked) },
                    isAppMonitored = uiState.isAppMonitored,
                    appName = uiState.notification?.appName.orEmpty(),
                    onToggleMonitoring = {
                        if (uiState.isAppMonitored == true) onStopMonitoring() else onEvent(UiEvent.OnStartMonitoringClicked)
                    },
                    onDelete = onDelete,
                )
            }
        },
    )
}

@Composable
private fun BoxScope.NotificationDetailBody(uiState: UiState, onEvent: (UiEvent) -> Unit) {
    when (uiState.loadStatus) {
        LoadStatus.LOADING -> NotificationDetailSkeleton(Modifier.fillMaxSize())
        LoadStatus.LOADED -> NotificationDetailContent(
            uiState = uiState,
            onEvent = onEvent,
            modifier = Modifier.fillMaxSize(),
        )
        LoadStatus.NOT_FOUND, LoadStatus.DELETED -> NotificationGoneState(onGoBack = { onEvent(UiEvent.OnBackClicked) })
        LoadStatus.ERROR -> NotificationLoadErrorState(onRetry = { onEvent(UiEvent.OnRetryClicked) })
    }
}

@Suppress("LongParameterList") // one callback per menu entry
@Composable
private fun OverflowMenu(
    isAppLaunchable: Boolean,
    isRerunning: Boolean,
    canRerun: Boolean,
    showCreateRule: Boolean,
    onOpenApp: () -> Unit,
    onRerun: () -> Unit,
    onCreateRule: () -> Unit,
    isAppMonitored: Boolean?,
    appName: String,
    onToggleMonitoring: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    fun item(action: () -> Unit): () -> Unit = {
        expanded = false
        action()
    }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.notification_detail_more_options_cd),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (isAppLaunchable) {
                DropdownMenuItem(text = { Text(stringResource(R.string.notification_detail_menu_open_app)) }, onClick = item(onOpenApp))
            }
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (isRerunning) R.string.notification_detail_testing_rules else R.string.notification_detail_test_rules))
                },
                enabled = canRerun,
                onClick = item(onRerun),
            )
            if (showCreateRule) {
                DropdownMenuItem(text = { Text(stringResource(R.string.notification_detail_create_rule)) }, onClick = item(onCreateRule))
            }
            if (isAppMonitored != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (isAppMonitored) R.string.notification_detail_menu_stop_monitoring else R.string.notification_detail_menu_start_monitoring,
                                appName,
                            ),
                        )
                    },
                    onClick = item(onToggleMonitoring),
                )
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.notification_detail_menu_delete)) }, onClick = item(onDelete))
        }
    }
}

@Composable
private fun StopMonitoringDialog(appName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notification_detail_stop_monitoring_title, appName)) },
        text = { Text(stringResource(R.string.notification_detail_stop_monitoring_message, appName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.notification_detail_stop_monitoring_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notification_detail_cancel)) }
        },
    )
}

@Composable
private fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notification_detail_delete_title)) },
        text = { Text(stringResource(R.string.notification_detail_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.notification_detail_delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notification_detail_cancel)) }
        },
    )
}

@Composable
private fun NotificationDetailContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notification = uiState.notification ?: return
    val tokens = NotificappTheme.tokens
    var showUpdateConfirm by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
    ) {
        item(key = "outcome") {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap)) {
                NotificationHeader(notification = notification, redactedByRule = uiState.redactedByRule)
                OutcomeSummaryCard(
                    outcome = uiState.outcome,
                    onCreateRule = if (uiState.executions.isEmpty()) ({ onEvent(UiEvent.OnCreateRuleClicked) }) else null,
                )
            }
        }
        if (uiState.outcome.savedData.isNotEmpty()) {
            item(key = "saved-data") { SavedDataSection(fields = uiState.outcome.savedData, onOpenData = { onEvent(UiEvent.OnOpenSavedDataClicked(it)) }) }
        }
        if (uiState.executions.isNotEmpty()) {
            item(key = "ran") {
                RulesRanSection(executions = uiState.executions, onOpenTrace = { onEvent(UiEvent.OnOpenRuleTraceClicked(it)) })
            }
        }
        item(key = "not-run") {
            RulesNotRunSection(
                status = uiState.notRunStatus,
                rules = uiState.rulesNotRun,
                otherRules = uiState.otherRulesNotRun,
                appName = notification.appName,
                anyRuleRan = uiState.executions.isNotEmpty(),
                onOpenTrace = { onEvent(UiEvent.OnOpenRuleTraceClicked(it)) },
                onRetry = { onEvent(UiEvent.OnRetryNotRunClicked) },
            )
        }
    }

    DetailSheets(uiState = uiState, onEvent = onEvent, onApply = { showUpdateConfirm = true })

    val preview = uiState.preview
    if (showUpdateConfirm && preview != null) {
        UpdateConfirmDialog(
            changedFields = preview.changedFieldCount(),
            onConfirm = {
                showUpdateConfirm = false
                onEvent(UiEvent.OnUpdateExtractedDataClicked)
            },
            onDismiss = { showUpdateConfirm = false },
        )
    }
}

/** The bottom sheet of the screen: the "test current rules" preview. */
@Composable
private fun DetailSheets(uiState: UiState, onEvent: (UiEvent) -> Unit, onApply: () -> Unit) {
    if (uiState.preview != null || uiState.previewFailure != null) {
        TestRulesPreviewSheet(
            preview = uiState.preview,
            failure = uiState.previewFailure,
            canApply = uiState.canApplyPreview,
            isApplying = uiState.isApplyingUpdate,
            onApply = onApply,
            onRetry = { onEvent(UiEvent.OnTestRulesClicked) },
            onDismiss = { onEvent(UiEvent.OnDismissPreview) },
        )
    }
}

private fun ExtractionPreview.changedFieldCount(): Int = matches
    .filter { it.update != null }
    .sumOf { match -> match.fieldDiffs.count { it.change != FieldChange.UNCHANGED } }

@Composable
private fun UpdateConfirmDialog(changedFields: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notification_detail_update_title)) },
        text = { Text(pluralStringResource(R.plurals.notification_detail_update_message, changedFields, changedFields)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.notification_detail_update_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notification_detail_cancel)) }
        },
    )
}
