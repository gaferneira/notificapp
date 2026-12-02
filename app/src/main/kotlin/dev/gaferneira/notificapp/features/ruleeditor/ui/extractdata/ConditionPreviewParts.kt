package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.ruleeditor.contract.MatchingLogicContract

/*
 * Pieces shared by the condition families: the live "does it match the sample" line and the
 * "Invert condition" switch.
 */

/**
 * One line saying whether the condition as filled in matches the sample notification: an icon plus
 * text (never colour alone). Nothing without a sample or while the condition is incomplete.
 */
@Composable
internal fun MatchPreviewLine(uiState: MatchingLogicContract.UiState, modifier: Modifier = Modifier) {
    val preview = uiState.matchPreview ?: return
    val matches = preview == MatchingLogicContract.MatchPreview.MATCHES
    val schedule = uiState.conditionType == MatchingLogicContract.ConditionType.DAY_OF_WEEK ||
        uiState.conditionType == MatchingLogicContract.ConditionType.TIME_RANGE
    val text = stringResource(
        when {
            schedule && matches -> R.string.matching_logic_preview_matches_arrival
            schedule -> R.string.matching_logic_preview_no_match_arrival
            matches -> R.string.matching_logic_preview_matches
            else -> R.string.matching_logic_preview_no_match
        },
    )
    PreviewRow(matches = matches, text = text, modifier = modifier)
}

/** The icon-plus-text row of a live match line (never colour alone), announced politely. */
@Composable
internal fun PreviewRow(matches: Boolean, text: String, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val color = if (matches) tokens.colorScheme.primary else tokens.colorScheme.error
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
    ) {
        Icon(
            imageVector = if (matches) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            modifier = Modifier.size(tokens.sizes.iconSmall),
            tint = color,
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** "Invert condition" switch of the extracted-value family: on means the condition matches when the notification does NOT satisfy it. */
@Composable
internal fun NegateSwitch(negate: Boolean, onNegateChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.minTouchTarget)
            .toggleable(value = negate, role = Role.Switch, onValueChange = onNegateChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.matching_logic_negate),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.matching_logic_negate_hint),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
        Switch(checked = negate, onCheckedChange = null)
    }
}

@Composable
private fun ConditionPreviewPartsContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(modifier = Modifier.padding(tokens.spacing.lg), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            MatchPreviewLine(MatchingLogicContract.UiState(matchPreview = MatchingLogicContract.MatchPreview.MATCHES))
            MatchPreviewLine(MatchingLogicContract.UiState(matchPreview = MatchingLogicContract.MatchPreview.DOES_NOT_MATCH))
            MatchPreviewLine(
                MatchingLogicContract.UiState(
                    conditionType = MatchingLogicContract.ConditionType.DAY_OF_WEEK,
                    matchPreview = MatchingLogicContract.MatchPreview.MATCHES,
                ),
            )
            NegateSwitch(negate = true, onNegateChange = {})
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MatchPreviewLinePreview() = ConditionPreviewPartsContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MatchPreviewLineDarkPreview() = ConditionPreviewPartsContent()
