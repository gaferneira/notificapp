package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.SelectableFilterChip
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.domain.model.ExtractionSource
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract
import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract.UiEvent
import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract.UiState
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.proseKeyboardOptions
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.rememberClearFocusKeyboardActions
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.sheetInsetsPadding
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.ContainsTextConfig
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.LineExtractionConfig
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.OccurrenceNoun
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.OccurrenceSelector
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.RegexConfig
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.SectionHeader
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.SplitByDelimiterConfig
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.TextAfterKeywordConfig
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.TextBeforeKeywordConfig
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.TextBetweenAnchorsConfig
import dev.gaferneira.notificapp.features.ruleeditor.viewmodel.AddFieldViewModel
import kotlinx.coroutines.launch

/**
 * BottomSheet for adding a new extraction field.
 *
 * This is shown as a modal bottom sheet from the RuleEditor screen
 * instead of being a separate navigation destination.
 *
 * @param fieldToEdit The field being edited, or null for a new field
 * @param notification The notification to extract fields from
 * @param onFieldSaved Called when a field is successfully saved
 * @param onDismiss Called when the sheet should be dismissed
 * @param viewModel ViewModel for state management
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFieldBottomSheet(
    fieldToEdit: RuleField?,
    notification: Notification?,
    onFieldSaved: (RuleField) -> Unit,
    onDismiss: () -> Unit,
    viewModel: AddFieldViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
    )
    val scope = rememberCoroutineScope()

    // Initialize with sample text when shown
    LaunchedEffect(fieldToEdit, notification) {
        viewModel.onEvent(UiEvent.Initialize(fieldToEdit, notification))
    }

    // Collect effects and handle them internally, calling appropriate callbacks
    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is AddFieldContract.UiEffect.ReturnWithField -> {
                onFieldSaved(effect.field)
            }
            is AddFieldContract.UiEffect.CancelAndReturn -> {
                onDismiss()
            }
            is AddFieldContract.UiEffect.ShowError -> {
                // Error is already shown via validation in the bottom sheet
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AddFieldBottomSheetContent(
            uiState = uiState,
            onEvent = viewModel::onEvent,
            onClose = {
                scope.launch {
                    sheetState.hide()
                    onDismiss()
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFieldBottomSheetContent(
    uiState: UiState,
    onEvent: (UiEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .sheetInsetsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
    ) {
        // Header
        TopAppBar(
            title = {
                Text(
                    text = stringResource(if (uiState.fieldName.isBlank()) R.string.add_field_title else R.string.add_field_title_edit),
                    modifier = Modifier.semantics { heading() },
                )
            },
            navigationIcon = {
                IconButton(onClick = { onEvent(UiEvent.OnCancelClicked) }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.add_field_cancel),
                    )
                }
            },
            actions = {
                TextButton(
                    onClick = { onEvent(UiEvent.OnSaveClicked) },
                    enabled = uiState.isValid,
                ) {
                    Text(stringResource(R.string.add_field_save))
                }
            },
        )

        // Error message
        if (uiState.error != null) {
            Text(
                text = uiState.error.asString(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // Content
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Field Name Input
            OutlinedTextField(
                value = uiState.fieldName,
                onValueChange = { onEvent(UiEvent.OnFieldNameChange(it)) },
                label = { Text(stringResource(R.string.add_field_name)) },
                placeholder = { Text(stringResource(R.string.add_field_name_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = proseKeyboardOptions(ImeAction.Done),
                keyboardActions = rememberClearFocusKeyboardActions(),
                isError = uiState.validationErrors.contains("fieldName"),
                supportingText = uiState.validationErrors["fieldName"]?.let { { Text(it.asString()) } },
            )

            // Source selection: which part of the notification to extract from
            SourcePicker(
                selectedSource = uiState.source,
                onSourceChange = { onEvent(UiEvent.OnSourceChange(it)) },
            )

            // Notification sample: tap the value to extract; the extracted value is highlighted
            val success = uiState.previewResult as? AddFieldContract.PreviewResult.Success
            if (uiState.sampleText.isNotEmpty()) {
                SampleSection(
                    sampleText = uiState.sampleText,
                    tokens = uiState.sampleTokens,
                    proposals = uiState.proposals,
                    currentMethod = uiState.extractionMethod,
                    highlightStart = success?.startIndex ?: -1,
                    highlightEnd = success?.endIndex ?: -1,
                    onTokenSelected = { onEvent(UiEvent.OnSampleTokenSelected(it)) },
                    onProposalSelected = { onEvent(UiEvent.OnProposalSelected(it)) },
                )
            }

            // Preview result of the current method
            if (uiState.previewResult != AddFieldContract.PreviewResult.None) {
                Text(
                    text = stringResource(R.string.add_field_preview_result),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PreviewResultCard(result = uiState.previewResult)
            }

            // Method Type Selection
            MethodTypeDropdown(
                selectedMethodType = uiState.selectedMethodType,
                onMethodTypeChange = { onEvent(UiEvent.OnMethodTypeChange(it)) },
            )

            // Field type selection (follows the method until the user picks one)
            FieldTypePicker(
                selectedType = uiState.fieldType,
                onTypeChange = { onEvent(UiEvent.OnFieldTypeChange(it)) },
            )

            // Method-specific configuration based on selected type
            when (uiState.selectedMethodType) {
                AddFieldContract.MethodType.TEXT_BETWEEN_ANCHORS -> {
                    TextBetweenAnchorsConfig(
                        startAnchor = uiState.startAnchor,
                        endAnchor = uiState.endAnchor,
                        onStartAnchorChange = { onEvent(UiEvent.OnStartAnchorChange(it)) },
                        onEndAnchorChange = { onEvent(UiEvent.OnEndAnchorChange(it)) },
                        ignoreCase = uiState.ignoreCase,
                        onIgnoreCaseChange = { onEvent(UiEvent.OnIgnoreCaseChange(it)) },
                        errors = uiState.validationErrors,
                    )
                }
                AddFieldContract.MethodType.REGEX -> {
                    RegexConfig(
                        pattern = uiState.regexPattern,
                        captureGroup = uiState.captureGroup,
                        onPatternChange = { onEvent(UiEvent.OnRegexPatternChange(it)) },
                        onCaptureGroupChange = { onEvent(UiEvent.OnCaptureGroupChange(it)) },
                        error = uiState.validationErrors["regexPattern"],
                    )
                }
                AddFieldContract.MethodType.TEXT_AFTER_KEYWORD -> {
                    TextAfterKeywordConfig(
                        keyword = uiState.afterKeyword,
                        maxLength = uiState.afterKeywordMaxLength,
                        onKeywordChange = { onEvent(UiEvent.OnAfterKeywordChange(it)) },
                        onMaxLengthChange = { onEvent(UiEvent.OnAfterKeywordMaxLengthChange(it)) },
                        ignoreCase = uiState.ignoreCase,
                        onIgnoreCaseChange = { onEvent(UiEvent.OnIgnoreCaseChange(it)) },
                        error = uiState.validationErrors["afterKeyword"],
                    )
                }
                AddFieldContract.MethodType.TEXT_BEFORE_KEYWORD -> {
                    TextBeforeKeywordConfig(
                        keyword = uiState.beforeKeyword,
                        onKeywordChange = { onEvent(UiEvent.OnBeforeKeywordChange(it)) },
                        ignoreCase = uiState.ignoreCase,
                        onIgnoreCaseChange = { onEvent(UiEvent.OnIgnoreCaseChange(it)) },
                        error = uiState.validationErrors["beforeKeyword"],
                    )
                }
                AddFieldContract.MethodType.LINE_EXTRACTION -> {
                    LineExtractionConfig(
                        lineNumber = uiState.lineNumber,
                        onLineNumberChange = { onEvent(UiEvent.OnLineNumberChange(it)) },
                    )
                }
                AddFieldContract.MethodType.SPLIT_BY_DELIMITER -> {
                    SplitByDelimiterConfig(
                        delimiter = uiState.delimiter,
                        takeIndex = uiState.takeIndex,
                        onDelimiterChange = { onEvent(UiEvent.OnDelimiterChange(it)) },
                        onTakeIndexChange = { onEvent(UiEvent.OnTakeIndexChange(it)) },
                    )
                }
                AddFieldContract.MethodType.CONTAINS_TEXT -> {
                    ContainsTextConfig(
                        terms = uiState.containsTerms,
                        ignoreCase = uiState.ignoreCase,
                        onTermsChange = { onEvent(UiEvent.OnContainsTermsChange(it)) },
                        onIgnoreCaseChange = { onEvent(UiEvent.OnIgnoreCaseChange(it)) },
                        error = uiState.validationErrors["containsTerms"],
                    )
                }
                AddFieldContract.MethodType.SMART_AMOUNT -> {
                    SectionHeader(
                        icon = Icons.Default.AttachMoney,
                        title = stringResource(R.string.add_field_smart_detection),
                    )
                    Text(
                        text = stringResource(R.string.add_field_smart_amount_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AddFieldContract.MethodType.SMART_DATE -> {
                    SectionHeader(
                        icon = Icons.Default.CalendarToday,
                        title = stringResource(R.string.add_field_smart_detection),
                    )
                    Text(
                        text = stringResource(R.string.add_field_smart_date_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AddFieldContract.MethodType.SMART_NUMBER -> {
                    SectionHeader(
                        icon = Icons.Default.Numbers,
                        title = stringResource(R.string.add_field_smart_detection),
                    )
                    Text(
                        text = stringResource(R.string.add_field_smart_number_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AddFieldContract.MethodType.SMART_TIME -> {
                    SectionHeader(
                        icon = Icons.Default.Schedule,
                        title = stringResource(R.string.add_field_smart_detection),
                    )
                    Text(
                        text = stringResource(R.string.add_field_smart_time_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AddFieldContract.MethodType.SMART_CODE -> {
                    SectionHeader(
                        icon = Icons.Default.Lock,
                        title = stringResource(R.string.add_field_smart_detection),
                    )
                    Text(
                        text = stringResource(R.string.add_field_smart_code_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (uiState.supportsOccurrence) {
                OccurrenceSelector(
                    occurrence = uiState.occurrence,
                    onOccurrenceChange = { onEvent(UiEvent.OnOccurrenceChange(it)) },
                    candidateCount = uiState.occurrenceCandidateCount,
                    noun = uiState.selectedMethodType.occurrenceNoun(),
                )
            }

            // Optional default unit (NUMBER / CURRENCY fields)
            if (uiState.supportsUnit) {
                val isCurrency = uiState.fieldType == RuleField.FieldType.CURRENCY
                OutlinedTextField(
                    value = uiState.unit,
                    onValueChange = { onEvent(UiEvent.OnUnitChange(it)) },
                    label = { Text(stringResource(R.string.add_field_unit)) },
                    placeholder = {
                        Text(stringResource(if (isCurrency) R.string.add_field_unit_hint_currency else R.string.add_field_unit_hint_number))
                    },
                    supportingText = if (isCurrency) {
                        { Text(stringResource(R.string.add_field_unit_support_currency)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = proseKeyboardOptions(ImeAction.Done),
                    keyboardActions = rememberClearFocusKeyboardActions(),
                )
            }
        }
    }
}

@StringRes
private fun RuleField.FieldType.labelRes(): Int = when (this) {
    RuleField.FieldType.STRING -> R.string.add_field_type_string
    RuleField.FieldType.NUMBER -> R.string.add_field_type_number
    RuleField.FieldType.DATE -> R.string.add_field_type_date
    RuleField.FieldType.CURRENCY -> R.string.add_field_type_currency
    RuleField.FieldType.BOOLEAN -> R.string.add_field_type_boolean
}

@StringRes
private fun ExtractionSource.labelRes(): Int = when (this) {
    ExtractionSource.TITLE -> R.string.add_field_source_title
    ExtractionSource.CONTENT -> R.string.add_field_source_content
    ExtractionSource.TITLE_AND_CONTENT -> R.string.add_field_source_title_and_content
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcePicker(
    selectedSource: ExtractionSource,
    onSourceChange: (ExtractionSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.add_field_source),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtractionSource.entries.forEach { source ->
                SelectableFilterChip(
                    selected = source == selectedSource,
                    onClick = { onSourceChange(source) },
                    label = stringResource(source.labelRes()),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldTypePicker(
    selectedType: RuleField.FieldType,
    onTypeChange: (RuleField.FieldType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.add_field_type),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RuleField.FieldType.entries.forEach { type ->
                SelectableFilterChip(
                    selected = type == selectedType,
                    onClick = { onTypeChange(type) },
                    label = stringResource(type.labelRes()),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MethodTypeDropdown(
    selectedMethodType: AddFieldContract.MethodType,
    onMethodTypeChange: (AddFieldContract.MethodType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = stringResource(selectedMethodType.displayNameRes),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.add_field_extraction_method)) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            MethodGroupHeader(R.string.add_field_methods_automatic)
            AddFieldContract.MethodType.AUTOMATIC.forEach { methodType ->
                MethodMenuItem(
                    methodType = methodType,
                    onClick = {
                        onMethodTypeChange(methodType)
                        expanded = false
                    },
                )
            }
            MethodGroupHeader(R.string.add_field_methods_manual)
            AddFieldContract.MethodType.MANUAL.forEach { methodType ->
                MethodMenuItem(
                    methodType = methodType,
                    onClick = {
                        onMethodTypeChange(methodType)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Non-selectable group title inside the method menu, announced as a heading. */
@Composable
private fun MethodGroupHeader(@StringRes titleRes: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun MethodMenuItem(methodType: AddFieldContract.MethodType, onClick: () -> Unit, modifier: Modifier = Modifier) {
    DropdownMenuItem(
        modifier = modifier,
        text = {
            Column {
                Text(
                    text = stringResource(methodType.displayNameRes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(methodType.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun PreviewResultCard(
    result: AddFieldContract.PreviewResult,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = result,
        label = "PreviewResult",
        modifier = modifier.fillMaxWidth(),
    ) { targetResult ->
        when (targetResult) {
            is AddFieldContract.PreviewResult.Success -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.add_field_preview_success),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = targetResult.value,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            is AddFieldContract.PreviewResult.Failure -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.add_field_preview_failed_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = targetResult.reason.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
            else -> {}
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AddFieldBottomSheetContentPreview() {
    NotificappTheme { AddFieldPreviewContent() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AddFieldBottomSheetContentDarkPreview() {
    NotificappTheme(darkTheme = true) { AddFieldPreviewContent() }
}

@Composable
private fun AddFieldPreviewContent() {
    AddFieldBottomSheetContent(
        uiState = UiState(
            sampleText = "Your purchase of 153,50 kr at ICA Supermarket was successful.",
            fieldName = "Amount",
            fieldType = RuleField.FieldType.CURRENCY,
            unit = "SEK",
            selectedMethodType = AddFieldContract.MethodType.TEXT_BETWEEN_ANCHORS,
            startAnchor = "purchase of ",
            endAnchor = " kr",
            previewResult = AddFieldContract.PreviewResult.Success(
                value = "153,50",
                startIndex = 16,
                endIndex = 22,
            ),
        ),
        onEvent = {},
        onClose = {},
    )
}

/** What the smart [MethodType] finds, for the "Which one" caption. */
private fun AddFieldContract.MethodType.occurrenceNoun(): OccurrenceNoun = when (this) {
    AddFieldContract.MethodType.SMART_DATE -> OccurrenceNoun.DATE
    AddFieldContract.MethodType.SMART_NUMBER -> OccurrenceNoun.NUMBER
    AddFieldContract.MethodType.SMART_TIME -> OccurrenceNoun.TIME
    else -> OccurrenceNoun.AMOUNT
}
