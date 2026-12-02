package dev.gaferneira.notificapp.features.ruledetails.ui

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.SheetOptionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.AppIcon
import dev.gaferneira.notificapp.features.ruledetails.contract.RuleDetailsContract.NotificationPicker
import java.text.DateFormat
import java.util.Date

/**
 * "Test against a notification": the recent stored notifications from the apps the rule covers, newest
 * first, to pick the one to replay the rule against.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotificationPickerSheet(
    picker: NotificationPicker,
    onChoose: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NotificappTheme.tokens.colors.card,
    ) {
        NotificationPickerContent(picker = picker, onChoose = onChoose, onRetry = onRetry)
    }
}

@Composable
internal fun NotificationPickerContent(
    picker: NotificationPicker,
    onChoose: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = tokens.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        item(key = "title") {
            Column(modifier = Modifier.padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.sm)) {
                Text(
                    text = stringResource(R.string.rule_details_notification_picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.rule_details_notification_picker_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                )
            }
        }
        pickerBody(picker, formatter, onChoose, onRetry)
    }
}

/** The list part of the picker: spinner, failure with retry, empty message or the notification rows. */
private fun LazyListScope.pickerBody(
    picker: NotificationPicker,
    formatter: DateFormat,
    onChoose: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        picker.isLoading -> item(key = "loading") {
            Box(modifier = Modifier.fillMaxWidth().padding(NotificappTheme.tokens.spacing.xl), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        picker.failed -> item(key = "failed") {
            PickerMessage(
                message = stringResource(R.string.rule_details_notification_picker_error),
                actionLabel = stringResource(R.string.rule_details_retry),
                onAction = onRetry,
            )
        }
        picker.notifications.isEmpty() -> item(key = "empty") {
            Text(
                text = stringResource(R.string.rule_details_notification_picker_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = NotificappTheme.tokens.colors.textSecondary,
                modifier = Modifier.padding(NotificappTheme.tokens.spacing.md),
            )
        }
        else -> items(items = picker.notifications, key = { it.id }) { notification ->
            SheetOptionRow(
                leading = { AppIcon(packageName = notification.packageName, appName = notification.appName, size = NotificappTheme.tokens.sizes.appIcon) },
                title = notification.title?.takeIf { it.isNotBlank() } ?: notification.appName,
                supportingText = stringResource(
                    R.string.rule_details_notification_picker_supporting,
                    notification.appName,
                    formatter.format(Date(notification.timestamp)),
                ),
                onClick = { onChoose(notification.id) },
            )
        }
    }
}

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
