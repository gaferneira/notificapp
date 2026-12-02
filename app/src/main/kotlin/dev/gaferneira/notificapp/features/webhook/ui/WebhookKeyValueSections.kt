package dev.gaferneira.notificapp.features.webhook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.features.webhook.contract.WebhookEditorContract.UiEvent
import dev.gaferneira.notificapp.features.webhook.contract.WebhookEditorContract.UiState

/** "Query parameters": key/value rows appended to the request URL. */
@Composable
internal fun QueryParamsSection(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    KeyValueSection(
        title = stringResource(R.string.webhook_editor_query_title),
        subtitle = stringResource(R.string.webhook_editor_query_subtitle),
        addLabel = stringResource(R.string.webhook_editor_query_add),
        removeDescription = stringResource(R.string.webhook_editor_query_remove_cd),
        rows = uiState.queryParamRows,
        onKeyChanged = { index, key -> onEvent(UiEvent.OnQueryParamRowKeyChanged(index, key)) },
        onValueChanged = { index, value -> onEvent(UiEvent.OnQueryParamRowValueChanged(index, value)) },
        onRemove = { onEvent(UiEvent.OnRemoveQueryParamRow(it)) },
        onAdd = { onEvent(UiEvent.OnAddQueryParamRow) },
        modifier = modifier,
    )
}

/** "Custom headers": key/value rows sent with every request. */
@Composable
internal fun HeadersSection(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    KeyValueSection(
        title = stringResource(R.string.webhook_editor_headers_title),
        subtitle = stringResource(R.string.webhook_editor_headers_subtitle),
        addLabel = stringResource(R.string.webhook_editor_headers_add),
        removeDescription = stringResource(R.string.webhook_editor_headers_remove_cd),
        rows = uiState.headerRows,
        onKeyChanged = { index, key -> onEvent(UiEvent.OnHeaderRowKeyChanged(index, key)) },
        onValueChanged = { index, value -> onEvent(UiEvent.OnHeaderRowValueChanged(index, value)) },
        onRemove = { onEvent(UiEvent.OnRemoveHeaderRow(it)) },
        onAdd = { onEvent(UiEvent.OnAddHeaderRow) },
        modifier = modifier,
    )
}

@Composable
private fun KeyValueSection(
    title: String,
    subtitle: String,
    addLabel: String,
    removeDescription: String,
    rows: List<Pair<String, String>>,
    onKeyChanged: (Int, String) -> Unit,
    onValueChanged: (Int, String) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NotificappTheme.tokens.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.headerGap)) {
        SectionHeader(title = title, subtitle = subtitle)
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                rows.forEachIndexed { index, (key, value) ->
                    KeyValueRow(
                        key = key,
                        value = value,
                        removeDescription = removeDescription,
                        onKeyChanged = { onKeyChanged(index, it) },
                        onValueChanged = { onValueChanged(index, it) },
                        onRemove = { onRemove(index) },
                    )
                }
                TextButton(onClick = onAdd) {
                    Icon(imageVector = Icons.Outlined.Add, contentDescription = null)
                    Text(text = addLabel, modifier = Modifier.padding(start = spacing.xs))
                }
            }
        }
    }
}

@Composable
private fun KeyValueRow(
    key: String,
    value: String,
    removeDescription: String,
    onKeyChanged: (String) -> Unit,
    onValueChanged: (String) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm),
    ) {
        WebhookField(
            value = key,
            onValueChange = onKeyChanged,
            label = stringResource(R.string.webhook_editor_key),
            modifier = Modifier.weight(1f),
        )
        WebhookField(
            value = value,
            onValueChange = onValueChanged,
            label = stringResource(R.string.webhook_editor_value),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemove) {
            Icon(imageVector = Icons.Outlined.DeleteOutline, contentDescription = removeDescription)
        }
    }
}
