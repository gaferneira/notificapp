package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** One preset of a [ChipSelector]; [label] is already localized. */
data class ChipOption<T>(val value: T, val label: String)

/** The optional "Custom" chip of a [ChipSelector]: selected while the value is none of the presets. */
data class CustomChip(val label: String, val selected: Boolean, val onClick: () -> Unit)

/**
 * A labelled single-choice row of [QuickFilterChip]s (cooldown, throttle window, snooze duration).
 * [label] is a heading above the chips, [supportingText] an optional explanation below. When the
 * current value is not a preset, pass a [custom] chip that opens the caller's own custom input.
 * The chips are one radio group, so screen readers announce position and state.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipSelector(
    label: String,
    options: List<ChipOption<T>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    custom: CustomChip? = null,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = tokens.colors.textSecondary,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            options.forEach { option ->
                QuickFilterChip(
                    label = option.label,
                    selected = option.value == selected && custom?.selected != true,
                    onClick = { onSelect(option.value) },
                    role = Role.RadioButton,
                )
            }
            if (custom != null) {
                QuickFilterChip(
                    label = custom.label,
                    selected = custom.selected,
                    onClick = custom.onClick,
                    role = Role.RadioButton,
                )
            }
        }
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textMuted,
            )
        }
    }
}

private val previewOptions = listOf(
    ChipOption(30, "30 s"),
    ChipOption(60, "1 min"),
    ChipOption(300, "5 min"),
)

@Composable
private fun ChipSelectorPreviewContent() {
    NotificappTheme {
        Column(modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg)) {
            ChipSelector(
                label = "Cooldown",
                options = previewOptions,
                selected = 60,
                onSelect = {},
                supportingText = "Ignore repeat matches inside this window.",
                custom = CustomChip(label = "Custom", selected = false, onClick = {}),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ChipSelectorPreview() = ChipSelectorPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChipSelectorPreviewDark() = ChipSelectorPreviewContent()
