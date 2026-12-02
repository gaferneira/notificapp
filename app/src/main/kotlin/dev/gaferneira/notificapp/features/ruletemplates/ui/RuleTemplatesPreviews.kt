package dev.gaferneira.notificapp.features.ruletemplates.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplates
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplateItem
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesUiState
import kotlinx.collections.immutable.toImmutableList

@Composable
private fun ContentPreview(selectedCategory: String? = null) {
    NotificappTheme {
        RuleTemplatesContent(
            uiState = RuleTemplatesUiState(
                categories = RuleTemplates.all.map { it.category }.distinct().toImmutableList(),
                selectedCategory = selectedCategory,
                templates = RuleTemplates.all
                    .filter { selectedCategory == null || it.category == selectedCategory }
                    .mapIndexed { index, info -> RuleTemplateItem(info = info, matchCount = if (index == 0) 12 else null, isAdded = index == 1) }
                    .toImmutableList(),
            ),
            onEvent = {},
            navigateBack = {},
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Large font", showBackground = true, fontScale = 1.6f)
@Composable
private fun RuleTemplatesPreview() = ContentPreview()

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RuleTemplatesCategoryPreview() = ContentPreview(selectedCategory = RuleTemplates.all.first().category)
