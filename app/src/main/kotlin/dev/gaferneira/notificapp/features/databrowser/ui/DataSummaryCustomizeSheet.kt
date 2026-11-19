package dev.gaferneira.notificapp.features.databrowser.ui

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.components.CheckboxRow
import dev.gaferneira.notificapp.core.ui.components.FilterSectionTitle
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
import dev.gaferneira.notificapp.domain.model.preferences.DataSummarySettings
import dev.gaferneira.notificapp.features.databrowser.contract.SummaryFieldOption

/**
 * Bottom sheet customizing the summary: which fields of the filtered rule it covers (only offered while
 * exactly one rule is filtered; saved per rule) and which metrics it shows (saved globally). Each tap is
 * saved at once, so there is nothing to apply; the last checked entry of a group cannot be unchecked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSummaryCustomizeSheet(
    metrics: Set<DataSummaryMetric>,
    fieldOptions: List<SummaryFieldOption>,
    onToggleMetric: (DataSummaryMetric) -> Unit,
    onToggleField: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
    ) {
        DataSummaryCustomizeContent(
            metrics = metrics,
            fieldOptions = fieldOptions,
            onToggleMetric = onToggleMetric,
            onToggleField = onToggleField,
            onDone = onDismiss,
        )
    }
}

@Composable
internal fun DataSummaryCustomizeContent(
    metrics: Set<DataSummaryMetric>,
    fieldOptions: List<SummaryFieldOption>,
    onToggleMetric: (DataSummaryMetric) -> Unit,
    onToggleField: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.data_summary_customize_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .semantics { heading() },
        )
        if (fieldOptions.isNotEmpty()) {
            val selectedCount = fieldOptions.count { it.selected }
            SectionHeader(title = R.string.data_summary_customize_fields, hint = R.string.data_summary_customize_fields_hint)
            fieldOptions.forEach { option ->
                CheckboxRow(
                    label = option.name,
                    checked = option.selected,
                    onCheckedChange = { onToggleField(option.name) },
                    enabled = !(option.selected && selectedCount == 1),
                )
            }
        }
        SectionHeader(
            title = R.string.data_summary_customize_metrics,
            hint = R.string.data_summary_customize_metrics_hint,
            modifier = Modifier.padding(top = 12.dp),
        )
        DataSummaryMetric.entries.forEach { metric ->
            CheckboxRow(
                label = stringResource(metric.labelRes()),
                checked = metric in metrics,
                onCheckedChange = { onToggleMetric(metric) },
                enabled = !(metric in metrics && metrics.size == 1),
            )
        }
        TextButton(onClick = onDone, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.data_summary_customize_done))
        }
    }
}

@Composable
private fun SectionHeader(@StringRes title: Int, @StringRes hint: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        FilterSectionTitle(text = stringResource(title))
        Text(
            text = stringResource(hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val previewFieldOptions = listOf(
    SummaryFieldOption("Merchant", RuleField.FieldType.STRING, selected = true),
    SummaryFieldOption("Amount", RuleField.FieldType.CURRENCY, selected = true),
    SummaryFieldOption("Distance", RuleField.FieldType.NUMBER, selected = false),
)

@Preview(showBackground = true)
@Composable
private fun DataSummaryCustomizeContentPreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) {
        DataSummaryCustomizeContent(
            metrics = DataSummarySettings.DEFAULT_METRICS,
            fieldOptions = previewFieldOptions,
            onToggleMetric = {},
            onToggleField = {},
            onDone = {},
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 2f)
@Composable
private fun DataSummaryCustomizeContentLargeFontDarkPreview() {
    NotificappTheme(darkTheme = true, dynamicColor = false) {
        DataSummaryCustomizeContent(
            metrics = setOf(DataSummaryMetric.SUM),
            fieldOptions = emptyList(),
            onToggleMetric = {},
            onToggleField = {},
            onDone = {},
        )
    }
}
