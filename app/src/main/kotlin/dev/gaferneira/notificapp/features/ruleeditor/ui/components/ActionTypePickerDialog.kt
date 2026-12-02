package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.BetaBadge
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mapping.ActionTypeUi
import dev.gaferneira.notificapp.core.ui.mapping.availableActionTypes
import dev.gaferneira.notificapp.core.ui.mapping.ui
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.isBeta

/**
 * Dialog that lets the user pick which action type to add. Only the [availableTypes] (types not yet
 * configured on the rule) are shown, enforcing one action per type. Selecting a type reports it via
 * [onTypeSelected]; the caller then opens the type-scoped configuration sheet.
 */
@Composable
fun ActionTypePickerDialog(
    availableTypes: List<ActionType>,
    onTypeSelected: (ActionType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rule_editor_add_action), modifier = Modifier.semantics { heading() }) },
        text = {
            // Scrolls inside the dialog's bounded text slot so up to 8 rows never clip (landscape, large fonts).
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm),
            ) {
                availableTypes.forEach { type ->
                    ActionTypeRow(
                        meta = type.ui(),
                        onClick = { onTypeSelected(type) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.rule_editor_action_cancel))
            }
        },
    )
}

@Composable
private fun ActionTypeRow(
    meta: ActionTypeUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.radius.tile))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = tokens.sizes.minTouchTarget)
            .padding(vertical = tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        IconBadge(icon = meta.icon, iconTint = tokens.colorScheme.primary, iconSize = tokens.sizes.icon)
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                Text(
                    text = stringResource(meta.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.colors.textPrimary,
                )
                if (meta.type.isBeta) {
                    BetaBadge()
                }
            }
            Text(
                text = stringResource(meta.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ActionTypeRowsPreview(types: List<ActionType>) {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        // Preview the row list directly (AlertDialog can't render standalone in previews cleanly)
        Column(
            modifier = Modifier
                .background(tokens.colorScheme.surfaceContainerHigh)
                .padding(tokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            types.forEach { type -> ActionTypeRow(meta = type.ui(), onClick = {}) }
        }
    }
}

@Preview(showBackground = true, name = "ActionTypePickerDialog Light")
@Composable
private fun ActionTypePickerDialogPreview() {
    ActionTypeRowsPreview(availableActionTypes(configured = listOf(ActionType.SAVE_DATA)))
}

@Preview(showBackground = true, name = "ActionTypePickerDialog Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ActionTypePickerDialogPreviewDark() {
    ActionTypeRowsPreview(availableActionTypes(configured = listOf(ActionType.SAVE_DATA)))
}

@Preview(showBackground = true, name = "ActionTypePickerDialog Font 2x", fontScale = 2f, heightDp = 480)
@Composable
private fun ActionTypePickerDialogLargeFontPreview() {
    ActionTypeRowsPreview(availableActionTypes(configured = emptyList()).take(3))
}
