package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SegmentedTabs
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.text.displayText
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.domain.model.ConditionCombinator
import dev.gaferneira.notificapp.domain.model.MatchingCondition
import dev.gaferneira.notificapp.domain.model.MatchingOperator
import dev.gaferneira.notificapp.domain.model.RuleCondition
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The "When" section showing target apps and configured conditions.
 *
 * @param targetApps Selected target apps (empty = all apps)
 * @param isIncludeMode When true, [targetApps] is an include-list; when false, exclude-list.
 * @param onAppsClick Called when the apps card is clicked
 * @param onAppScopeModeChanged Called when the include/exclude mode changes
 * @param conditions List of matching conditions
 * @param conditionLogic How [conditions] are combined (ALL/ANY). Meaningless with fewer than 2.
 * @param onRemoveCondition Called when a condition should be removed
 * @param onConditionClick Called when a condition card is clicked
 * @param onConditionLogicChanged Called when the ALL/ANY combinator changes
 */
@Composable
fun WhenSection(
    targetApps: ImmutableList<AppInfo>,
    isIncludeMode: Boolean,
    onAppsClick: () -> Unit,
    onAppScopeModeChanged: (Boolean) -> Unit,
    conditions: ImmutableList<RuleCondition>,
    conditionLogic: ConditionCombinator,
    onRemoveCondition: (String) -> Unit,
    onConditionClick: (String) -> Unit,
    onConditionLogicChanged: (ConditionCombinator) -> Unit,
    modifier: Modifier = Modifier,
    fieldNames: Map<String, String> = emptyMap(),
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm),
    ) {
        // Apps card (always shown, even if empty - shows "All apps" when empty)
        AppsCard(
            selectedApps = targetApps,
            isIncludeMode = isIncludeMode,
            onClick = onAppsClick,
            onAppScopeModeChanged = onAppScopeModeChanged,
        )

        // Combinator only makes sense with 2+ conditions to combine
        if (conditions.size > 1) {
            ConditionLogicToggle(
                conditionLogic = conditionLogic,
                onLogicChanged = onConditionLogicChanged,
            )
        }

        // Condition cards
        conditions.forEach { condition ->
            ConditionCard(
                condition = condition,
                fieldNames = fieldNames,
                onClick = { onConditionClick(condition.id) },
                onRemove = { onRemoveCondition(condition.id) },
            )
        }
    }
}

@Composable
private fun ConditionLogicToggle(
    conditionLogic: ConditionCombinator,
    onLogicChanged: (ConditionCombinator) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = tokens.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.when_match_label),
            style = MaterialTheme.typography.labelMedium,
            color = tokens.colors.textSecondary,
        )
        Spacer(modifier = Modifier.width(tokens.spacing.md))
        SegmentedTabs(
            labels = listOf(stringResource(R.string.when_match_all), stringResource(R.string.when_match_any)),
            selectedIndex = if (conditionLogic == ConditionCombinator.ALL) 0 else 1,
            onSelect = { onLogicChanged(if (it == 0) ConditionCombinator.ALL else ConditionCombinator.ANY) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AppsCard(
    selectedApps: ImmutableList<AppInfo>,
    isIncludeMode: Boolean,
    onClick: () -> Unit,
    onAppScopeModeChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chooseAppsLabel = stringResource(R.string.rule_editor_a11y_choose_apps)
    NotificappCard(
        modifier = modifier
            .clip(RoundedCornerShape(NotificappTheme.tokens.radius.card))
            .clickable(onClickLabel = chooseAppsLabel, role = Role.Button, onClick = onClick),
    ) {
        val displayText = resolveAppsDisplayText(selectedApps, isIncludeMode)
        AppsCardLabel(displayText = displayText, modifier = Modifier.fillMaxWidth())
        if (selectedApps.isNotEmpty()) {
            Spacer(Modifier.height(NotificappTheme.tokens.spacing.sm))
            AppScopeModeToggle(isIncludeMode = isIncludeMode, onModeChanged = onAppScopeModeChanged)
        }
    }
}

@Composable
private fun resolveAppsDisplayText(
    selectedApps: ImmutableList<AppInfo>,
    isIncludeMode: Boolean,
): String = when {
    selectedApps.isEmpty() -> stringResource(R.string.when_apps_all)
    !isIncludeMode -> stringResource(
        R.string.when_apps_all_except,
        if (selectedApps.size == 1) selectedApps.first().name else "${selectedApps.size}",
    )
    selectedApps.size == 1 -> selectedApps.first().name
    else -> pluralStringResource(R.plurals.rule_editor_app_picker_selected, selectedApps.size, selectedApps.size)
}

@Composable
private fun AppsCardLabel(
    displayText: String,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        modifier = modifier,
    ) {
        IconBadge(icon = Icons.Default.Apps, iconTint = tokens.colorScheme.primary, iconSize = tokens.sizes.icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.when_apps_header),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = tokens.colors.textSecondary,
            modifier = Modifier.size(tokens.sizes.iconSmall),
        )
    }
}

@Composable
private fun AppScopeModeToggle(
    isIncludeMode: Boolean,
    onModeChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedTabs(
        labels = listOf(
            stringResource(R.string.when_apps_only_these),
            stringResource(R.string.when_apps_all_except_these),
        ),
        selectedIndex = if (isIncludeMode) 0 else 1,
        onSelect = { onModeChanged(it == 0) },
        modifier = modifier,
    )
}

@Composable
private fun ConditionCard(
    condition: RuleCondition,
    fieldNames: Map<String, String>,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val conditionText = condition.displayText(fieldNames)
    val editLabel = stringResource(R.string.rule_editor_a11y_edit_condition)
    val removeDescription = stringResource(R.string.rule_editor_a11y_remove_condition, conditionText)
    NotificappCard(
        modifier = modifier
            .clip(RoundedCornerShape(tokens.radius.card))
            .clickable(onClickLabel = editLabel, role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConditionCardLabel(text = conditionText, modifier = Modifier.weight(1f))

            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = removeDescription,
                    tint = tokens.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun ConditionCardLabel(text: String, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        modifier = modifier,
    ) {
        IconBadge(
            icon = Icons.Default.Notifications,
            iconTint = tokens.colorScheme.primary,
            iconSize = tokens.sizes.icon,
        )
        Column {
            Text(
                text = stringResource(R.string.when_condition_header),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tokens.colors.textPrimary,
            )
        }
    }
}

@Preview(showBackground = true, name = "WhenSection Light")
@Preview(showBackground = true, name = "WhenSection Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WhenSectionPreview() {
    NotificappTheme {
        WhenSection(
            targetApps = persistentListOf(
                AppInfo("com.swish", "Swish"),
                AppInfo("com.bank", "Bank App"),
            ),
            isIncludeMode = true,
            onAppScopeModeChanged = {},
            conditions = persistentListOf(
                RuleCondition.ContentMatchCondition(
                    id = "1",
                    condition = MatchingCondition.TEXT_CONTENT,
                    operator = MatchingOperator.CONTAINS,
                    values = listOf("purchase"),
                ),
                RuleCondition.ContentMatchCondition(
                    id = "2",
                    condition = MatchingCondition.TITLE,
                    operator = MatchingOperator.EQUALS,
                    values = listOf("Payment received"),
                ),
            ),
            conditionLogic = ConditionCombinator.ALL,
            onAppsClick = {},
            onRemoveCondition = {},
            onConditionClick = {},
            onConditionLogicChanged = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WhenSectionEmptyPreview() {
    NotificappTheme {
        WhenSection(
            targetApps = persistentListOf(),
            isIncludeMode = true,
            onAppScopeModeChanged = {},
            conditions = persistentListOf(),
            conditionLogic = ConditionCombinator.ALL,
            onAppsClick = {},
            onRemoveCondition = {},
            onConditionClick = {},
            onConditionLogicChanged = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WhenSectionAllAppsPreview() {
    NotificappTheme {
        WhenSection(
            targetApps = persistentListOf(),
            isIncludeMode = true,
            onAppScopeModeChanged = {},
            conditions = persistentListOf(
                RuleCondition.ContentMatchCondition(
                    id = "1",
                    condition = MatchingCondition.TEXT_CONTENT,
                    operator = MatchingOperator.CONTAINS,
                    values = listOf("delivery"),
                ),
            ),
            conditionLogic = ConditionCombinator.ALL,
            onAppsClick = {},
            onRemoveCondition = {},
            onConditionClick = {},
            onConditionLogicChanged = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}
