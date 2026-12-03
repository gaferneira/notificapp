package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.SavedField
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.SavedValue
import dev.gaferneira.notificapp.features.notificationdetail.ui.NotificationDetailTestTags

/**
 * Every field the rules saved, once. Two rules saving different values under one name show both, with the rule.
 * A value saved by a live rule is a button: tap opens that rule's data in the Data browser, long-press copies the value.
 */
@Composable
internal fun SavedDataSection(
    fields: List<SavedField>,
    onOpenData: (ruleId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier.testTag(NotificationDetailTestTags.SAVED_DATA),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap),
    ) {
        SectionHeader(title = stringResource(R.string.notification_detail_saved_data_title))
        GroupedListCard(items = fields) { field -> SavedFieldRow(field, onOpenData) }
    }
}

@Composable
private fun SavedFieldRow(field: SavedField, onOpenData: (String) -> Unit) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = Modifier.padding(tokens.spacing.cardPadding),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xxs),
    ) {
        Text(
            text = field.name,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.colors.textSecondary,
        )
        field.values.forEach { value -> SavedValueRow(value, onOpenData) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedValueRow(value: SavedValue, onOpenData: (String) -> Unit) {
    val tokens = NotificappTheme.tokens
    val clipboard = LocalClipboardManager.current
    val ruleId = value.ruleId
    val content: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = value.text,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textPrimary,
            )
            value.ruleName?.let { rule ->
                Text(
                    text = stringResource(R.string.notification_detail_saved_value_from, rule),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.textMuted,
                )
            }
        }
    }
    if (ruleId == null) {
        // Rule deleted: nothing to open, keep plain text selection.
        SelectionContainer { content() }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.notification_detail_saved_value_open_label),
                onClick = { onOpenData(ruleId) },
                onLongClickLabel = stringResource(R.string.notification_detail_saved_value_copy_label),
                onLongClick = { clipboard.setText(AnnotatedString(value.text)) },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) { content() }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.colors.textSecondary,
            modifier = Modifier.size(tokens.sizes.iconSmall),
        )
    }
}
