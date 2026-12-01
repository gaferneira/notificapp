package dev.gaferneira.notificapp.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic color roles Material 3's [ColorScheme] doesn't cover (ADR 017).
 *
 * Depth comes from three tonal steps, not shadows: [canvas] (screen background) → [card]
 * (with a [hairline] border) → [tile] (inset inside a card). [accent] is the coral from the
 * icon's dot and means "act here"; it is never decorative.
 */
private const val ON_BRAND_SECONDARY_ALPHA = 0.82f
private const val ON_BRAND_CONTAINER_ALPHA = 0.14f

@Immutable
data class NotificappColors(
    val canvas: Color,
    val card: Color,
    val tile: Color,
    val hairline: Color,
    /** Loading placeholder base and the shimmer highlight that sweeps across it. */
    val skeleton: Color,
    val skeletonHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /** Timestamps and captions only; meets 3:1, not 4.5:1. */
    val textMuted: Color,
    val brandGradientStart: Color,
    val brandGradientEnd: Color,
    /** Content (text, icons) placed on the brand gradient. */
    val onBrand: Color,
    /** Secondary content on the brand gradient (labels under hero numbers). */
    val onBrandSecondary: Color,
    /** Translucent tile on the brand gradient. */
    val onBrandContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val LightNotificappColors = NotificappColors(
    canvas = Palette.NeutralLightCanvas,
    card = Palette.NeutralLightCard,
    tile = Palette.NeutralLightTile,
    hairline = Palette.NeutralLightHairline,
    skeleton = Palette.NeutralLightTileHigh,
    skeletonHighlight = Palette.NeutralLightCard,
    textPrimary = Palette.NeutralLightTextPrimary,
    textSecondary = Palette.NeutralLightTextSecondary,
    textMuted = Palette.NeutralLightTextMuted,
    brandGradientStart = Palette.Indigo500,
    brandGradientEnd = Palette.Indigo800,
    onBrand = Palette.White,
    onBrandSecondary = Palette.White.copy(alpha = ON_BRAND_SECONDARY_ALPHA),
    onBrandContainer = Palette.White.copy(alpha = ON_BRAND_CONTAINER_ALPHA),
    accent = Palette.Coral500,
    onAccent = Palette.Indigo800,
    accentContainer = Palette.Coral100,
    onAccentContainer = Palette.Coral900,
    success = Palette.Green600,
    successContainer = Palette.Green100,
    onSuccessContainer = Palette.Green900,
    warning = Palette.Amber700,
    warningContainer = Palette.Amber100,
    onWarningContainer = Palette.Amber900,
)

internal val DarkNotificappColors = NotificappColors(
    canvas = Palette.NeutralDarkCanvas,
    card = Palette.NeutralDarkCard,
    tile = Palette.NeutralDarkTile,
    hairline = Palette.NeutralDarkHairline,
    skeleton = Palette.NeutralDarkTile,
    skeletonHighlight = Palette.NeutralDarkTileHighest,
    textPrimary = Palette.NeutralDarkTextPrimary,
    textSecondary = Palette.NeutralDarkTextSecondary,
    textMuted = Palette.NeutralDarkTextMuted,
    brandGradientStart = Palette.Indigo500,
    brandGradientEnd = Palette.Indigo800,
    onBrand = Palette.White,
    onBrandSecondary = Palette.White.copy(alpha = ON_BRAND_SECONDARY_ALPHA),
    onBrandContainer = Palette.White.copy(alpha = ON_BRAND_CONTAINER_ALPHA),
    accent = Palette.Coral500,
    onAccent = Palette.Indigo800,
    accentContainer = Palette.Coral900,
    onAccentContainer = Palette.Coral100,
    success = Palette.Green300,
    successContainer = Palette.Green900,
    onSuccessContainer = Palette.Green100,
    warning = Palette.Amber300,
    warningContainer = Palette.Amber800,
    onWarningContainer = Palette.Amber100,
)

/**
 * Material 3 mapping so stock components (buttons, switches, text fields) pick up the brand.
 * Secondary is an indigo slate; tertiary carries the amber "caution" tone (dry runs) so coral
 * stays reserved for [NotificappColors.accent].
 */
internal val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Palette.Indigo500,
    onPrimary = Palette.White,
    primaryContainer = Palette.Indigo100,
    onPrimaryContainer = Palette.Indigo900,
    inversePrimary = Palette.Indigo300,
    secondary = Palette.Slate600,
    onSecondary = Palette.White,
    secondaryContainer = Palette.Slate100,
    onSecondaryContainer = Palette.Slate950,
    tertiary = Palette.Amber700,
    onTertiary = Palette.White,
    tertiaryContainer = Palette.Amber100,
    onTertiaryContainer = Palette.Amber900,
    error = Palette.Red600,
    onError = Palette.White,
    errorContainer = Palette.Red100,
    onErrorContainer = Palette.Red900,
    background = Palette.NeutralLightCanvas,
    onBackground = Palette.NeutralLightTextPrimary,
    surface = Palette.NeutralLightCanvas,
    onSurface = Palette.NeutralLightTextPrimary,
    surfaceVariant = Palette.NeutralLightTile,
    onSurfaceVariant = Palette.NeutralLightTextSecondary,
    surfaceTint = Palette.Indigo500,
    inverseSurface = Palette.NeutralDarkCard,
    inverseOnSurface = Palette.NeutralDarkTextPrimary,
    outline = Palette.NeutralLightOutline,
    outlineVariant = Palette.NeutralLightHairline,
    scrim = Palette.Black,
    surfaceBright = Palette.NeutralLightCard,
    surfaceDim = Palette.NeutralLightTileHighest,
    surfaceContainerLowest = Palette.NeutralLightCard,
    surfaceContainerLow = Palette.NeutralLightCard,
    surfaceContainer = Palette.NeutralLightCard,
    surfaceContainerHigh = Palette.NeutralLightTile,
    surfaceContainerHighest = Palette.NeutralLightTileHigh,
)

internal val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Palette.Indigo300,
    onPrimary = Palette.Indigo900,
    primaryContainer = Palette.Indigo700,
    onPrimaryContainer = Palette.Indigo100,
    inversePrimary = Palette.Indigo500,
    secondary = Palette.Slate200,
    onSecondary = Palette.Slate950,
    secondaryContainer = Palette.Slate800,
    onSecondaryContainer = Palette.Slate100,
    tertiary = Palette.Amber300,
    onTertiary = Palette.Amber900,
    tertiaryContainer = Palette.Amber800,
    onTertiaryContainer = Palette.Amber100,
    error = Palette.Red300,
    onError = Palette.Red900,
    errorContainer = Palette.Red800,
    onErrorContainer = Palette.Red100,
    background = Palette.NeutralDarkCanvas,
    onBackground = Palette.NeutralDarkTextPrimary,
    surface = Palette.NeutralDarkCanvas,
    onSurface = Palette.NeutralDarkTextPrimary,
    surfaceVariant = Palette.NeutralDarkTile,
    onSurfaceVariant = Palette.NeutralDarkTextSecondary,
    surfaceTint = Palette.Indigo300,
    inverseSurface = Palette.NeutralLightCard,
    inverseOnSurface = Palette.NeutralLightTextPrimary,
    outline = Palette.NeutralDarkOutline,
    outlineVariant = Palette.NeutralDarkHairline,
    scrim = Palette.Black,
    surfaceBright = Palette.NeutralDarkTileHighest,
    surfaceDim = Palette.NeutralDarkCanvas,
    surfaceContainerLowest = Palette.NeutralDarkCanvas,
    surfaceContainerLow = Palette.NeutralDarkCardLow,
    surfaceContainer = Palette.NeutralDarkCard,
    surfaceContainerHigh = Palette.NeutralDarkTile,
    surfaceContainerHighest = Palette.NeutralDarkTileHigh,
)
