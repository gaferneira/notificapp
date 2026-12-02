package dev.gaferneira.notificapp.features.webhook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import dev.gaferneira.notificapp.features.webhook.contract.WebhookEditorContract.AuthTypeUi
import dev.gaferneira.notificapp.features.webhook.contract.WebhookEditorContract.UiEvent
import dev.gaferneira.notificapp.features.webhook.contract.WebhookEditorContract.UiState

/** "Authentication": auth type picker plus, when one is chosen, its header name and a masked value. */
@Composable
internal fun AuthSection(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = NotificappTheme.tokens.spacing
    var isSheetVisible by remember { mutableStateOf(false) }
    var isValueVisible by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.headerGap)) {
        SectionHeader(
            title = stringResource(R.string.webhook_editor_auth_title),
            subtitle = stringResource(R.string.webhook_editor_auth_subtitle),
        )
        NotificappCard {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                WebhookSelectorRow(
                    label = stringResource(R.string.webhook_editor_auth_type),
                    value = stringResource(uiState.authType.labelRes()),
                    onClick = { isSheetVisible = true },
                )
                if (uiState.authType == AuthTypeUi.API_KEY_HEADER) {
                    WebhookField(
                        value = uiState.authHeaderName,
                        onValueChange = { onEvent(UiEvent.OnAuthHeaderNameChanged(it)) },
                        label = stringResource(R.string.webhook_editor_auth_header_name),
                    )
                }
                if (uiState.authType != AuthTypeUi.NONE) {
                    AuthValueField(
                        value = uiState.authValue,
                        isVisible = isValueVisible,
                        onValueChange = { onEvent(UiEvent.OnAuthValueChanged(it)) },
                        onToggleVisible = { isValueVisible = !isValueVisible },
                    )
                }
            }
        }
    }

    if (isSheetVisible) {
        WebhookChoiceSheet(
            title = stringResource(R.string.webhook_editor_auth_type),
            options = AuthTypeUi.entries,
            selected = uiState.authType,
            optionLabel = { stringResource(it.labelRes()) },
            optionIcon = { it.icon() },
            onSelect = {
                onEvent(UiEvent.OnAuthTypeChanged(it))
                isSheetVisible = false
            },
            onDismiss = { isSheetVisible = false },
        )
    }
}

/** The secret: masked unless the user explicitly reveals it. */
@Composable
private fun AuthValueField(
    value: String,
    isVisible: Boolean,
    onValueChange: (String) -> Unit,
    onToggleVisible: () -> Unit,
) {
    WebhookField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.webhook_editor_auth_value),
        keyboardType = KeyboardType.Password,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = stringResource(
                        if (isVisible) R.string.webhook_editor_auth_hide_cd else R.string.webhook_editor_auth_show_cd,
                    ),
                )
            }
        },
    )
}

private fun AuthTypeUi.labelRes(): Int = when (this) {
    AuthTypeUi.NONE -> R.string.webhook_editor_auth_none
    AuthTypeUi.API_KEY_HEADER -> R.string.webhook_editor_auth_api_key
    AuthTypeUi.BEARER_TOKEN -> R.string.webhook_editor_auth_bearer
}

private fun AuthTypeUi.icon(): ImageVector = when (this) {
    AuthTypeUi.NONE -> Icons.Outlined.LockOpen
    AuthTypeUi.API_KEY_HEADER -> Icons.Outlined.VpnKey
    AuthTypeUi.BEARER_TOKEN -> Icons.Outlined.Lock
}
