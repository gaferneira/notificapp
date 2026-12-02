package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Confirms the bulk delete; the copy says "all data" when no filter is active, else counts the matching records.
 * [deletesUnmatchedFields] adds a note that whole records go, including fields the filter did not match.
 */
@Composable
internal fun BulkDeleteConfirmDialog(
    count: Int,
    isFiltered: Boolean,
    deletesUnmatchedFields: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(if (isFiltered) R.string.data_delete_filtered_title else R.string.data_delete_all_title)
    val message = when {
        count == 0 && isFiltered -> stringResource(R.string.data_delete_none_filtered)
        count == 0 -> stringResource(R.string.data_delete_none_all)
        isFiltered -> pluralStringResource(R.plurals.data_delete_filtered_message, count, count)
        else -> pluralStringResource(R.plurals.data_delete_all_message, count, count)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
                Text(message)
                if (deletesUnmatchedFields && count > 0) {
                    Text(
                        text = stringResource(R.string.data_delete_whole_records_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(if (count == 0) R.string.data_delete_ok else R.string.data_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.data_delete_cancel))
            }
        },
    )
}
