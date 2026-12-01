package dev.gaferneira.notificapp.core.ui.navigation

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.AccentActionButton
import dev.gaferneira.notificapp.core.designsystem.component.HairlineDivider
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Main app destinations for bottom navigation.
 */
enum class AppDestinations(
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    HOME(R.string.nav_home, Icons.Default.Home),
    DATA(R.string.insights_title, Icons.Default.Insights),
    RULES(R.string.rules_title, Icons.AutoMirrored.Filled.Assignment),
    SETTINGS(R.string.settings_title, Icons.Default.Settings),
}

/** The create button sits in the middle of the bar: two tabs on each side. */
private const val CREATE_BUTTON_SLOT = 2

/**
 * Bottom navigation bar for the main app screens, with the coral create button in the middle
 * (Home · Data · (+) · Rules · Settings). The button opens [CreateRuleSheet], the single entry
 * point into rule creation.
 *
 * Tab switching clears the back stack and navigates to that tab; tapping the current tab does nothing.
 *
 * @param selectedDestination The currently selected destination, or null when the current screen
 * (e.g. Inbox) isn't one of the bottom-nav tabs and none should be highlighted
 * @param navigateTo Navigation callback that accepts a route and optional NavOptions
 */
@Composable
fun MainBottomNav(
    selectedDestination: AppDestinations?,
    navigateTo: (Screen, NavOptions?) -> Unit,
) {
    val tokens = NotificappTheme.tokens
    var showCreateSheet by rememberSaveable { mutableStateOf(false) }

    val showCreateHint = LocalShowCreateHint.current && !showCreateSheet
    // The arrow floats above the bar, over the screen content: it takes no layout space, so
    // nothing shifts when it appears, and it has no click handling, so taps pass through.
    Box {
        if (showCreateHint) {
            CreateButtonArrow(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = -(tokens.sizes.icon + tokens.spacing.sm)),
            )
        }
        Column {
            HairlineDivider()
            NavigationBar(containerColor = tokens.colors.card, tonalElevation = tokens.elevation.none) {
                AppDestinations.entries.forEachIndexed { index, destination ->
                    if (index == CREATE_BUTTON_SLOT) {
                        CreateButtonSlot(onClick = { showCreateSheet = true })
                    }
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                // The label below is already announced; a description here would read the tab name twice.
                                contentDescription = null,
                            )
                        },
                        label = {
                            Text(stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        selected = destination == selectedDestination,
                        colors = NavigationBarItemDefaults.colors(
                            unselectedIconColor = tokens.colors.textSecondary,
                            unselectedTextColor = tokens.colors.textSecondary,
                        ),
                        onClick = {
                            if (destination != selectedDestination) {
                                navigateTo(destination.screen(), navOptions { clearStack() })
                            }
                        },
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateRuleSheet(
            onOptionSelected = { option ->
                showCreateSheet = false
                navigateTo(option.screen(), null)
            },
            onDismiss = { showCreateSheet = false },
        )
    }
}

@Composable
private fun RowScope.CreateButtonSlot(onClick: () -> Unit) {
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
        AccentActionButton(contentDescription = stringResource(R.string.nav_create_rule), onClick = onClick)
    }
}

private fun AppDestinations.screen(): Screen = when (this) {
    AppDestinations.HOME -> Screen.Home
    AppDestinations.RULES -> Screen.Rules
    AppDestinations.DATA -> Screen.Data
    AppDestinations.SETTINGS -> Screen.Settings
}

private fun CreateRuleOption.screen(): Screen = when (this) {
    CreateRuleOption.Scratch -> Routes.ruleEditor()
    CreateRuleOption.Template -> Routes.ruleTemplates()
    CreateRuleOption.Notification -> Routes.inbox()
}

@Preview(showBackground = true)
@Composable
private fun MainBottomNavPreview() {
    NotificappTheme { MainBottomNav(selectedDestination = AppDestinations.HOME, navigateTo = { _, _ -> }) }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MainBottomNavPreviewDark() {
    NotificappTheme { MainBottomNav(selectedDestination = AppDestinations.RULES, navigateTo = { _, _ -> }) }
}
