@file:Suppress("MatchingDeclarationName") // Compose component file; the sheet shares the file with its small option type

package dev.gaferneira.notificapp.core.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.SheetOptionRow
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** Where the create-rule sheet sends the user. */
enum class CreateRuleOption { Scratch, Template, Notification }

/**
 * The center "+" sheet: the single entry point into rule creation (from scratch, from a
 * template, or from a notification picked in the Inbox).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRuleSheet(
    onOptionSelected: (CreateRuleOption) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NotificappTheme.tokens.colors.card,
    ) {
        CreateRuleSheetContent(onOptionSelected = onOptionSelected)
    }
}

@Composable
private fun CreateRuleSheetContent(onOptionSelected: (CreateRuleOption) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier
            .padding(horizontal = tokens.spacing.sm)
            .padding(bottom = tokens.spacing.lg)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.create_rule_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = tokens.colors.textPrimary,
            modifier = Modifier
                .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.sm)
                .semantics { heading() },
        )
        SheetOptionRow(
            icon = Icons.Outlined.Edit,
            title = stringResource(R.string.create_rule_option_scratch_title),
            supportingText = stringResource(R.string.create_rule_option_scratch_body),
            onClick = { onOptionSelected(CreateRuleOption.Scratch) },
        )
        SheetOptionRow(
            icon = Icons.Outlined.AutoAwesome,
            title = stringResource(R.string.create_rule_option_template_title),
            supportingText = stringResource(R.string.create_rule_option_template_body),
            onClick = { onOptionSelected(CreateRuleOption.Template) },
        )
        SheetOptionRow(
            icon = Icons.Outlined.Notifications,
            title = stringResource(R.string.create_rule_option_notification_title),
            supportingText = stringResource(R.string.create_rule_option_notification_body),
            onClick = { onOptionSelected(CreateRuleOption.Notification) },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CreateRuleSheetContentPreview() {
    NotificappTheme { CreateRuleSheetContent(onOptionSelected = {}) }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CreateRuleSheetContentPreviewDark() {
    NotificappTheme { CreateRuleSheetContent(onOptionSelected = {}) }
}
