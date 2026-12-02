@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.ChoiceOption
import dev.gaferneira.notificapp.core.designsystem.component.FilterSectionTitle
import dev.gaferneira.notificapp.core.designsystem.component.FilterSheetFooter
import dev.gaferneira.notificapp.core.designsystem.component.SegmentedChoiceGroup
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotFilterSheetParts() = FilterSheetPartsPreview()

private val previewOptions = listOf(
    ChoiceOption("all", "All"),
    ChoiceOption("processed", "Processed"),
    ChoiceOption("unprocessed", "Unprocessed"),
)

@Composable
private fun FilterSheetPartsPreview() {
    NotificappTheme {
        Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterSectionTitle("Status")
            SegmentedChoiceGroup(options = previewOptions, selected = "all", onSelect = {})
            FilterSheetFooter(clearEnabled = true, onClearAll = {}, applyLabel = "Show 12 items", onApply = {})
        }
    }
}

@Composable
private fun FilterSheetPartsLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true) {
        Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterSectionTitle("Status")
            SegmentedChoiceGroup(options = previewOptions, selected = "processed", onSelect = {})
            FilterSheetFooter(clearEnabled = false, onClearAll = {}, applyLabel = "Show 12 items", onApply = {})
        }
    }
}
