package dev.gaferneira.notificapp.features.webhook.ui

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.domain.model.WebhookDeliveryStatus
import dev.gaferneira.notificapp.features.webhook.contract.WebhookListContract.UiEffect
import dev.gaferneira.notificapp.features.webhook.contract.WebhookListContract.UiEvent
import dev.gaferneira.notificapp.features.webhook.contract.WebhookListContract.UiState
import dev.gaferneira.notificapp.features.webhook.viewmodel.WebhookListViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

/**
 * Webhook List screen: view, edit, and delete user-defined webhooks.
 *
 * @param onBackClick Back navigation callback
 * @param modifier Modifier for the screen
 * @param viewModel ViewModel for state management
 */
@Composable
fun WebhookListScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WebhookListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is UiEffect.NavigateToEditor -> Unit // navigation handled via NavigationHandler
            is UiEffect.ShowError -> snackbarHostState.showSnackbar(effect.message)
            is UiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
        }
    }

    WebhookListScreenContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onBackClick = onBackClick,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebhookListScreenContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Webhooks") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onEvent(UiEvent.OnAddClicked) }) {
                Icon(Icons.Default.Add, contentDescription = "Add webhook")
            }
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.webhooks.isEmpty() -> EmptyState(modifier = Modifier.align(Alignment.Center))
                else -> WebhookList(
                    webhooks = uiState.webhooks,
                    queuedCounts = uiState.queuedCounts,
                    onRetry = { onEvent(UiEvent.OnRetryClicked(it)) },
                    onEdit = { onEvent(UiEvent.OnEditClicked(it)) },
                    onDelete = { onEvent(UiEvent.OnDeleteClicked(it)) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (uiState.pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { onEvent(UiEvent.OnDismissDeleteConfirmation) },
            title = { Text("Delete webhook?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { onEvent(UiEvent.OnConfirmDelete) }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(UiEvent.OnDismissDeleteConfirmation) }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun WebhookList(
    webhooks: ImmutableList<Webhook>,
    queuedCounts: ImmutableMap<String, Int>,
    onRetry: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = webhooks, key = { it.id }) { webhook ->
            WebhookListItem(
                webhook = webhook,
                queuedCount = queuedCounts[webhook.id] ?: 0,
                onRetry = { onRetry(webhook.id) },
                onClick = { onEdit(webhook.id) },
                onDelete = { onDelete(webhook.id) },
            )
        }
    }
}

@Composable
private fun WebhookListItem(
    webhook: Webhook,
    queuedCount: Int,
    onRetry: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = webhook.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = webhook.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (webhook.needsSetup) {
                    Text(
                        text = "Needs setup - imported without credentials, inactive until saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                DeliveryStatusRow(status = webhook.lastDeliveryStatus, lastDeliveryAt = webhook.lastDeliveryAt)
                if (queuedCount > 0) {
                    QueuedRow(count = queuedCount, webhookName = webhook.name, onRetry = onRetry)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete webhook",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/**
 * Tri-state last-delivery indicator (task 5.10): delivered/config-error/unreachable, each with a
 * relative timestamp. Renders nothing for [WebhookDeliveryStatus.UNKNOWN] - a webhook never
 * referenced by a `SEND_WEBHOOK` action has no delivery history to show.
 */
@Composable
private fun DeliveryStatusRow(
    status: WebhookDeliveryStatus,
    lastDeliveryAt: Long?,
    modifier: Modifier = Modifier,
) {
    if (status == WebhookDeliveryStatus.UNKNOWN) return

    val (icon, tint, label) = when (status) {
        WebhookDeliveryStatus.DELIVERED -> Triple(Icons.Default.CheckCircle, MaterialTheme.colorScheme.primary, "Delivered")
        WebhookDeliveryStatus.CONFIG_ERROR -> Triple(Icons.Default.Error, MaterialTheme.colorScheme.error, "Config error")
        WebhookDeliveryStatus.UNREACHABLE -> Triple(Icons.Default.WarningAmber, MaterialTheme.colorScheme.error, "Unreachable")
        WebhookDeliveryStatus.UNKNOWN -> error("Unreachable: guarded above")
    }

    Row(
        modifier = modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        val timestampSuffix = lastDeliveryAt?.let { " · ${it.toRelativeTimeString()}" }.orEmpty()
        Text(
            text = "$label$timestampSuffix",
            style = MaterialTheme.typography.bodySmall,
            color = tint,
        )
    }
}

/** "N queued" line with a Retry action, shown only while a webhook has unresolved deliveries. */
@Composable
private fun QueuedRow(
    count: Int,
    webhookName: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryDescription = if (count == 1) {
        "Retry 1 queued delivery for $webhookName"
    } else {
        "Retry $count queued deliveries for $webhookName"
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "$count queued",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.semantics { contentDescription = retryDescription },
        ) {
            Text("Retry")
        }
    }
}

/** Relative "x minutes/hours/days ago" rendering for a delivery timestamp. */
private fun Long.toRelativeTimeString(): String = DateUtils.getRelativeTimeSpanString(
    this,
    System.currentTimeMillis(),
    DateUtils.MINUTE_IN_MILLIS,
).toString()

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = "No webhooks yet",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tap + to add one",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true, device = "id:pixel_5")
@Composable
private fun WebhookListScreenPreview() {
    NotificappTheme {
        WebhookListScreenContent(
            uiState = UiState(
                webhooks = persistentListOf(
                    Webhook(name = "Home Assistant", url = "http://homeassistant.local:8123/api/webhook/abc"),
                ),
                isLoading = false,
            ),
            onEvent = {},
            onBackClick = {},
        )
    }
}

@Preview(showBackground = true, device = "id:pixel_5")
@Composable
private fun WebhookListScreenDeliveryStatusPreview() {
    NotificappTheme {
        WebhookListScreenContent(
            uiState = UiState(
                webhooks = persistentListOf(
                    Webhook(
                        name = "Home Assistant",
                        url = "http://homeassistant.local:8123/api/webhook/abc",
                        lastDeliveryStatus = WebhookDeliveryStatus.DELIVERED,
                        lastDeliveryAt = System.currentTimeMillis() - 5 * 60_000,
                    ),
                    Webhook(
                        name = "Slack",
                        url = "https://hooks.slack.com/services/xxx",
                        lastDeliveryStatus = WebhookDeliveryStatus.UNREACHABLE,
                        lastDeliveryAt = System.currentTimeMillis() - 60 * 60_000,
                    ),
                    Webhook(
                        name = "Broken endpoint",
                        url = "https://example.com/hook",
                        lastDeliveryStatus = WebhookDeliveryStatus.CONFIG_ERROR,
                        lastDeliveryAt = System.currentTimeMillis() - 24 * 60 * 60_000,
                    ),
                    Webhook(name = "Never used", url = "https://example.com/unused"),
                ),
                isLoading = false,
            ),
            onEvent = {},
            onBackClick = {},
        )
    }
}

@Preview(showBackground = true, device = "id:pixel_5", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WebhookListScreenEmptyPreviewDark() {
    NotificappTheme {
        WebhookListScreenContent(
            uiState = UiState(webhooks = persistentListOf(), isLoading = false),
            onEvent = {},
            onBackClick = {},
        )
    }
}

private val queuedPreviewWebhook = Webhook(
    id = "queued-preview",
    name = "Home Assistant",
    url = "http://homeassistant.local:8123/api/webhook/abc",
    lastDeliveryStatus = WebhookDeliveryStatus.UNREACHABLE,
    lastDeliveryAt = System.currentTimeMillis() - 5 * 60_000,
)

@Preview(showBackground = true, device = "id:pixel_5")
@Composable
private fun WebhookListScreenQueuedPreview() {
    NotificappTheme {
        WebhookListScreenContent(
            uiState = UiState(
                webhooks = persistentListOf(queuedPreviewWebhook, Webhook(name = "Slack", url = "https://hooks.slack.com/services/xxx")),
                isLoading = false,
                queuedCounts = persistentMapOf(queuedPreviewWebhook.id to 3),
            ),
            onEvent = {},
            onBackClick = {},
        )
    }
}

@Preview(showBackground = true, device = "id:pixel_5", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WebhookListScreenQueuedPreviewDark() {
    NotificappTheme {
        WebhookListScreenContent(
            uiState = UiState(
                webhooks = persistentListOf(queuedPreviewWebhook),
                isLoading = false,
                queuedCounts = persistentMapOf(queuedPreviewWebhook.id to 1),
            ),
            onEvent = {},
            onBackClick = {},
        )
    }
}
