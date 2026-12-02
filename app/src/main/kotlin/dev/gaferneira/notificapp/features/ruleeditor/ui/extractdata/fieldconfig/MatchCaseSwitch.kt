package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** "Match case" switch shared by the text-matching methods; off means case is ignored. */
@Composable
fun MatchCaseSwitch(
    ignoreCase: Boolean,
    onIgnoreCaseChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = NotificappTheme.tokens.sizes.minTouchTarget)
            .toggleable(value = !ignoreCase, role = Role.Switch, onValueChange = { onIgnoreCaseChange(!it) }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.config_match_case),
            style = MaterialTheme.typography.bodyLarge,
            color = NotificappTheme.tokens.colors.textPrimary,
        )
        Switch(checked = !ignoreCase, onCheckedChange = null)
    }
}
