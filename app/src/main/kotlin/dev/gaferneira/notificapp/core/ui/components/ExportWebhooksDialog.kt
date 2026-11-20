package dev.gaferneira.notificapp.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.rulesharing.ExportedWebhook
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme

/**
 * Confirmation shown before exporting rules whose file includes [webhooks]: URLs travel as-is (they can
 * embed tokens), auth and header values never do. [onConfirm] continues the export, [onDismiss] aborts it.
 */
@Composable
fun ExportWebhooksDialog(
    webhooks: List<ExportedWebhook>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_webhooks_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.export_webhooks_intro), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                webhooks.forEach { webhook ->
                    Text(webhook.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = webhook.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    text = stringResource(R.string.export_webhooks_url_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.export_webhooks_secrets_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.export_webhooks_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.export_webhooks_cancel)) }
        },
    )
}

private val previewWebhooks = listOf(
    ExportedWebhook("Discord alerts", "https://discord.com/api/webhooks/123/abc"),
    ExportedWebhook("Home server", "http://192.168.1.10:8080/hook"),
)

@Preview(showBackground = true)
@Composable
private fun ExportWebhooksDialogPreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) {
        ExportWebhooksDialog(webhooks = previewWebhooks, onConfirm = {}, onDismiss = {})
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ExportWebhooksDialogPreviewDark() {
    NotificappTheme(darkTheme = true, dynamicColor = false) {
        ExportWebhooksDialog(webhooks = previewWebhooks, onConfirm = {}, onDismiss = {})
    }
}
