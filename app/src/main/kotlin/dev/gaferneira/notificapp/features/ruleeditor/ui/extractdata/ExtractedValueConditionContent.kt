package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.displayName
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.features.ruleeditor.contract.MatchingLogicContract
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.literalKeyboardOptions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Body of the "Extracted value" condition family: pick one of the rule's extracted fields, how to
 * compare it (only comparators that fit the field's type are offered) and the operand: a number
 * keyboard for numeric comparisons, a date picker for dates, nothing for is today / is true /
 * is false / has a value.
 */
@Composable
internal fun ExtractedValueModeContent(
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = uiState.extractedField
    val comparator = uiState.extractedComparator
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)) {
        if (uiState.availableFields.isEmpty()) {
            Text(
                text = stringResource(R.string.matching_logic_no_fields),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
            )
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md), modifier = Modifier.fillMaxWidth()) {
            MatchingDropdown(
                label = stringResource(R.string.matching_logic_field_label),
                selected = field ?: uiState.availableFields.first(),
                options = uiState.availableFields,
                onSelect = { onEvent(MatchingLogicContract.UiEvent.OnExtractedFieldChange(it.id)) },
                displayName = { it.name },
                modifier = Modifier.weight(1f),
            )
            if (field != null && comparator != null) {
                MatchingDropdown(
                    label = stringResource(R.string.matching_logic_comparator_label),
                    selected = comparator,
                    options = ValueComparator.forFieldType(field.fieldType),
                    onSelect = { onEvent(MatchingLogicContract.UiEvent.OnExtractedComparatorChange(it)) },
                    displayName = { it.displayName() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (field != null && comparator != null && comparator.needsValue) {
            ExtractedOperandInput(field = field, comparator = comparator, uiState = uiState, onEvent = onEvent)
        }
        NegateSwitch(
            negate = uiState.extractedNegate,
            onNegateChange = { onEvent(MatchingLogicContract.UiEvent.OnExtractedNegateChange(it)) },
        )
    }
}

@Composable
private fun ExtractedOperandInput(
    field: RuleField,
    comparator: ValueComparator,
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
) {
    when {
        comparator == ValueComparator.BEFORE || comparator == ValueComparator.AFTER || comparator == ValueComparator.ON ->
            DateOperandInput(
                value = uiState.extractedValue,
                error = uiState.validationError?.asString(),
                onValueChange = { onEvent(MatchingLogicContract.UiEvent.OnExtractedValueChange(it)) },
            )
        field.fieldType == RuleField.FieldType.STRING ->
            OperandTextField(
                label = stringResource(R.string.matching_logic_value_label),
                value = uiState.extractedValue,
                error = uiState.validationError?.asString(),
                keyboardOptions = literalKeyboardOptions(ImeAction.Done),
                onValueChange = { onEvent(MatchingLogicContract.UiEvent.OnExtractedValueChange(it)) },
            )
        else ->
            OperandTextField(
                label = stringResource(R.string.matching_logic_number_label),
                value = uiState.extractedValue,
                error = uiState.validationError?.asString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                onValueChange = { onEvent(MatchingLogicContract.UiEvent.OnExtractedValueChange(it)) },
            )
    }
}

@Composable
private fun OperandTextField(
    label: String,
    value: String,
    error: String?,
    keyboardOptions: KeyboardOptions,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = keyboardOptions,
    )
}

/** A button showing the chosen ISO date that opens a Material date picker; the value is stored as `yyyy-MM-dd`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateOperandInput(value: String, error: String?, onValueChange: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs)) {
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
            Text(value.ifBlank { stringResource(R.string.matching_logic_pick_date) })
        }
        error?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = NotificappTheme.tokens.colorScheme.error)
        }
    }
    if (showPicker) {
        val initial = runCatching { LocalDate.parse(value) }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onValueChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                        }
                        showPicker = false
                    },
                ) { Text(stringResource(R.string.matching_logic_date_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.matching_logic_date_cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
}
