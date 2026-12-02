package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material3.CircularProgressIndicator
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
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.component.SheetOptionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.RuleChoice
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.RulePicker

/**
 * "Check a rule": every rule, those that apply to this notification's app first, to pick the one to
 * replay against the notification.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RulePickerSheet(
    picker: RulePicker,
    appName: String,
    onChoose: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NotificappTheme.tokens.colors.card,
    ) {
        RulePickerContent(picker = picker, appName = appName, onChoose = onChoose, onRetry = onRetry)
    }
}

@Composable
internal fun RulePickerContent(
    picker: RulePicker,
    appName: String,
    onChoose: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val applies = picker.rules.filter { it.appliesToApp }
    val others = picker.rules.filterNot { it.appliesToApp }
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = tokens.spacing.sm, vertical = tokens.spacing.none),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        item(key = "title") {
            Text(
                text = stringResource(R.string.notification_detail_rule_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
                modifier = Modifier
                    .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.sm)
                    .semantics { heading() },
            )
        }
        when {
            picker.isLoading -> item(key = "loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(tokens.spacing.xl), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            picker.failed -> item(key = "failed") {
                PickerMessage(stringResource(R.string.notification_detail_rule_picker_error), stringResource(R.string.notification_detail_retry), onRetry)
            }
            picker.rules.isEmpty() -> item(key = "empty") {
                Text(
                    text = stringResource(R.string.notification_detail_rule_picker_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                    modifier = Modifier.padding(tokens.spacing.md),
                )
            }
            else -> {
                ruleSection(R.string.notification_detail_rule_picker_applies, appName, applies, onChoose)
                ruleSection(R.string.notification_detail_rule_picker_others, null, others, onChoose)
            }
        }
    }
}

private fun LazyListScope.ruleSection(
    @StringRes titleRes: Int,
    appName: String?,
    rules: List<RuleChoice>,
    onChoose: (String) -> Unit,
) {
    if (rules.isEmpty()) return
    item(key = "header-$titleRes") {
        val title = if (appName != null) stringResource(titleRes, appName) else stringResource(titleRes)
        SectionHeader(
            title = title,
            modifier = Modifier.padding(horizontal = NotificappTheme.tokens.spacing.md, vertical = NotificappTheme.tokens.spacing.sm),
        )
    }
    items(items = rules, key = { it.id }) { rule ->
        SheetOptionRow(
            icon = Icons.Outlined.Rule,
            title = rule.name,
            supportingText = rule.statusText(),
            onClick = { onChoose(rule.id) },
        )
    }
}

@Composable
private fun RuleChoice.statusText(): String = stringResource(
    when {
        !isActive -> R.string.notification_detail_rule_picker_status_off
        isDryRun -> R.string.notification_detail_rule_picker_status_dry_run
        else -> R.string.notification_detail_rule_picker_status_on
    },
)

@Composable
private fun PickerMessage(message: String, actionLabel: String, onAction: () -> Unit) {
    val tokens = NotificappTheme.tokens
    Box(modifier = Modifier.fillMaxWidth().padding(tokens.spacing.md), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textSecondary)
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
