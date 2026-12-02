package dev.gaferneira.notificapp.features.databrowser.ui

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
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.CheckboxRow
import dev.gaferneira.notificapp.core.designsystem.component.FilterSectionTitle
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.preferences.DataSummaryMetric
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
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.xl)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.data_summary_customize_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = tokens.colors.textPrimary,
            modifier = Modifier
                .padding(bottom = tokens.spacing.sm)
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
            modifier = Modifier.padding(top = tokens.spacing.md),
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
            color = NotificappTheme.tokens.colors.textSecondary,
        )
    }
}
