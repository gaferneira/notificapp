package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** Occurrence choices: null = Auto, N >= 1 = Nth, -1 = last. */
private val OCCURRENCE_OPTIONS: List<Pair<Int?, Int>> = listOf(
    null to R.string.occurrence_auto,
    1 to R.string.occurrence_first,
    2 to R.string.occurrence_second,
    3 to R.string.occurrence_third,
    -1 to R.string.occurrence_last,
)

/** What a smart method finds, for the "N found" caption. */
enum class OccurrenceNoun { AMOUNT, DATE, NUMBER, TIME }

/** Minimum candidate count a choice needs to be pickable: Auto and Last need one, the Nth needs N. */
private fun requiredCount(value: Int?): Int = if (value == null || value == -1) 1 else value

/**
 * "Which one" selector shared by the smart amount, date, number and time methods. With a known
 * [candidateCount] (what the sample contains) it says how many were found and disables the choices
 * beyond that; the current choice stays enabled so an existing setting is never locked out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OccurrenceSelector(
    occurrence: Int?,
    onOccurrenceChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    candidateCount: Int? = null,
    noun: OccurrenceNoun = OccurrenceNoun.AMOUNT,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.config_occurrence),
            style = MaterialTheme.typography.labelLarge,
            color = NotificappTheme.tokens.colors.textPrimary,
        )
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm),
        ) {
            OCCURRENCE_OPTIONS.forEach { (value, label) ->
                QuickFilterChip(
                    label = stringResource(label),
                    selected = occurrence == value,
                    onClick = { onOccurrenceChange(value) },
                    enabled = occurrence == value || candidateCount == null || candidateCount >= requiredCount(value),
                    role = Role.RadioButton,
                )
            }
        }
        if (candidateCount != null) {
            Text(
                text = occurrenceFoundText(noun, candidateCount),
                style = MaterialTheme.typography.bodySmall,
                color = NotificappTheme.tokens.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun occurrenceFoundText(noun: OccurrenceNoun, count: Int): String {
    if (count == 0) {
        return stringResource(
            when (noun) {
                OccurrenceNoun.AMOUNT -> R.string.occurrence_none_amounts
                OccurrenceNoun.DATE -> R.string.occurrence_none_dates
                OccurrenceNoun.NUMBER -> R.string.occurrence_none_numbers
                OccurrenceNoun.TIME -> R.string.occurrence_none_times
            },
        )
    }
    return pluralStringResource(
        when (noun) {
            OccurrenceNoun.AMOUNT -> R.plurals.occurrence_found_amounts
            OccurrenceNoun.DATE -> R.plurals.occurrence_found_dates
            OccurrenceNoun.NUMBER -> R.plurals.occurrence_found_numbers
            OccurrenceNoun.TIME -> R.plurals.occurrence_found_times
        },
        count,
        count,
    )
}

@Preview(showBackground = true)
@Composable
private fun OccurrenceSelectorPreview() {
    NotificappTheme {
        OccurrenceSelector(occurrence = 2, onOccurrenceChange = {}, candidateCount = 2)
    }
}

@Preview(showBackground = true)
@Composable
private fun OccurrenceSelectorNoneFoundPreview() {
    NotificappTheme {
        OccurrenceSelector(occurrence = null, onOccurrenceChange = {}, candidateCount = 0, noun = OccurrenceNoun.DATE)
    }
}

@Preview(showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OccurrenceSelectorDarkPreview() {
    NotificappTheme(darkTheme = true) {
        OccurrenceSelector(occurrence = null, onOccurrenceChange = {}, candidateCount = 1, noun = OccurrenceNoun.TIME)
    }
}
