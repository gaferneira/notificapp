package dev.gaferneira.notificapp.features.ruletemplates.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.HairlineDivider
import dev.gaferneira.notificapp.core.designsystem.component.QuickFilterChip
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplates

/** Back arrow and the gallery title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RuleTemplatesTopBar(onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = stringResource(R.string.templates_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
    )
}

/** Single-select category filter; "All" (null) first. Kept outside the list so it never scrolls away. */
@Composable
internal fun CategoryFilterRow(
    categories: List<String>,
    selected: String?,
    onSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NotificappTheme.tokens.spacing
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "all") {
            QuickFilterChip(
                label = stringResource(R.string.templates_filter_all),
                selected = selected == null,
                onClick = { onSelected(null) },
                role = Role.RadioButton,
            )
        }
        items(items = categories, key = { it }) { category ->
            QuickFilterChip(
                label = RuleTemplates.categoryLabelRes(category)?.let { stringResource(it) } ?: category,
                selected = selected == category,
                onClick = { onSelected(category) },
                role = Role.RadioButton,
            )
        }
    }
}

/** Always-visible escape hatch for people who know what they want, visually secondary to the templates. */
@Composable
internal fun StartFromScratchBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HairlineDivider()
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(tokens.spacing.gutter)
                .heightIn(min = tokens.sizes.minTouchTarget),
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(tokens.sizes.iconSmall))
            Text(
                text = stringResource(R.string.home_create_rule_from_scratch),
                modifier = Modifier.padding(start = tokens.spacing.sm),
            )
        }
    }
}
