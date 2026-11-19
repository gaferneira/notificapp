package dev.gaferneira.notificapp.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme

/**
 * A 48dp-minimum checkbox row. The whole row toggles (one accessibility node with `Role.Checkbox`), so
 * the checkbox itself carries no click handler. [label] is already localized by the caller; a disabled
 * row keeps its state but ignores taps (e.g. the last selected option of a group).
 */
@Composable
fun CheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CheckboxRowSamples() {
    Column {
        CheckboxRow(label = "Sum", checked = true, onCheckedChange = {})
        CheckboxRow(label = "Average", checked = false, onCheckedChange = {})
        CheckboxRow(label = "Count (last one, cannot be unchecked)", checked = true, onCheckedChange = {}, enabled = false)
    }
}

@Preview(showBackground = true)
@Composable
private fun CheckboxRowPreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) { CheckboxRowSamples() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun CheckboxRowLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true, dynamicColor = false) { CheckboxRowSamples() }
}
