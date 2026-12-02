package dev.gaferneira.notificapp.features.appselection.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.HairlineDivider
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiEvent
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiState

/**
 * Bottom bar: the selection count (or, while nothing is selected, the muted reason Continue is
 * disabled) with Select all, then the Continue/Save action and the privacy note.
 */
@Composable
internal fun AppSelectionBottomBar(uiState: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier) {
        HairlineDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            SelectionSummary(uiState = uiState, modifier = Modifier.weight(1f))
            TextButton(onClick = { onEvent(UiEvent.OnSelectAllToggled) }, enabled = uiState.filteredApps.isNotEmpty()) {
                Text(
                    text = stringResource(
                        if (uiState.areAllFilteredSelected) R.string.app_selection_deselect_all else R.string.app_selection_select_all,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        ContinueButton(
            enabled = uiState.hasSelection,
            selectedCount = uiState.selectedCount,
            isInitialSetup = uiState.isInitialSetup == true,
            onClick = { onEvent(UiEvent.OnContinueClicked) },
            modifier = Modifier.fillMaxWidth(),
        )
        PrivacyNote(modifier = Modifier.padding(vertical = tokens.spacing.sm))
    }
}

@Composable
private fun SelectionSummary(uiState: UiState, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Text(
        text = if (uiState.hasSelection) {
            pluralStringResource(R.plurals.app_selection_selected_count, uiState.selectedCount, uiState.selectedCount)
        } else {
            stringResource(R.string.app_selection_hint_select_one)
        },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (uiState.hasSelection) FontWeight.SemiBold else FontWeight.Normal,
        color = if (uiState.hasSelection) tokens.colors.textPrimary else tokens.colors.textMuted,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Continue (onboarding) or "Save (N selected)" (opened from Settings). */
@Composable
private fun ContinueButton(
    enabled: Boolean,
    selectedCount: Int,
    isInitialSetup: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = tokens.sizes.actionButton),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            Text(
                text = if (isInitialSetup) {
                    stringResource(R.string.app_selection_continue)
                } else {
                    stringResource(R.string.app_selection_save_count, selectedCount)
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (isInitialSetup) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(tokens.sizes.iconSmall),
                )
            }
        }
    }
}

/** Muted reassurance that nothing leaves the device. */
@Composable
private fun PrivacyNote(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(tokens.sizes.indicatorDot + tokens.spacing.xs),
            tint = tokens.colors.textMuted,
        )
        Text(
            text = stringResource(R.string.app_selection_footer_local),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.colors.textMuted,
            modifier = Modifier.padding(start = tokens.spacing.xs),
        )
    }
}
