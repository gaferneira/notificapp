@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.CheckboxRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotCheckboxRow() = CheckboxRowPreview()

@Composable
private fun CheckboxRowSamples() {
    Column {
        CheckboxRow(label = "Sum", checked = true, onCheckedChange = {})
        CheckboxRow(label = "Average", checked = false, onCheckedChange = {})
        CheckboxRow(label = "Count (last one, cannot be unchecked)", checked = true, onCheckedChange = {}, enabled = false)
    }
}

@Composable
private fun CheckboxRowPreview() {
    NotificappTheme(darkTheme = false) { CheckboxRowSamples() }
}

@Composable
private fun CheckboxRowLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) { CheckboxRowSamples() }
}
