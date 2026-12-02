package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.literalKeyboardOptions
import dev.gaferneira.notificapp.features.ruleeditor.ui.components.rememberClearFocusKeyboardActions

@Composable
fun ContainsTextConfig(
    terms: String,
    ignoreCase: Boolean,
    onTermsChange: (String) -> Unit,
    onIgnoreCaseChange: (Boolean) -> Unit,
    error: UiText?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm),
    ) {
        SectionHeader(
            icon = Icons.Default.TextFields,
            title = stringResource(R.string.field_config_contains_section),
        )
        OutlinedTextField(
            value = terms,
            onValueChange = onTermsChange,
            label = { Text(stringResource(R.string.config_terms)) },
            placeholder = { Text(stringResource(R.string.config_terms_hint)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = literalKeyboardOptions(ImeAction.Done),
            keyboardActions = rememberClearFocusKeyboardActions(),
            isError = error != null,
            supportingText = { Text((error?.asString()) ?: stringResource(R.string.config_terms_supporting)) },
        )
        MatchCaseSwitch(ignoreCase = ignoreCase, onIgnoreCaseChange = onIgnoreCaseChange)
    }
}
