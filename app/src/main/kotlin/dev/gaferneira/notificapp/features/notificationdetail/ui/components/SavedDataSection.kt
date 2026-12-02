package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.notificationdetail.contract.NotificationDetailContract.SavedField
import dev.gaferneira.notificapp.features.notificationdetail.ui.NotificationDetailTestTags

/** Every field the rules saved, once. Two rules saving different values under one name show both, with the rule. */
@Composable
internal fun SavedDataSection(fields: List<SavedField>, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier.testTag(NotificationDetailTestTags.SAVED_DATA),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap),
    ) {
        SectionHeader(title = stringResource(R.string.notification_detail_saved_data_title))
        GroupedListCard(items = fields) { field -> SavedFieldRow(field) }
    }
}

@Composable
private fun SavedFieldRow(field: SavedField) {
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
        field.values.forEach { value ->
            SelectionContainer {
                Column {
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
        }
    }
}
