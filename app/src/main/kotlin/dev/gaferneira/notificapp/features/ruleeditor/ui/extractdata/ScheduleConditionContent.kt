package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.ruleeditor.domain.fullLabel
import dev.gaferneira.notificapp.features.ruleeditor.domain.shortLabel
import java.time.DayOfWeek
import java.time.LocalTime

/** Body of the "Days of the week" condition family: one toggle chip per day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayOfWeekModeContent(
    selectedDays: Set<DayOfWeek>,
    onDayToggled: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Text(
            text = stringResource(R.string.matching_logic_days_prompt),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            val locale = LocalConfiguration.current.locales[0]
            DayOfWeek.entries.forEach { day ->
                val fullName = day.fullLabel(locale)
                QuickFilterChip(
                    label = day.shortLabel(locale),
                    selected = day in selectedDays,
                    onClick = { onDayToggled(day) },
                    modifier = Modifier.semantics { contentDescription = fullName },
                )
            }
        }
    }
}

/** Body of the "Time of day" condition family: a from and a to time button. */
@Composable
internal fun TimeRangeModeContent(
    start: LocalTime,
    end: LocalTime,
    onStartChange: (LocalTime) -> Unit,
    onEndChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        TimeField(label = stringResource(R.string.matching_logic_time_from), time = start, onTimePicked = onStartChange)
        TimeField(label = stringResource(R.string.matching_logic_time_to), time = end, onTimePicked = onEndChange)
        if (start > end) {
            Text(
                text = stringResource(R.string.matching_logic_time_spans_midnight, start.toString(), end.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun TimeField(label: String, time: LocalTime, onTimePicked: (LocalTime) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = NotificappTheme.tokens.colors.textPrimary,
        )
        TimePickerButton(hour = time.hour, minute = time.minute, onTimePicked = { h, m -> onTimePicked(LocalTime.of(h, m)) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerButton(
    hour: Int,
    minute: Int,
    onTimePicked: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { showDialog = true },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(NotificappTheme.tokens.radius.tile),
    ) {
        Text("%02d:%02d".format(hour, minute))
    }

    if (showDialog) {
        val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimePicked(state.hour, state.minute)
                        showDialog = false
                    },
                ) { Text(stringResource(R.string.rule_editor_action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text(stringResource(R.string.rule_editor_action_cancel)) }
            },
            text = { Box(modifier = Modifier.verticalScroll(rememberScrollState())) { TimePicker(state = state) } },
        )
    }
}
