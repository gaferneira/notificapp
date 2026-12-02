@file:Suppress("MatchingDeclarationName") // Compose modifier file; the modifiers share it with their small position enum

package dev.gaferneira.notificapp.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Where a row sits in a grouped card made of separate lazy items; picks the corner shape and which
 * edges are shared with a neighbour. Use it when the rows must stay lazy (a long list), where
 * [GroupedListCard] (one eager card) would compose every row at once.
 */
enum class GroupedRowPosition(val hasAbove: Boolean, val hasBelow: Boolean) {
    Single(hasAbove = false, hasBelow = false),
    Top(hasAbove = false, hasBelow = true),
    Middle(hasAbove = true, hasBelow = true),
    Bottom(hasAbove = true, hasBelow = false),
}

/** The position of a row given whether a row neighbours it above and below. */
fun groupedRowPosition(hasRowAbove: Boolean, hasRowBelow: Boolean): GroupedRowPosition = when {
    hasRowAbove && hasRowBelow -> GroupedRowPosition.Middle
    hasRowAbove -> GroupedRowPosition.Bottom
    hasRowBelow -> GroupedRowPosition.Top
    else -> GroupedRowPosition.Single
}

/**
 * Clips the row to its card corners and fills it with the card color. Chain the row's click or
 * toggle handling after this (so the ripple is clipped) and [groupedRowBorder] after that.
 */
@Composable
fun Modifier.groupedRowBackground(position: GroupedRowPosition): Modifier {
    val tokens = NotificappTheme.tokens
    return clip(position.shape(tokens.radius.card)).background(tokens.colors.card)
}

/**
 * Hairline outline of a grouped row. The outline is drawn whole (sides included, so neighbours join
 * without notches); on edges shared with a neighbour the horizontal line is painted over with the
 * card color and, below, replaced by a divider inset like [GroupedListCard]'s.
 */
@Composable
fun Modifier.groupedRowBorder(position: GroupedRowPosition): Modifier {
    val tokens = NotificappTheme.tokens
    val shape = position.shape(tokens.radius.card)
    val color = tokens.colors.hairline
    val cardColor = tokens.colors.card
    val width = tokens.border.hairline
    val inset = tokens.spacing.cardPadding
    return drawWithContent {
        drawContent()
        val stroke = width.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        clipRect {
            drawOutline(outline, color, style = Stroke(stroke * 2))
        }
        val spanStart = Offset(stroke, 0f)
        val span = Size(size.width - 2 * stroke, stroke)
        if (position.hasAbove) drawRect(cardColor, topLeft = spanStart, size = span)
        if (position.hasBelow) {
            drawRect(cardColor, topLeft = Offset(stroke, size.height - stroke), size = span)
            drawRect(
                color = color,
                topLeft = Offset(inset.toPx(), size.height - stroke),
                size = Size(size.width - 2 * inset.toPx(), stroke),
            )
        }
    }
}

private fun GroupedRowPosition.shape(radius: Dp): Shape = RoundedCornerShape(
    topStart = if (hasAbove) Dp.Hairline else radius,
    topEnd = if (hasAbove) Dp.Hairline else radius,
    bottomEnd = if (hasBelow) Dp.Hairline else radius,
    bottomStart = if (hasBelow) Dp.Hairline else radius,
)
