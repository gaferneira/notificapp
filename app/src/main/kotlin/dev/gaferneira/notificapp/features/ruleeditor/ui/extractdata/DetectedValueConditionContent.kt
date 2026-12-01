package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.SelectableFilterChip
import dev.gaferneira.notificapp.core.ui.text.displayName
import dev.gaferneira.notificapp.core.ui.text.symbolRes
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.Notification
import dev.gaferneira.notificapp.domain.model.ValueComparator
import dev.gaferneira.notificapp.domain.model.ValueDetector
import dev.gaferneira.notificapp.features.ruleeditor.contract.MatchingLogicContract
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.OccurrenceNoun
import dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig.OccurrenceSelector

/** Detectors in display order. */
private val DETECTORS = ValueDetector.entries

/** The "Look in" choices of a detected value: both texts first, then each alone. */
private val SOURCES = listOf(MatchingCondition.TITLE_OR_CONTENT, MatchingCondition.TITLE, MatchingCondition.TEXT_CONTENT)

/**
 * Body of the "Number or amount" condition family, in this order: Look for, Look in, the comparison
 * as chips, the number (hidden for Has any), an optional currency/unit, the sample with its
 * candidates underlined plus the live match line, the "Which one" picker and the Invert switch.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetectedValueModeContent(
    uiState: MatchingLogicContract.UiState,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val amount = uiState.detectedDetector == ValueDetector.AMOUNT
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChipGroup(label = stringResource(R.string.matching_logic_detected_look_for)) {
            DETECTORS.forEach { detector ->
                SelectableFilterChip(
                    selected = uiState.detectedDetector == detector,
                    onClick = { onEvent(MatchingLogicContract.UiEvent.OnDetectedDetectorChange(detector)) },
                    label = stringResource(detector.labelRes()),
                )
            }
        }
        ChipGroup(label = stringResource(R.string.matching_logic_look_in)) {
            SOURCES.forEach { source ->
                SelectableFilterChip(
                    selected = uiState.detectedSource == source,
                    onClick = { onEvent(MatchingLogicContract.UiEvent.OnDetectedSourceChange(source)) },
                    label = source.displayName(),
                )
            }
        }
        ChipGroup(label = stringResource(R.string.matching_logic_comparator_label)) {
            ValueComparator.forDetectedValue.forEach { comparator ->
                SelectableFilterChip(
                    selected = uiState.detectedComparator == comparator,
                    onClick = { onEvent(MatchingLogicContract.UiEvent.OnDetectedComparatorChange(comparator)) },
                    label = stringResource(comparator.chipLabelRes()),
                )
            }
        }
        DetectedOperandInputs(uiState = uiState, amount = amount, onEvent = onEvent)
        DetectedSampleSection(uiState = uiState)
        OccurrenceSelector(
            occurrence = uiState.detectedOccurrence,
            onOccurrenceChange = { onEvent(MatchingLogicContract.UiEvent.OnDetectedOccurrenceChange(it)) },
            candidateCount = uiState.detectedSample?.candidateCount,
            noun = if (amount) OccurrenceNoun.AMOUNT else OccurrenceNoun.NUMBER,
        )
        NegateSwitch(
            negate = uiState.detectedNegate,
            onNegateChange = { onEvent(MatchingLogicContract.UiEvent.OnDetectedNegateChange(it)) },
        )
    }
}

/** The number input (hidden for Has any) and the optional currency/unit input. */
@Composable
private fun DetectedOperandInputs(
    uiState: MatchingLogicContract.UiState,
    amount: Boolean,
    onEvent: (MatchingLogicContract.UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (uiState.detectedComparator.needsValue) {
            val error = uiState.validationError?.asString()
            OutlinedTextField(
                value = uiState.detectedValue,
                onValueChange = { onEvent(MatchingLogicContract.UiEvent.OnDetectedValueChange(it)) },
                label = { Text(stringResource(R.string.matching_logic_number_label)) },
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            )
        }
        OutlinedTextField(
            value = uiState.detectedUnit,
            onValueChange = { onEvent(MatchingLogicContract.UiEvent.OnDetectedUnitChange(it)) },
            label = { Text(stringResource(R.string.matching_logic_detected_unit_label)) },
            placeholder = {
                Text(stringResource(if (amount) R.string.matching_logic_detected_unit_hint_amount else R.string.matching_logic_detected_unit_hint_number))
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGroup(label: String, modifier: Modifier = Modifier, chips: @Composable () -> Unit) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            chips()
        }
    }
}

/** The sample's title and content with the detector's candidates underlined, then the live match line. */
@Composable
private fun DetectedSampleSection(uiState: MatchingLogicContract.UiState, modifier: Modifier = Modifier) {
    val notification = uiState.sampleNotification
    val sample = uiState.detectedSample
    if (notification == null || sample == null) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.add_field_sample_text),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                notification.title?.takeIf { it.isNotBlank() }?.let {
                    UnderlinedText(text = it, spans = sample.titleSpans, style = MaterialTheme.typography.titleSmall)
                }
                notification.content?.takeIf { it.isNotBlank() }?.let {
                    UnderlinedText(text = it, spans = sample.contentSpans, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        DetectedMatchLine(uiState = uiState, sample = sample)
    }
}

@Composable
private fun UnderlinedText(text: String, spans: List<IntRange>, style: TextStyle, modifier: Modifier = Modifier) {
    val emphasis = SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    val annotated = remember(text, spans, emphasis) {
        buildAnnotatedString {
            append(text)
            spans.filter { it.first >= 0 && it.last < text.length }.forEach { addStyle(emphasis, it.first, it.last + 1) }
        }
    }
    Text(text = annotated, style = style, modifier = modifier)
}

/** "Matches: 612.40 EUR > 500", "Doesn't match: ..." or, with no candidate, "No amount found in this notification". */
@Composable
private fun DetectedMatchLine(uiState: MatchingLogicContract.UiState, sample: MatchingLogicContract.DetectedSample, modifier: Modifier = Modifier) {
    val compared = sample.comparedText
    if (compared == null) {
        val none = if (uiState.detectedDetector == ValueDetector.AMOUNT) R.string.matching_logic_detected_none_amount else R.string.matching_logic_detected_none_number
        PreviewRow(matches = false, text = stringResource(none), modifier = modifier)
        return
    }
    val matches = when (uiState.matchPreview) {
        null -> return
        MatchingLogicContract.MatchPreview.MATCHES -> true
        MatchingLogicContract.MatchPreview.DOES_NOT_MATCH -> false
    }
    val comparator = uiState.detectedComparator
    val text = if (comparator.needsValue) {
        val symbol = comparator.symbolRes()?.let { stringResource(it) }.orEmpty()
        stringResource(
            if (matches) R.string.matching_logic_detected_matches else R.string.matching_logic_detected_no_match,
            compared,
            symbol,
            uiState.detectedValue.trim(),
        )
    } else {
        stringResource(if (matches) R.string.matching_logic_detected_matches_has else R.string.matching_logic_detected_no_match_has, compared)
    }
    PreviewRow(matches = matches, text = text, modifier = modifier)
}

private fun ValueDetector.labelRes(): Int = when (this) {
    ValueDetector.AMOUNT -> R.string.condition_detected_amount
    ValueDetector.NUMBER -> R.string.condition_detected_number
}

private fun ValueComparator.chipLabelRes(): Int = when (this) {
    ValueComparator.IS_PRESENT -> R.string.matching_logic_detected_cmp_present
    ValueComparator.GREATER_THAN -> R.string.matching_logic_detected_cmp_gt
    ValueComparator.GREATER_OR_EQUAL -> R.string.matching_logic_detected_cmp_gte
    ValueComparator.LESS_THAN -> R.string.matching_logic_detected_cmp_lt
    ValueComparator.LESS_OR_EQUAL -> R.string.matching_logic_detected_cmp_lte
    else -> R.string.matching_logic_detected_cmp_eq
}

@Preview(showBackground = true)
@Composable
private fun DetectedValueModeContentPreview() {
    NotificappTheme { DetectedValueModeContentPreviewBody() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetectedValueModeContentDarkPreview() {
    NotificappTheme(darkTheme = true) { DetectedValueModeContentPreviewBody() }
}

@Composable
private fun DetectedValueModeContentPreviewBody() {
    val sample = Notification(
        id = "n",
        packageName = "com.bank",
        appName = "Bank",
        title = "Card payment", // i18n-ignore: preview sample
        content = "You spent €612.40 at MediaMarkt",
        rawContent = "",
        timestamp = 0L,
        utcOffsetMinutes = 0,
    )
    Column(modifier = Modifier.padding(16.dp)) {
        DetectedValueModeContent(
            uiState = MatchingLogicContract.UiState(
                conditionType = MatchingLogicContract.ConditionType.DETECTED_VALUE,
                detectedValue = "500",
                detectedUnit = "EUR",
                sampleNotification = sample,
                detectedSample = MatchingLogicContract.DetectedSample(contentSpans = listOf(10..16), comparedText = "612.40 EUR"),
                matchPreview = MatchingLogicContract.MatchPreview.MATCHES,
            ),
            onEvent = {},
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}
