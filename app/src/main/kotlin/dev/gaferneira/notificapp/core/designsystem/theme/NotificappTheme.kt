package dev.gaferneira.notificapp.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/**
 * Every design token in one place, exposed through [LocalNotificappTokens] (and
 * [NotificappTheme.tokens]) so both `@Composable` code and `Style` blocks — which run outside
 * a composable context and can only read `CompositionLocal.currentValue` — see the same values.
 */
@Immutable
data class NotificappTokens(
    val colorScheme: ColorScheme,
    val colors: NotificappColors,
    val typography: Typography,
    val textStyles: NotificappTextStyles,
    val shapes: Shapes,
    val spacing: NotificappSpacing,
    val radius: NotificappRadius,
    val border: NotificappBorder,
    val elevation: NotificappElevation,
    val sizes: NotificappSizes,
) {
    /** Container used by tonal cards (`NotificappCard`, `HighlightCard`, `PermissionToggleCard`). */
    val cardContainer: Color get() = colors.card

    /** Recessed container inside a card (stat tiles, inner panels). */
    val tileContainer: Color get() = colors.tile

    /** Tonal container used by the "Privacy First" badge. */
    val badgeContainer: Color get() = colors.tile

    /** Strong icon-badge container, e.g. carousel highlight icons. */
    val iconBadgeContainerStrong: Color get() = colorScheme.primary.copy(alpha = 0.2f)

    /** Subtle icon-badge container, e.g. permission detail rows. */
    val iconBadgeContainerSubtle: Color get() = colorScheme.primary.copy(alpha = 0.1f)

    /** Muted body text on a background surface. */
    val mutedOnBackground: Color get() = colors.textSecondary

    /** Inactive pager-dot color. */
    val inactiveIndicator: Color get() = colors.hairline
}

/**
 * Deliberately a dynamic (not static) local: `Style` blocks read it via `currentValue`, which is
 * only snapshot-observed for `compositionLocalOf`. With a static local, a theme switch leaves every
 * already-resolved `Style` stale (the Style objects are equal), so cards keep the old colors.
 */
val LocalNotificappTokens = compositionLocalOf<NotificappTokens> {
    error("NotificappTokens not provided — wrap content in NotificappTheme")
}

/**
 * Root theme. The palette is derived from the launcher icon and always applies: there is
 * deliberately no dynamic (wallpaper) color, so the brand shows on every device (ADR 017).
 */
@Composable
fun NotificappTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val tokens = remember(darkTheme) {
        val radius = NotificappRadius()
        NotificappTokens(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            colors = if (darkTheme) DarkNotificappColors else LightNotificappColors,
            typography = NotificappTypography,
            textStyles = DefaultNotificappTextStyles,
            shapes = radius.toMaterialShapes(),
            spacing = NotificappSpacing(),
            radius = radius,
            border = NotificappBorder(),
            elevation = NotificappElevation(),
            sizes = NotificappSizes(),
        )
    }

    CompositionLocalProvider(LocalNotificappTokens provides tokens) {
        MaterialTheme(
            colorScheme = tokens.colorScheme,
            typography = tokens.typography,
            shapes = tokens.shapes,
            content = content,
        )
    }
}

/** Convenience accessor: `NotificappTheme.tokens.spacing.lg`, mirroring `MaterialTheme.colorScheme`. */
object NotificappTheme {
    val tokens: NotificappTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalNotificappTokens.current
}
