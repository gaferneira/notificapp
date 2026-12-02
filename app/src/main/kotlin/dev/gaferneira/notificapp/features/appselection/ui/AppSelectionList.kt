package dev.gaferneira.notificapp.features.appselection.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.GroupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowBackground
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowBorder
import dev.gaferneira.notificapp.core.designsystem.component.groupedRowPosition
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.components.AppIcon
import dev.gaferneira.notificapp.domain.model.AppCategoryKey
import dev.gaferneira.notificapp.domain.model.AppInfo
import kotlinx.collections.immutable.ImmutableList

/** The apps as one grouped card: lazy rows that join their corners and hairline dividers. */
@Composable
internal fun AppList(
    apps: ImmutableList<AppInfo>,
    selectedPackages: Set<String>,
    onAppToggled: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = tokens.spacing.lg),
    ) {
        itemsIndexed(items = apps, key = { _, app -> app.packageName }) { index, app ->
            AppRow(
                app = app,
                isSelected = app.packageName in selectedPackages,
                position = groupedRowPosition(hasRowAbove = index > 0, hasRowBelow = index < apps.lastIndex),
                onToggled = { onAppToggled(app.packageName, it) },
            )
        }
    }
}

/**
 * One app: icon | name and category | checkbox. The whole row is a single toggleable checkbox for
 * accessibility (it merges the label, so the app's name is part of the checkable node); the visual
 * checkbox has no click handler of its own.
 */
@Composable
internal fun AppRow(
    app: AppInfo,
    isSelected: Boolean,
    position: GroupedRowPosition,
    onToggled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .groupedRowBackground(position)
            .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = onToggled)
            .groupedRowBorder(position)
            .heightIn(min = tokens.sizes.minTouchTarget + tokens.spacing.md)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(packageName = app.packageName, appName = app.name, size = tokens.sizes.iconBadge)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            app.category?.let(::categoryLabelRes)?.let { labelRes ->
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Checkbox(checked = isSelected, onCheckedChange = null)
    }
}

@StringRes
internal fun categoryLabelRes(categoryKey: String): Int? = when (categoryKey) {
    AppCategoryKey.EMAIL -> R.string.app_selection_category_email
    AppCategoryKey.MESSAGING -> R.string.app_selection_category_messaging
    AppCategoryKey.FINANCIAL -> R.string.app_selection_category_financial
    AppCategoryKey.SHOPPING -> R.string.app_selection_category_shopping
    AppCategoryKey.TRANSPORT -> R.string.app_selection_category_transport
    else -> null
}
