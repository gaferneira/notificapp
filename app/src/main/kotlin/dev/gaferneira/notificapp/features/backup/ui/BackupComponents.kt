package dev.gaferneira.notificapp.features.backup.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** A whole-row checkbox: label, optional supporting line, 48dp minimum height. */
@Composable
internal fun CheckboxRow(
    checked: Boolean,
    enabled: Boolean,
    label: String,
    supporting: String?,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.minTouchTarget)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tokens.colors.textPrimary)
            if (supporting != null) {
                Text(text = supporting, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
            }
        }
    }
}

@Composable
internal fun PasswordField(
    value: String,
    label: String,
    enabled: Boolean,
    error: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Plain single-line text field with a supporting line (or an error replacing it). */
@Composable
internal fun HintField(
    value: String,
    label: String,
    enabled: Boolean,
    supporting: String,
    error: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        isError = error != null,
        supportingText = { Text(error ?: supporting) },
        modifier = modifier.fillMaxWidth(),
    )
}

/** A caption over a progress bar: determinate when [progress] is known, indeterminate when null. */
@Composable
internal fun ProgressRow(label: String, progress: Float?, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = NotificappTheme.tokens.colors.textSecondary)
        if (progress == null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** A static caution: a warning glyph and one short paragraph, in the error color when [isError] (destructive consequence). */
@Composable
internal fun WarningNote(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    val tokens = NotificappTheme.tokens
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = if (isError) MaterialTheme.colorScheme.error else tokens.colors.warning,
            modifier = Modifier.size(tokens.sizes.iconSmall),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) MaterialTheme.colorScheme.error else tokens.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}
