package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata

import android.content.res.Configuration
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.RuleField.ExtractionMethod
import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract.MethodProposal
import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract.MethodType
import dev.gaferneira.notificapp.features.ruleeditor.contract.AddFieldContract.SampleToken

/**
 * The notification sample, where the user taps the value to extract. Tapping selects the token under
 * the finger; detected values are also offered as chips and as TalkBack custom actions so no precise
 * touch is needed. The currently extracted value (when known) is highlighted.
 */
@Composable
internal fun SampleSection(
    sampleText: String,
    tokens: List<SampleToken>,
    proposals: List<MethodProposal>,
    currentMethod: ExtractionMethod,
    highlightStart: Int,
    highlightEnd: Int,
    onTokenSelected: (SampleToken) -> Unit,
    onProposalSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
        if (tokens.isNotEmpty()) {
            Text(
                text = stringResource(R.string.add_field_tap_hint),
                style = MaterialTheme.typography.labelMedium,
                color = NotificappTheme.tokens.colorScheme.primary,
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NotificappTheme.tokens.colors.tile,
            shape = RoundedCornerShape(NotificappTheme.tokens.radius.tile),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(NotificappTheme.tokens.spacing.md)) {
                Text(
                    text = stringResource(R.string.add_field_sample_text),
                    style = MaterialTheme.typography.labelSmall,
                    color = NotificappTheme.tokens.colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(NotificappTheme.tokens.spacing.xs))
                TappableSample(
                    text = sampleText,
                    tokens = tokens,
                    highlightStart = highlightStart,
                    highlightEnd = highlightEnd,
                    onTokenSelected = onTokenSelected,
                )
            }
        }

        DetectedValues(
            detected = tokens.filter { it.isDetected },
            highlightStart = highlightStart,
            highlightEnd = highlightEnd,
            onTokenSelected = onTokenSelected,
        )
        OtherWays(proposals = proposals, currentMethod = currentMethod, onProposalSelected = onProposalSelected)
    }
}

/** Detected values as chips: a no-precision way to pick a token, with a spoken description. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedValues(
    detected: List<SampleToken>,
    highlightStart: Int,
    highlightEnd: Int,
    onTokenSelected: (SampleToken) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (detected.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
        Text(
            text = stringResource(R.string.add_field_detected),
            style = MaterialTheme.typography.labelSmall,
            color = NotificappTheme.tokens.colors.textSecondary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm), verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs)) {
            detected.forEach { token ->
                val description = stringResource(R.string.add_field_pick_value, token.text)
                QuickFilterChip(
                    selected = highlightStart == token.start && highlightEnd == token.end,
                    onClick = { onTokenSelected(token) },
                    label = token.text,
                    modifier = Modifier.semantics { contentDescription = description },
                )
            }
        }
    }
}

/** The other verified ways to extract the tapped value; the one in use is selected. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OtherWays(
    proposals: List<MethodProposal>,
    currentMethod: ExtractionMethod,
    onProposalSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (proposals.size < 2) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
        Text(
            text = stringResource(R.string.add_field_other_ways),
            style = MaterialTheme.typography.labelSmall,
            color = NotificappTheme.tokens.colors.textSecondary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm), verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.xs)) {
            proposals.forEachIndexed { index, proposal ->
                val description = proposal.method.fullDescription()
                QuickFilterChip(
                    selected = proposal.method == currentMethod,
                    onClick = { onProposalSelected(index) },
                    label = proposal.method.proposalLabel(),
                    modifier = Modifier.semantics { description?.let { contentDescription = it } },
                )
            }
        }
    }
}

@Composable
private fun TappableSample(
    text: String,
    tokens: List<SampleToken>,
    highlightStart: Int,
    highlightEnd: Int,
    onTokenSelected: (SampleToken) -> Unit,
    modifier: Modifier = Modifier,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val highlight = SpanStyle(
        color = NotificappTheme.tokens.colorScheme.onPrimaryContainer,
        fontWeight = FontWeight.Bold,
        background = NotificappTheme.tokens.colorScheme.primaryContainer,
    )
    val annotated = remember(text, tokens, highlightStart, highlightEnd, highlight) {
        buildAnnotatedString {
            append(text)
            tokens.filter { it.isDetected }.forEach { addStyle(SpanStyle(textDecoration = TextDecoration.Underline), it.start, it.end) }
            if (highlightStart >= 0 && highlightEnd > highlightStart && highlightEnd <= text.length) {
                addStyle(highlight, highlightStart, highlightEnd)
            }
        }
    }
    val pickDescriptions = tokens.map { it to stringResource(R.string.add_field_pick_value, it.text) }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        onTextLayout = { layout = it },
        modifier = modifier
            .pointerInput(tokens) {
                detectTapGestures { position ->
                    val result = layout ?: return@detectTapGestures
                    val offset = result.getOffsetForPosition(position)
                    val token = tokens.firstOrNull { offset >= it.start && offset < it.end }
                        ?: tokens.firstOrNull { offset == it.end }
                    token?.let(onTokenSelected)
                }
            }
            .semantics {
                customActions = pickDescriptions.map { (token, label) ->
                    CustomAccessibilityAction(label) {
                        onTokenSelected(token)
                        true
                    }
                }
            },
    )
}

/** Short, localized label of a proposal; line breaks in anchors are shown as a return arrow. */
@Composable
private fun ExtractionMethod.proposalLabel(): String = when (this) {
    is ExtractionMethod.TextBetweenAnchors -> stringResource(R.string.add_field_option_between, startAnchor.visible(), endAnchor.visible())
    is ExtractionMethod.TextAfterKeyword -> stringResource(R.string.add_field_option_after, keyword.visible())
    is ExtractionMethod.TextBeforeKeyword -> stringResource(R.string.add_field_option_before, keyword.visible())
    is ExtractionMethod.LineExtraction -> stringResource(R.string.add_field_option_line, lineNumber)
    is ExtractionMethod.RegexPattern -> stringResource(R.string.add_field_option_regex, pattern.compact())
    else -> stringResource(MethodType.of(this).displayNameRes)
}

/** The untruncated regex, used as the chip's content description. */
@Composable
private fun ExtractionMethod.fullDescription(): String? = (this as? ExtractionMethod.RegexPattern)?.let { stringResource(R.string.add_field_option_regex, it.pattern) }

private const val REGEX_LABEL_MAX = 24

private fun String.compact(): String = if (length <= REGEX_LABEL_MAX) this else take(REGEX_LABEL_MAX - 1) + "…"

private fun String.visible(): String = replace("\r\n", "↵").replace('\n', '↵').replace('\r', '↵')

@Preview(showBackground = true)
@Composable
private fun SampleSectionPreview() {
    NotificappTheme { SampleSectionPreviewContent() }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SampleSectionDarkPreview() {
    NotificappTheme(darkTheme = true) { SampleSectionPreviewContent() }
}

@Composable
private fun SampleSectionPreviewContent() {
    val between = ExtractionMethod.TextBetweenAnchors("at ", ".")
    Column(modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg), horizontalAlignment = Alignment.Start) {
        SampleSection(
            sampleText = "You spent €612.40 at MediaMarkt. Balance: €1,234.56",
            tokens = listOf(
                SampleToken(start = 10, end = 17, text = "€612.40", isDetected = true),
                SampleToken(start = 21, end = 31, text = "MediaMarkt", isDetected = false), // i18n-ignore: preview sample
                SampleToken(start = 42, end = 51, text = "€1,234.56", isDetected = true),
            ),
            proposals = listOf(
                MethodProposal(between, RuleField.FieldType.STRING),
                MethodProposal(ExtractionMethod.RegexPattern("at (\\S+)\\."), RuleField.FieldType.STRING), // i18n-ignore: preview sample
            ),
            currentMethod = between,
            highlightStart = 21,
            highlightEnd = 31,
            onTokenSelected = {},
            onProposalSelected = {},
        )
    }
}
