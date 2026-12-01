package dev.gaferneira.notificapp.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 4dp-grid spacing scale plus the layout roles built from it. */
@Immutable
data class NotificappSpacing(
    val none: Dp = 0.dp,
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
) {
    /** Horizontal screen padding. */
    val gutter: Dp get() = lg

    /** Padding inside a card. */
    val cardPadding: Dp get() = lg

    /** Vertical gap between sibling cards. */
    val cardGap: Dp get() = md

    /** Vertical gap between sections. */
    val sectionGap: Dp get() = xl

    /** Gap between a section header and its first card. */
    val headerGap: Dp get() = sm
}

/**
 * Corner radii. Inner radii nest inside outer ones: `inner = outer − inset`
 * (a [tile] 8dp inside a [card] → 20 − 8 = 12).
 */
@Immutable
data class NotificappRadius(
    val hero: Dp = 24.dp,
    val card: Dp = 20.dp,
    val tile: Dp = 12.dp,
    val control: Dp = 10.dp,
    val sheet: Dp = 28.dp,
)

@Immutable
data class NotificappBorder(
    val hairline: Dp = 1.dp,
)

/** Shadows are reserved; depth comes from tonal steps (ADR 017). */
@Immutable
data class NotificappElevation(
    val none: Dp = 0.dp,
    /** The center create button only. */
    val raised: Dp = 3.dp,
)

@Immutable
data class NotificappSizes(
    val minTouchTarget: Dp = 48.dp,
    val actionButton: Dp = 56.dp,
    val iconBadge: Dp = 40.dp,
    val iconBadgeSmall: Dp = 32.dp,
    val appIcon: Dp = 36.dp,
    val icon: Dp = 24.dp,
    val iconSmall: Dp = 18.dp,
    val indicatorDot: Dp = 8.dp,
    val indicatorDotSmall: Dp = 6.dp,
)

/** Material shapes mapped onto [NotificappRadius], so stock components follow the same rhythm. */
internal fun NotificappRadius.toMaterialShapes(): Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(control),
    medium = RoundedCornerShape(tile),
    large = RoundedCornerShape(card),
    extraLarge = RoundedCornerShape(sheet),
)
