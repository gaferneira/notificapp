package dev.gaferneira.notificapp.features.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.core.designsystem.component.SheetOptionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Bottom sheet that picks one of [options] (theme, language, retention). The current choice is
 * shown with a check; picking an option reports it and the caller dismisses the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SettingsChoiceSheet(
    title: String,
    options: List<T>,
    selected: T,
    optionKey: (T) -> String,
    optionLabel: @Composable (T) -> String,
    optionIcon: (T) -> ImageVector,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag(SettingsTestTags.CHOICE_SHEET),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.colors.card,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = tokens.spacing.sm)
                .padding(bottom = tokens.spacing.lg)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
                modifier = Modifier
                    .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.sm)
                    .semantics { heading() },
            )
            options.forEach { option ->
                val isSelected = option == selected
                SheetOptionRow(
                    icon = optionIcon(option),
                    title = optionLabel(option),
                    supportingText = null,
                    onClick = { onSelect(option) },
                    selected = isSelected,
                    modifier = Modifier.testTag(SettingsTestTags.choiceOption(optionKey(option))),
                )
            }
        }
    }
}
