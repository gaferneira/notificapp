package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.RuleField
import kotlinx.collections.immutable.ImmutableList

/**
 * Template editor shared by the action sheets whose config is a `{{token}}` template (Read aloud,
 * Copy to clipboard, Send reply): an "Insert field" chip row that inserts the chosen token at the
 * cursor of the multi-line text field below it.
 */
@Composable
fun TemplateTextEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    ruleFields: ImmutableList<RuleField>,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = stringResource(R.string.rule_editor_insert_field),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.colors.textSecondary,
            )
            TemplateFieldChipRow(
                ruleFields = ruleFields,
                onTokenSelected = { token ->
                    val insertion = "{{$token}}"
                    val selection = value.selection
                    onValueChange(
                        TextFieldValue(
                            text = value.text.replaceRange(selection.start, selection.end, insertion),
                            selection = TextRange(selection.start + insertion.length),
                        ),
                    )
                },
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
    }
}
