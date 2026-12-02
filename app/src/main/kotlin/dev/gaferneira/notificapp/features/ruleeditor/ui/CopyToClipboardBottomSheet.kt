package dev.gaferneira.notificapp.features.ruleeditor.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.SheetAction
import dev.gaferneira.notificapp.core.designsystem.component.SheetScaffold
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mapping.ui
import dev.gaferneira.notificapp.domain.model.ActionType
import dev.gaferneira.notificapp.domain.model.RuleAction
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.domain.model.getCopyToClipboardTemplate
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.ActionConfigSheet
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.TemplateTextEditor
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.confirmLabelFor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.util.UUID

/**
 * Type-scoped sheet for the Copy to clipboard action. Owns its own template text state (mirroring
 * [FlashBottomSheet]'s self-contained shape - no dedicated ViewModel/Contract, since there's no
 * webhook-picker-style external state to load); on confirm it builds a `COPY_TO_CLIPBOARD` [RuleAction]
 * and hands it back. Uses [TemplateTextEditor] so the `{{token}}` placeholder syntax is identical
 * to `SEND_WEBHOOK`'s TEMPLATE mode.
 *
 * @param initial The action being edited, or null when adding a new one
 * @param ruleFields The rule's currently-defined extraction fields, for the insert-field chips
 */
@Composable
fun CopyToClipboardBottomSheet(
    initial: RuleAction?,
    ruleFields: ImmutableList<RuleField>,
    onSave: (RuleAction) -> Unit,
    onDismiss: () -> Unit,
) {
    var fieldValue by remember {
        val text = initial?.getCopyToClipboardTemplate().orEmpty()
        mutableStateOf(TextFieldValue(text = text, selection = TextRange(text.length)))
    }

    ActionConfigSheet(
        title = stringResource(R.string.action_type_copy_to_clipboard_label),
        description = stringResource(ActionType.COPY_TO_CLIPBOARD.ui().descriptionRes),
        confirmLabel = confirmLabelFor(isEdit = initial != null),
        onConfirm = if (fieldValue.text.isNotBlank()) {
            {
                onSave(
                    RuleAction.createCopyToClipboard(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        template = fieldValue.text,
                        isEnabled = initial?.isEnabled ?: true,
                    ),
                )
            }
        } else {
            null
        },
        onDismiss = onDismiss,
    ) {
        TemplateTextEditor(
            value = fieldValue,
            onValueChange = { fieldValue = it },
            ruleFields = ruleFields,
            label = stringResource(R.string.copy_to_clipboard_text),
            placeholder = stringResource(R.string.copy_to_clipboard_hint),
        )
    }
}

@Composable
private fun CopyToClipboardBottomSheetPreviewContent() {
    NotificappTheme {
        SheetScaffold(
            title = stringResource(R.string.action_type_copy_to_clipboard_label),
            subtitle = stringResource(ActionType.COPY_TO_CLIPBOARD.ui().descriptionRes),
            primaryAction = SheetAction(label = confirmLabelFor(isEdit = false), onClick = {}),
            secondaryAction = SheetAction(label = stringResource(R.string.rule_editor_action_cancel), onClick = {}),
            modifier = Modifier.background(NotificappTheme.tokens.colorScheme.surfaceContainerLow),
        ) {
            TemplateTextEditor(
                value = TextFieldValue("Code: {{field.1}}"),
                onValueChange = {},
                ruleFields = persistentListOf(
                    RuleField(id = "1", name = "Code", method = ExtractionMethod.RegexPattern("\\d{6}")),
                    RuleField(id = "2", name = "Sender", method = ExtractionMethod.LineExtraction(10)),
                ),
                label = stringResource(R.string.copy_to_clipboard_text),
                placeholder = stringResource(R.string.copy_to_clipboard_hint),
            )
        }
    }
}

@Preview(showBackground = true, name = "Copy to clipboard sheet")
@Preview(showBackground = true, name = "Copy to clipboard sheet - Font 2x", fontScale = 2f)
@Preview(showBackground = true, name = "Copy to clipboard sheet - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CopyToClipboardBottomSheetPreview() = CopyToClipboardBottomSheetPreviewContent()
