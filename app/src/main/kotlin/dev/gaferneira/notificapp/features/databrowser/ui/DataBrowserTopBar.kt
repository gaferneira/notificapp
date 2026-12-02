@file:Suppress("MatchingDeclarationName") // the top bar composable shares its file with the small menu-state holder

package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataSort
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.features.databrowser.contract.DataViewMode
import dev.gaferneira.notificapp.features.databrowser.contract.RECORD_SORT_OPTIONS

/** What the overflow menu needs: the current sort and layout, and whether the layout can be switched. */
internal data class DataMenuState(
    val sort: DataSort,
    val viewMode: DataViewMode,
    val supportsTable: Boolean,
)

/** "Extracted data" with a back arrow, the filter button (badged with the active filter count), export and the overflow menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DataBrowserTopBar(
    isExporting: Boolean,
    activeFilterCount: Int,
    menu: DataMenuState,
    onBack: () -> Unit,
    onFilterClick: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onSort: (DataSort) -> Unit,
    onViewMode: (DataViewMode) -> Unit,
    onBulkDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = stringResource(R.string.data_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.data_back_cd))
            }
        },
        actions = {
            FilterAction(activeFilterCount = activeFilterCount, onClick = onFilterClick)
            ExportAction(isExporting = isExporting, onExport = onExport)
            OverflowAction(menu = menu, onSort = onSort, onViewMode = onViewMode, onBulkDelete = onBulkDelete)
        },
    )
}

/** Share icon opening the CSV/JSON export menu; shows a spinner while an export is running. */
@Composable
private fun ExportAction(isExporting: Boolean, onExport: (ExportFormat) -> Unit) {
    val tokens = NotificappTheme.tokens
    var showMenu by remember { mutableStateOf(false) }
    IconButton(onClick = { showMenu = true }, enabled = !isExporting) {
        if (isExporting) {
            CircularProgressIndicator(modifier = Modifier.size(tokens.sizes.iconSmall))
        } else {
            Icon(imageVector = Icons.Default.Share, contentDescription = stringResource(R.string.data_export_cd))
        }
    }
    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.data_export_csv)) },
            onClick = {
                showMenu = false
                onExport(ExportFormat.CSV)
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.data_export_json)) },
            onClick = {
                showMenu = false
                onExport(ExportFormat.JSON)
            },
        )
    }
}

/** Overflow menu: layout (only while a single rule is filtered), the sort options with the current one checked, and the destructive bulk delete. */
@Composable
private fun OverflowAction(
    menu: DataMenuState,
    onSort: (DataSort) -> Unit,
    onViewMode: (DataViewMode) -> Unit,
    onBulkDelete: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    IconButton(onClick = { showMenu = true }) {
        Icon(imageVector = Icons.Default.MoreVert, contentDescription = stringResource(R.string.data_more_cd))
    }
    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
        if (menu.supportsTable) {
            MenuHeader(title = stringResource(R.string.data_view_mode_cd))
            DataViewMode.entries.forEach { mode ->
                CheckedMenuItem(
                    label = stringResource(if (mode == DataViewMode.CARDS) R.string.data_view_cards else R.string.data_view_table),
                    checked = mode == menu.viewMode,
                    onClick = {
                        showMenu = false
                        onViewMode(mode)
                    },
                )
            }
            HorizontalDivider()
        }
        MenuHeader(title = stringResource(R.string.data_sort_menu_title), showSortIcon = true)
        RECORD_SORT_OPTIONS.forEach { sort ->
            CheckedMenuItem(
                label = stringResource(sort.labelRes()),
                checked = sort == menu.sort,
                onClick = {
                    showMenu = false
                    onSort(sort)
                },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.data_delete_filtered_menu),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            onClick = {
                showMenu = false
                onBulkDelete()
            },
        )
    }
}

@Composable
private fun MenuHeader(title: String, showSortIcon: Boolean = false) {
    DropdownMenuItem(
        text = {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingIcon = if (showSortIcon) {
            { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) }
        } else {
            null
        },
        onClick = {},
        enabled = false,
    )
}

@Composable
private fun CheckedMenuItem(label: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = {
            if (checked) Icon(Icons.Default.Check, contentDescription = null)
        },
        modifier = Modifier.semantics { selected = checked },
        onClick = onClick,
    )
}

/** Filter button with a badge showing how many filter dimensions are active. */
@Composable
private fun FilterAction(activeFilterCount: Int, onClick: () -> Unit) {
    BadgedBox(
        badge = {
            if (activeFilterCount > 0) {
                Badge { Text(activeFilterCount.toString(), style = MaterialTheme.typography.labelSmall) }
            }
        },
    ) {
        val activeDescription = if (activeFilterCount > 0) {
            pluralStringResource(R.plurals.rules_filter_active_state, activeFilterCount, activeFilterCount)
        } else {
            null
        }
        IconButton(
            onClick = onClick,
            modifier = Modifier.semantics { activeDescription?.let { stateDescription = it } },
        ) {
            Icon(imageVector = Icons.Default.Tune, contentDescription = stringResource(R.string.data_filter_cd))
        }
    }
}

private fun DataSort.labelRes(): Int = when (this) {
    DataSort.DATE_DESC -> R.string.data_sort_date_desc
    DataSort.DATE_ASC -> R.string.data_sort_date_asc
    DataSort.RULE_ASC -> R.string.data_sort_rule_asc
    DataSort.RULE_DESC -> R.string.data_sort_rule_desc
    DataSort.APP_ASC -> R.string.data_sort_app_asc
    DataSort.APP_DESC -> R.string.data_sort_app_desc
    DataSort.FIELD_ASC -> R.string.data_sort_field_asc
    DataSort.FIELD_DESC -> R.string.data_sort_field_desc
}
