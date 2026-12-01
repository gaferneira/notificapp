package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.text.displayName
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleCondition
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.features.ruleeditor.contract.MatchingLogicContract
import dev.gaferneira.notificapp.features.ruleeditor.domain.fullLabel
import dev.gaferneira.notificapp.features.ruleeditor.domain.shortLabel
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.displayName
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.literalKeyboardOptions
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.sheetInsetsPadding
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.MatchCaseSwitch
import dev.gaferneira.notificapp.features.ruleeditor.viewmodel.MatchingLogicViewModel
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Bottom sheet for configuring matching logic (conditions), across all three [RuleCondition]
 * families: content-match, day-of-week, and time-range. A type picker dispatches to the relevant
 * config body (the sheet only dispatches, it doesn't own each family's UI).
 * Uses its own MVI ViewModel for state management.
 *
 * @param initialCondition Pre-populated condition data when editing, or null for new condition
 * @param availableFields The rule's Extract data fields, which "Extracted value" conditions can compare
 * @param sampleNotification The notification the rule is built from; when present the sheet shows whether the condition matches it
 * @param onConditionSaved Called when a condition is saved (new or updated)
 * @param onDismiss Called when the sheet should be dismissed
 * @param viewModel The ViewModel for this bottom sheet (injected by default)
 * @param modifier Modifier for the bottom sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchingLogicBottomSheet(
    modifier: Modifier = Modifier,
    viewModel: MatchingLogicViewModel = hiltViewModel(),
    initialCondition: RuleCondition? = null,
    availableFields: List<RuleField> = emptyList(),
    sampleNotification: Notification? = null,
    onConditionSaved: (RuleCondition) -> Unit,
    onDismiss: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(initialCondition) {
        if (initialCondition != null) {
            viewModel.onEvent(
                MatchingLogicContract.UiEvent.InitForEdit(initialCondition),
            )
        }
    }

    LaunchedEffect(availableFields, sampleNotification) {
        viewModel.onEvent(MatchingLogicContract.UiEvent.OnAvailableFieldsChange(availableFields))
        viewModel.onEvent(MatchingLogicContract.UiEvent.OnSampleNotificationChange(sampleNotification))
    }

    // Collect effects and handle them internally, calling appropriate callbacks
    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is MatchingLogicContract.UiEffect.ConditionCreated -> {
                onConditionSaved(effect.condition)
            }
            is MatchingLogicContract.UiEffect.ConditionUpdated -> {
                onConditionSaved(effect.condition)
            }
            is MatchingLogicContract.UiEffect.Dismiss -> {
                onDismiss()
            }
            is MatchingLogicContract.UiEffect.ShowError -> {
                // Error is already shown via validation in the bottom sheet
            }
        }
    }

    val title = stringResource(
        when (uiState.mode) {
            MatchingLogicContract.UiState.Mode.EDIT -> R.string.matching_logic_title_edit
            MatchingLogicContract.UiState.Mode.ADD -> R.string.matching_logic_title_add
        },
    )

    ModalBottomSheet(
        onDismissRequest = { viewModel.onEvent(MatchingLogicContract.UiEvent.OnDismiss) },
        sheetState = sheetState,
        modifier = modifier,
    ) {
        // The form scrolls while the buttons stay pinned, so both remain reachable with the keyboard open.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetInsetsPadding(),
        ) {
            ConditionForm(
                title = title,
                uiState = uiState,
                onEvent = viewModel::onEvent,
                modifier = Modifier.weight(1f, fill = false),
            )

            ConditionSheetButtons(
                isEdit = uiState.mode == MatchingLogicContract.UiState.Mode.EDIT,
                onCancel = { viewModel.onEvent(MatchingLogicContract.UiEvent.OnDismiss) },
                onConfirm = { viewModel.onEvent(MatchingLogicContract.UiEvent.OnConfirm) },
            )
        }
    }
}

/** Scrollable form: title, description, family picker, validation error and the family's fields. */
@Composable
private fun ConditionForm(
    title: String,
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 24.dp),
    ) {
        // Title
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Description
        Text(
            text = stringResource(R.string.matching_logic_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(16.dp))

        ConditionTypePicker(
            selected = uiState.conditionType,
            extractedValueEnabled = uiState.availableFields.isNotEmpty(),
            onSelect = { onEvent(MatchingLogicContract.UiEvent.OnConditionTypeChange(it)) },
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Validation error (content and detected value conditions show theirs inline on the input)
        uiState.validationError?.takeIf { uiState.conditionType.showsErrorAtTop() }?.let { error ->
            Text(
                text = error.asString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        ConditionFamilyContent(uiState = uiState, onEvent = onEvent)

        if (uiState.conditionType != MatchingLogicContract.ConditionType.CONTENT &&
            uiState.conditionType != MatchingLogicContract.ConditionType.DETECTED_VALUE
        ) {
            // Content conditions show it right under the value input instead; detected values under their sample
            MatchPreviewLine(uiState = uiState, modifier = Modifier.padding(top = 12.dp))
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

private fun MatchingLogicContract.ConditionType.showsErrorAtTop(): Boolean = this != MatchingLogicContract.ConditionType.CONTENT && this != MatchingLogicContract.ConditionType.DETECTED_VALUE

/** Condition body for the selected family (the sheet only dispatches). */
@Composable
private fun ConditionFamilyContent(
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
) {
    when (uiState.conditionType) {
        MatchingLogicContract.ConditionType.CONTENT -> ConditionModeContent(uiState = uiState, onEvent = onEvent)
        MatchingLogicContract.ConditionType.DAY_OF_WEEK -> DayOfWeekModeContent(
            selectedDays = uiState.selectedDays,
            onDayToggled = { onEvent(MatchingLogicContract.UiEvent.OnDayToggled(it)) },
        )
        MatchingLogicContract.ConditionType.EXTRACTED_VALUE -> ExtractedValueModeContent(uiState = uiState, onEvent = onEvent)
        MatchingLogicContract.ConditionType.DETECTED_VALUE -> DetectedValueModeContent(uiState = uiState, onEvent = onEvent)
        MatchingLogicContract.ConditionType.TIME_RANGE -> TimeRangeModeContent(
            start = uiState.startTime,
            end = uiState.endTime,
            onStartChange = { onEvent(MatchingLogicContract.UiEvent.OnStartTimeChange(it)) },
            onEndChange = { onEvent(MatchingLogicContract.UiEvent.OnEndTimeChange(it)) },
        )
    }
}

/** Cancel / confirm row pinned below the scrolling form so it stays reachable above the keyboard. */
@Composable
private fun ConditionSheetButtons(isEdit: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(stringResource(R.string.rule_editor_action_cancel))
        }

        Button(
            onClick = onConfirm,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(stringResource(if (isEdit) R.string.rule_editor_action_update else R.string.rule_editor_action_add))
        }
    }
}

/** Five type chips in rows of three and two, so none sits alone; "Extracted value" explains why it is disabled. */
@Composable
private fun ConditionTypePicker(
    selected: MatchingLogicContract.ConditionType,
    extractedValueEnabled: Boolean,
    onSelect: (MatchingLogicContract.ConditionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MatchingLogicContract.ConditionType.entries.chunked(TYPE_CHIPS_FIRST_ROW).forEach { rowTypes ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowTypes.forEach { type ->
                    FilterChip(
                        selected = selected == type,
                        onClick = { onSelect(type) },
                        // Comparing an extracted value needs the rule to extract something first
                        enabled = type != MatchingLogicContract.ConditionType.EXTRACTED_VALUE || extractedValueEnabled || selected == type,
                        label = { Text(type.displayName()) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (!extractedValueEnabled && selected != MatchingLogicContract.ConditionType.EXTRACTED_VALUE) {
            Text(
                text = stringResource(R.string.matching_logic_extracted_disabled_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConditionModeContent(
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Condition and Operator dropdowns
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MatchingDropdown(
                label = stringResource(R.string.matching_logic_look_in),
                selected = uiState.matchingCondition,
                options = lookInOrder,
                onSelect = { onEvent(MatchingLogicContract.UiEvent.OnMatchingConditionChange(it)) },
                displayName = { it.pickerLabel() },
                modifier = Modifier.weight(1f),
            )

            OperatorDropdown(
                selected = OperatorChoice(uiState.matchingOperator, uiState.matchingNegate),
                onSelect = { onEvent(MatchingLogicContract.UiEvent.OnMatchingOperatorChange(it.operator, it.negate)) },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        MatchingValuesInput(uiState = uiState, onEvent = onEvent)

        Spacer(modifier = Modifier.height(8.dp))

        MatchCaseSwitch(
            ignoreCase = uiState.matchingIgnoreCase,
            onIgnoreCaseChange = { onEvent(MatchingLogicContract.UiEvent.OnIgnoreCaseChange(it)) },
        )
    }
}

/** Input chips: type a value and press Enter / the add button; each added value is a removable chip. Any of them matches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchingValuesInput(
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        MatchingValueField(uiState = uiState, onEvent = onEvent)
        MatchPreviewLine(uiState = uiState, modifier = Modifier.padding(top = 4.dp))
        if (uiState.matchingValues.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                uiState.matchingValues.forEachIndexed { index, value ->
                    InputChip(
                        selected = false,
                        onClick = { onEvent(MatchingLogicContract.UiEvent.OnRemoveMatchingValue(index)) },
                        label = { Text(value) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.matching_logic_value_remove, value),
                                modifier = Modifier.size(InputChipDefaults.IconSize),
                            )
                        },
                    )
                }
            }
        }
        // The "any of these" explanation only matters once there is more than one value
        if (uiState.matchingValues.size >= 2) {
            Text(
                text = stringResource(R.string.matching_logic_values_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (matches) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (matches) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (matches) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
    }
}

/** The text input of the value list; Enter or the add button moves its text into a chip. */
@Composable
private fun MatchingValueField(
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = uiState.matchingValue,
        onValueChange = { onEvent(MatchingLogicContract.UiEvent.OnMatchingValueChange(it)) },
        label = { Text(stringResource(R.string.matching_logic_value_label)) },
        isError = uiState.validationError != null,
        supportingText = uiState.validationError?.let { error ->
            { Text(text = error.asString(), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        },
        placeholder = { Text(stringResource(R.string.matching_logic_value_hint)) },
        trailingIcon = {
            IconButton(
                onClick = { onEvent(MatchingLogicContract.UiEvent.OnAddMatchingValue) },
                enabled = uiState.matchingValue.isNotBlank(),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.matching_logic_value_add))
            }
        },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = literalKeyboardOptions(ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onEvent(MatchingLogicContract.UiEvent.OnAddMatchingValue) }),
    )
}

/** "Invert condition" switch of the extracted-value family: on means the condition matches when the notification does NOT satisfy it. */
@Composable
internal fun NegateSwitch(negate: Boolean, onNegateChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = negate, role = Role.Switch, onValueChange = onNegateChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.matching_logic_negate), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.matching_logic_negate_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = negate, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayOfWeekModeContent(
    selectedDays: Set<DayOfWeek>,
    onDayToggled: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.matching_logic_days_prompt),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val locale = LocalConfiguration.current.locales[0]
            DayOfWeek.entries.forEach { day ->
                val fullName = day.fullLabel(locale)
                FilterChip(
                    selected = day in selectedDays,
                    onClick = { onDayToggled(day) },
                    label = { Text(day.shortLabel(locale)) },
                    modifier = Modifier.semantics { contentDescription = fullName },
                )
            }
        }
    }
}

@Composable
private fun TimeRangeModeContent(
    start: LocalTime,
    end: LocalTime,
    onStartChange: (LocalTime) -> Unit,
    onEndChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.matching_logic_time_from),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TimePickerButton(hour = start.hour, minute = start.minute, onTimePicked = { h, m -> onStartChange(LocalTime.of(h, m)) })

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.matching_logic_time_to),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TimePickerButton(hour = end.hour, minute = end.minute, onTimePicked = { h, m -> onEndChange(LocalTime.of(h, m)) })

        if (start > end) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.matching_logic_time_spans_midnight, start.toString(), end.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
        shape = RoundedCornerShape(12.dp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> MatchingDropdown(
    label: String,
    selected: T,
    options: List<T>,
    onSelect: (T) -> Unit,
    displayName: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { newExpanded -> expanded = newExpanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = displayName(selected),
            onValueChange = { /* Read-only */ },
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(displayName(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** The type chips fill rows of this many, the rest wrap into a second row. */
private const val TYPE_CHIPS_FIRST_ROW = 3

/** Field order in the "Look in" picker: broadest first, the rarely-needed package name last. */
private val lookInOrder: List<MatchingCondition> = listOf(
    MatchingCondition.TITLE_OR_CONTENT,
    MatchingCondition.TITLE,
    MatchingCondition.TEXT_CONTENT,
    MatchingCondition.APP_NAME,
    MatchingCondition.PACKAGE_NAME,
)

@Composable
private fun MatchingCondition.pickerLabel(): String = if (this == MatchingCondition.PACKAGE_NAME) {
    stringResource(R.string.condition_field_package_name_advanced)
} else {
    displayName()
}

@Preview(showBackground = true)
@Composable
private fun MatchingLogicBottomSheetPreview() {
    NotificappTheme {
        // Preview using the component's structure but with default values
        val previewState = MatchingLogicContract.UiState(
            mode = MatchingLogicContract.UiState.Mode.ADD,
            matchingCondition = MatchingCondition.TEXT_CONTENT,
            matchingOperator = MatchingOperator.CONTAINS,
            matchingValues = listOf("delivery", "shipped"),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
        ) {
            Text(
                text = "Add Condition",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.matching_logic_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            ConditionModeContent(uiState = previewState, onEvent = {})
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MatchPreviewLinePreview() {
    NotificappTheme {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MatchPreviewLine(MatchingLogicContract.UiState(matchPreview = MatchingLogicContract.MatchPreview.MATCHES))
            MatchPreviewLine(MatchingLogicContract.UiState(matchPreview = MatchingLogicContract.MatchPreview.DOES_NOT_MATCH))
            MatchPreviewLine(
                MatchingLogicContract.UiState(
                    conditionType = MatchingLogicContract.ConditionType.DAY_OF_WEEK,
                    matchPreview = MatchingLogicContract.MatchPreview.MATCHES,
                ),
            )
        }
    }
}

@Preview(showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MatchPreviewLineDarkPreview() {
    NotificappTheme(darkTheme = true) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MatchPreviewLine(MatchingLogicContract.UiState(matchPreview = MatchingLogicContract.MatchPreview.MATCHES))
            MatchPreviewLine(MatchingLogicContract.UiState(matchPreview = MatchingLogicContract.MatchPreview.DOES_NOT_MATCH))
        }
    }
}
