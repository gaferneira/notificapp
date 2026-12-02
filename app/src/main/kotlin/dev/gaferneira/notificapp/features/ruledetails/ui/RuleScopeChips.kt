package dev.gaferneira.notificapp.features.ruledetails.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.MutableStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappStyles
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.AppIcon
import dev.gaferneira.notificapp.domain.model.RuleSummary.AppScope

/** Apps shown as chips before the rest collapses into a "+N more" chip. */
internal const val MAX_SCOPE_CHIPS = 6

/**
 * App scope of a rule as pills: "All apps" is a single pill; otherwise a label (Only these apps /
 * All apps except) followed by one pill per app (icon + name), at most [MAX_SCOPE_CHIPS] with the
 * remainder as a "+N more" pill. Label and pills share one wrapping row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleScopeChips(scope: AppScope, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val label = when (scope) {
        AppScope.AllApps -> R.string.rule_details_scope_all
        is AppScope.Only -> R.string.rule_details_scope_include
        is AppScope.Except -> R.string.rule_details_scope_exclude
    }
    val apps = scope.apps
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (apps.isEmpty()) {
            ScopeChip(text = stringResource(label)) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = null,
                    tint = tokens.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(tokens.sizes.iconSmall),
                )
            }
        } else {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.textSecondary,
            )
            apps.take(MAX_SCOPE_CHIPS).forEach { app ->
                ScopeChip(text = app.name.ifBlank { app.packageName }) {
                    AppIcon(packageName = app.packageName, appName = app.name, size = tokens.sizes.iconSmall)
                }
            }
            val hidden = apps.size - MAX_SCOPE_CHIPS
            if (hidden > 0) {
                ScopeChip(text = pluralStringResource(R.plurals.rule_details_scope_more_apps, hidden, hidden))
            }
        }
    }
}

/** Neutral pill with the same surface as the category [StatusPill]. */
@Composable
internal fun ScopeChip(
    text: String,
    contentColor: Color = NotificappTheme.tokens.colorScheme.onSurfaceVariant,
    leading: (@Composable () -> Unit)? = null,
) {
    val tokens = NotificappTheme.tokens
    val styleState = remember { MutableStyleState(null) }
    Row(
        modifier = Modifier.styleable(styleState, NotificappStyles.statusPillStyle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
    ) {
        leading?.invoke()
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
