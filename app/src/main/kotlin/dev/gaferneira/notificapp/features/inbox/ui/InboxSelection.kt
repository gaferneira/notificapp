package dev.gaferneira.notificapp.features.inbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.features.inbox.contract.InboxConfirmation
import dev.gaferneira.notificapp.features.inbox.contract.InboxEvent
import dev.gaferneira.notificapp.features.inbox.contract.InboxUiState
import dev.gaferneira.notificapp.features.inbox.contract.NotificationItem

/**
 * Contextual top bar of multi-select: close | "N selected" | select all, delete, overflow. The overflow's
 * app actions need every selected notification to come from one app, and stay disabled otherwise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InboxSelectionTopBar(
    uiState: InboxUiState,
    loadedNotifications: () -> List<NotificationItem>,
    onEvent: (InboxEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = uiState.selection.size
    val app = uiState.singleSelectedApp
    var showMenu by remember { mutableStateOf(false) }
    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = { onEvent(InboxEvent.OnSelectionCleared) }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.inbox_selection_exit_cd))
            }
        },
        title = {
            Text(
                text = pluralStringResource(R.plurals.inbox_selection_count, count, count),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        actions = {
            IconButton(onClick = { onEvent(InboxEvent.OnSelectAllClicked(loadedNotifications())) }) {
                Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.inbox_selection_select_all_cd))
            }
            IconButton(onClick = { onEvent(InboxEvent.OnDeleteSelectedClicked) }) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.inbox_selection_delete_cd))
            }
            IconButton(onClick = { showMenu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.inbox_selection_more_cd))
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.inbox_selection_show_only_app)) },
                    leadingIcon = { Icon(Icons.Outlined.FilterAlt, contentDescription = null) },
                    enabled = app != null,
                    onClick = {
                        showMenu = false
                        onEvent(InboxEvent.OnShowOnlySelectedAppClicked)
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (app != null) {
                                stringResource(R.string.notification_detail_menu_stop_monitoring, app.appName)
                            } else {
                                stringResource(R.string.inbox_selection_stop_monitoring_generic)
                            },
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.NotificationsOff, contentDescription = null) },
                    enabled = app != null,
                    onClick = {
                        showMenu = false
                        onEvent(InboxEvent.OnStopMonitoringClicked)
                    },
                )
            }
        },
    )
}

/** Back leaves multi-select; the delete and stop-monitoring actions ask for confirmation first. */
@Composable
internal fun InboxSelectionDialogs(
    uiState: InboxUiState,
    onEvent: (InboxEvent) -> Unit,
) {
    BackHandler(enabled = uiState.isSelecting) { onEvent(InboxEvent.OnSelectionCleared) }
    val dismiss = { onEvent(InboxEvent.OnConfirmationDismissed) }
    val accept = { onEvent(InboxEvent.OnConfirmationAccepted) }
    when (val pending = uiState.pendingConfirmation) {
        null -> Unit
        InboxConfirmation.DeleteSelected -> {
            val count = uiState.selection.size
            AlertDialog(
                onDismissRequest = dismiss,
                title = { Text(pluralStringResource(R.plurals.inbox_bulk_delete_title, count, count)) },
                text = { Text(stringResource(R.string.inbox_bulk_delete_message)) },
                confirmButton = {
                    TextButton(onClick = accept) {
                        Text(stringResource(R.string.inbox_bulk_delete_confirm), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.inbox_bulk_delete_cancel)) } },
            )
        }
        is InboxConfirmation.StopMonitoring -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.notification_detail_stop_monitoring_title, pending.app.appName)) },
            text = { Text(stringResource(R.string.notification_detail_stop_monitoring_message, pending.app.appName)) },
            confirmButton = { TextButton(onClick = accept) { Text(stringResource(R.string.notification_detail_stop_monitoring_confirm)) } },
            dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.notification_detail_cancel)) } },
        )
    }
}

/** The list's view of multi-select: what is selected and how taps, long presses and run toggles reach the ViewModel. */
internal fun InboxUiState.toSelectionActions(onEvent: (InboxEvent) -> Unit) = InboxSelectionActions(
    selectedIds = selection.keys,
    isSelecting = isSelecting,
    onClick = { onEvent(InboxEvent.OnNotificationClick(it)) },
    onLongClick = { onEvent(InboxEvent.OnNotificationLongClick(it)) },
    onRunSelectionToggled = { onEvent(InboxEvent.OnRunSelectionToggled(it)) },
)
