package dev.gaferneira.notificapp.features.ruleeditor.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.features.ruleeditor.domain.BacktestMatch
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.ExtractedField
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.NotificationPreviewCard
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Bottom sheet showing the results of testing a draft rule against captured notification
 * history ("Test against history"). Purely a preview: no data was persisted to produce it.
 *
 * @param results Notifications the draft rule matched, with their extracted field values
 * @param testedCount Total number of historical notifications the rule was tested against
 * @param fields The draft rule's extraction fields, used to resolve field names for display
 * @param onDismiss Called when the sheet should be dismissed
 * @param modifier Modifier for the bottom sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BacktestResultsBottomSheet(
    results: List<BacktestMatch>,
    testedCount: Int,
    fields: ImmutableList<RuleField>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        modifier = modifier
            .statusBarsPadding()
            .fillMaxHeight(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        BacktestResultsContent(results = results, testedCount = testedCount, fields = fields)
    }
}

@Composable
private fun BacktestResultsContent(
    results: List<BacktestMatch>,
    testedCount: Int,
    fields: ImmutableList<RuleField>,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = tokens.spacing.xl)) {
        Text(
            text = stringResource(R.string.backtest_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = tokens.colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )

        BacktestSummary(resultCount = results.size, testedCount = testedCount)

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            items(results) { result ->
                BacktestResultCard(
                    result = result,
                    fields = fields,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = NotificappTheme.tokens.spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun BacktestSummary(resultCount: Int, testedCount: Int, modifier: Modifier = Modifier) {
    val summary = if (resultCount == 0) {
        pluralStringResource(R.plurals.backtest_summary_none, testedCount, testedCount)
    } else {
        pluralStringResource(R.plurals.backtest_summary_matched, testedCount, resultCount, testedCount)
    }
    Text(
        text = summary,
        style = MaterialTheme.typography.bodyMedium,
        color = NotificappTheme.tokens.colors.textSecondary,
        modifier = modifier.padding(top = NotificappTheme.tokens.spacing.sm, bottom = NotificappTheme.tokens.spacing.lg),
    )
}

@Composable
private fun BacktestResultCard(
    result: BacktestMatch,
    fields: ImmutableList<RuleField>,
    modifier: Modifier = Modifier,
) {
    val extractedFields = remember(fields, result.extractedData) {
        fields.mapNotNull { field ->
            result.extractedData[field.id]?.let { value -> ExtractedField(field.name, value) }
        }
    }
    NotificationPreviewCard(
        appName = result.notification.appName,
        title = result.notification.title,
        content = result.notification.content,
        extractedFields = extractedFields,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun BacktestResultsContentPreview() {
    NotificappTheme {
        BacktestResultsContent(
            results = emptyList(),
            testedCount = 12,
            fields = persistentListOf(),
            modifier = Modifier.verticalScroll(rememberScrollState()),
        )
    }
}
