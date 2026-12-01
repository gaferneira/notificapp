package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.HairlineDivider
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.mapping.ui
import dev.gaferneira.notificapp.features.insights.contract.ActionBreakdownUiState

/** Bottom sheet listing which rules produced the action results behind a number on the dashboard. */
@Composable
internal fun ActionBreakdownSheet(
    state: ActionBreakdownUiState,
    onRuleClick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InsightsSheet(title = actionBreakdownTitle(state), onDismiss = onDismiss, modifier = modifier) {
        ActionBreakdownBody(state = state, onRuleClick = onRuleClick)
    }
}

@Composable
private fun actionBreakdownTitle(state: ActionBreakdownUiState): String = state.type?.let { stringResource(it.ui().labelRes) } ?: stringResource(R.string.insights_action_sheet_title_all)

/** Title and rows, as the sheet shows them; kept apart so previews can render it without a sheet. */
@Composable
internal fun ActionBreakdownContent(state: ActionBreakdownUiState, onRuleClick: (String) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.fillMaxWidth().padding(bottom = tokens.spacing.lg), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Text(
            text = actionBreakdownTitle(state),
            style = MaterialTheme.typography.titleLarge,
            color = tokens.colors.textPrimary,
            modifier = Modifier.padding(horizontal = tokens.spacing.gutter),
        )
        ActionBreakdownBody(state = state, onRuleClick = onRuleClick)
    }
}

@Composable
private fun ColumnScope.ActionBreakdownBody(state: ActionBreakdownUiState, onRuleClick: (String) -> Unit) {
    val tokens = NotificappTheme.tokens
    val deletedLabel = stringResource(R.string.insights_deleted_rule)
    when {
        state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(tokens.spacing.xl))
        state.rows.isEmpty() -> Text(
            text = stringResource(R.string.insights_action_sheet_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textSecondary,
            modifier = Modifier.padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.lg),
        )
        else -> LazyColumn {
            itemsIndexed(state.rows, key = { _, row -> "${row.type}/${row.ruleId ?: row.ruleName}" }) { index, row ->
                if (index > 0) HairlineDivider(modifier = Modifier.padding(horizontal = tokens.spacing.cardPadding))
                val typeUi = row.type.ui()
                val counts = outcomeCountsText(
                    counts = row.counts,
                    // Per-type sheets already say which action in the title.
                    prefix = if (state.type == null) stringResource(typeUi.labelRes) else null,
                )
                InsightsRow(
                    title = row.ruleName,
                    annotatedSubtitle = if (row.ruleId == null) counts + AnnotatedString(" · $deletedLabel") else counts,
                    muted = row.ruleId == null,
                    icon = typeUi.icon.takeIf { state.type == null },
                    // Deleted rule (null id): history is still counted but there is nothing to open.
                    onClick = row.ruleId?.let { id -> { onRuleClick(id) } },
                )
            }
        }
    }
}
