package dev.gaferneira.notificapp.core.ui.utils

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import dev.gaferneira.notificapp.domain.model.preferences.ThemePreference

/** Resolves whether the dark scheme applies: SYSTEM follows the device, LIGHT/DARK force it. */
@Composable
fun ThemePreference.isDarkTheme(): Boolean = when (this) {
    ThemePreference.SYSTEM -> isSystemInDarkTheme()
    ThemePreference.LIGHT -> false
    ThemePreference.DARK -> true
}
