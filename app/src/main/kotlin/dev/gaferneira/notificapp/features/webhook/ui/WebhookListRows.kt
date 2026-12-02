package dev.gaferneira.notificapp.features.webhook.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.StatusPill
import dev.gaferneira.notificapp.core.designsystem.component.StatusPillTone
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.domain.model.Webhook
import dev.gaferneira.notificapp.domain.model.WebhookDeliveryStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/** All saved webhooks in one grouped card; tapping a row edits it, the trailing button deletes it. */
@Composable
internal fun WebhookListCard(
    webhooks: ImmutableList<Webhook>,
    queuedCounts: ImmutableMap<String, Int>,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRetry: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedListCard(items = webhooks, modifier = modifier.testTag(WebhookTestTags.LIST)) { webhook ->
        WebhookRow(
            webhook = webhook,
            queuedCount = queuedCounts[webhook.id] ?: 0,
            onClick = { onEdit(webhook.id) },
            onDelete = { onDelete(webhook.id) },
            onRetry = { onRetry(webhook.id) },
        )
    }
}

@Composable
private fun WebhookRow(
    webhook: Webhook,
    queuedCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(WebhookTestTags.row(webhook.id))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = tokens.sizes.minTouchTarget)
            .padding(start = tokens.spacing.cardPadding, top = tokens.spacing.md, bottom = tokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        IconBadge(icon = Icons.Outlined.Language)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
        ) {
            Text(
                text = webhook.name,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = webhookHost(webhook.url),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (webhook.needsSetup) NeedsSetupNote()
            DeliveryStatusPill(status = webhook.lastDeliveryStatus, lastDeliveryAt = webhook.lastDeliveryAt)
            if (queuedCount > 0) QueuedRow(count = queuedCount, webhookName = webhook.name, onRetry = onRetry)
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag(WebhookTestTags.delete(webhook.id))) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.webhook_list_delete_cd, webhook.name),
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Imported without credentials: flagged until the user saves it from the editor. */
@Composable
private fun NeedsSetupNote(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        StatusPill(
            icon = Icons.Outlined.WarningAmber,
            text = stringResource(R.string.webhook_list_needs_setup),
            tone = StatusPillTone.Warning,
        )
        Text(
            text = stringResource(R.string.webhook_list_needs_setup_detail),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.colors.textSecondary,
        )
    }
}

/**
 * Tri-state last-delivery pill: delivered, config error or unreachable, each with a relative
 * timestamp. Renders nothing for [WebhookDeliveryStatus.UNKNOWN]: a webhook never used by a
 * `SEND_WEBHOOK` action has no delivery history to show.
 */
@Composable
internal fun DeliveryStatusPill(
    status: WebhookDeliveryStatus,
    lastDeliveryAt: Long?,
    modifier: Modifier = Modifier,
) {
    val (icon, tone, labelRes) = when (status) {
        WebhookDeliveryStatus.DELIVERED ->
            Triple(Icons.Outlined.CheckCircle, StatusPillTone.Positive, R.string.webhook_delivery_delivered)
        WebhookDeliveryStatus.CONFIG_ERROR ->
            Triple(Icons.Outlined.ErrorOutline, StatusPillTone.Error, R.string.webhook_delivery_config_error)
        WebhookDeliveryStatus.UNREACHABLE ->
            Triple(Icons.Outlined.WarningAmber, StatusPillTone.Error, R.string.webhook_delivery_unreachable)
        WebhookDeliveryStatus.UNKNOWN -> return
    }
    val label = stringResource(labelRes)
    val text = if (lastDeliveryAt != null) {
        stringResource(R.string.webhook_delivery_with_time, label, lastDeliveryAt.toRelativeTimeString())
    } else {
        label
    }
    StatusPill(icon = icon, text = text, tone = tone, modifier = modifier)
}

/** "N queued" line with a Retry action, shown only while a webhook has unresolved deliveries. */
@Composable
private fun QueuedRow(
    count: Int,
    webhookName: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryDescription = pluralStringResource(R.plurals.webhook_list_retry_cd, count, count, webhookName)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.webhook_list_queued, count),
            style = MaterialTheme.typography.bodySmall,
            color = NotificappTheme.tokens.colors.textSecondary,
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.semantics { contentDescription = retryDescription },
        ) {
            Text(stringResource(R.string.webhook_list_retry))
        }
    }
}
