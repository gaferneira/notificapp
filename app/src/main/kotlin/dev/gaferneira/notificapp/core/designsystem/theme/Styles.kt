package dev.gaferneira.notificapp.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.StyleScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/** Reads the current [NotificappTokens] from within a [Style] block. */
val StyleScope.tokens: NotificappTokens
    get() = LocalNotificappTokens.currentValue

/**
 * Component-level [Style] definitions for `core/designsystem/component` and the remaining
 * `core/designsystem/component`, built from [NotificappTokens] rather than ad-hoc `dp`/`.copy(alpha = ...)`
 * literals in screens.
 *
 * Depth model (ADR 017): canvas → [cardStyle] (card color + hairline) → [innerPanelStyle] (tile).
 */
object NotificappStyles {
    /** A card on the canvas: card color, hairline border, card radius. */
    val cardStyle: Style = Style {
        background(tokens.colors.card)
        border(tokens.border.hairline, tokens.colors.hairline)
        shape(RoundedCornerShape(tokens.radius.card))
        contentPadding(tokens.spacing.cardPadding)
    }

    /** Warning-toned card for states that block the app from working. */
    val warningCardStyle: Style = Style {
        background(tokens.colorScheme.errorContainer)
        shape(RoundedCornerShape(tokens.radius.card))
        contentPadding(tokens.spacing.cardPadding)
    }

    /** Coral-tinted card for "act here" states that are not errors (e.g. a recommended setting). */
    val attentionCardStyle: Style = Style {
        background(tokens.colors.accentContainer)
        shape(RoundedCornerShape(tokens.radius.card))
        contentPadding(tokens.spacing.cardPadding)
    }

    /** The icon's indigo gradient: reserved for a screen's single headline container. */
    val brandHeroStyle: Style = Style {
        background(
            Brush.linearGradient(listOf(tokens.colors.brandGradientStart, tokens.colors.brandGradientEnd)),
        )
        shape(RoundedCornerShape(tokens.radius.hero))
        contentPadding(tokens.spacing.lg + tokens.spacing.xs)
    }

    /** Primary-container variant for a tonal headline status outside the Home hero. */
    val heroCardStyle: Style = Style {
        background(tokens.colorScheme.primaryContainer)
        shape(RoundedCornerShape(tokens.radius.card))
        contentPadding(tokens.spacing.cardPadding)
    }

    /** A tile recessed inside a card; its radius nests inside the card's. */
    val innerPanelStyle: Style = Style {
        background(tokens.tileContainer)
        shape(RoundedCornerShape(tokens.radius.tile))
        contentPadding(tokens.spacing.md)
    }

    val iconBadgeStyle: Style = Style {
        background(tokens.iconBadgeContainerStrong)
        shape(CircleShape)
        size(tokens.sizes.iconBadge)
    }

    val iconBadgeSubtleStyle: Style = Style {
        background(tokens.iconBadgeContainerSubtle)
        shape(CircleShape)
        size(tokens.sizes.iconBadge)
    }

    val statusPillStyle: Style = Style {
        background(tokens.tileContainer)
        shape(CircleShape)
        contentPadding(horizontal = tokens.spacing.sm + 2.dp, vertical = tokens.spacing.xs + 2.dp)
    }

    val pagerDotSelectedStyle: Style = Style {
        background(tokens.colorScheme.primary)
        shape(CircleShape)
        size(tokens.sizes.indicatorDot)
    }

    val pagerDotUnselectedStyle: Style = Style {
        background(tokens.inactiveIndicator)
        shape(CircleShape)
        size(tokens.sizes.indicatorDotSmall)
    }
}
