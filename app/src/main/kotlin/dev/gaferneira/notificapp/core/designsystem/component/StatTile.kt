@file:Suppress("MatchingDeclarationName") // Compose component file; the composable shares the file with its small input types

package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.MutableStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappStyles
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** Tone of a [StatTile]'s supporting line. */
enum class StatTileTone { Normal, Error }

/** Where a [StatTile] sits, which decides its surface. */
enum class StatTileVariant {
    /** A standalone card on the canvas. */
    Card,

    /** A compact tile recessed inside another card (e.g. 7d/30d/total). */
    Inset,

    /** A translucent tile on the brand gradient (the Home hero); white content. */
    OnBrand,
}

/**
 * A big-number tile: [value] over [label], with an optional [icon] badge and [supportingText] line.
 * Numbers use tabular figures. With [onClick] it gets a chevron and is a button (role, 48dp
 * minimum touch target, spoken action [onClickLabel]). [valueStyle] overrides the variant's number
 * style for tiles that sit in narrow columns; a value that still does not fit is ellipsized.
 */
@Composable
fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    supportingText: String? = null,
    supportingTone: StatTileTone = StatTileTone.Normal,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    variant: StatTileVariant = StatTileVariant.Card,
    valueStyle: TextStyle? = null,
) {
    val tokens = NotificappTheme.tokens
    val styleState = remember { MutableStyleState(null) }
    val radius = if (variant == StatTileVariant.Card) tokens.radius.card else tokens.radius.tile
    val shape = RoundedCornerShape(radius)
    val interaction = if (onClick != null) {
        Modifier.clip(shape).clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    val surface = variant.surfaceModifier(styleState, shape)
    val (primaryColor, secondaryColor) = variant.contentColors()
    Column(
        modifier = modifier
            .then(interaction)
            .heightIn(min = tokens.sizes.minTouchTarget)
            .then(surface),
    ) {
        if (icon != null || onClick != null) {
            StatTileTopRow(icon = icon, showChevron = onClick != null, variant = variant, chevronTint = secondaryColor)
        }
        Text(
            text = value,
            style = valueStyle ?: if (variant == StatTileVariant.Inset) tokens.textStyles.numeric else tokens.textStyles.displayStat,
            color = primaryColor,
            modifier = Modifier.padding(top = if (icon == null && onClick == null) tokens.spacing.none else tokens.spacing.sm),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = secondaryColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.labelSmall,
                color = if (supportingTone == StatTileTone.Error) MaterialTheme.colorScheme.error else secondaryColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatTileVariant.surfaceModifier(styleState: MutableStyleState, shape: RoundedCornerShape): Modifier {
    val tokens = NotificappTheme.tokens
    return when (this) {
        StatTileVariant.Card -> Modifier.styleable(styleState, NotificappStyles.cardStyle)
        StatTileVariant.Inset -> Modifier.styleable(styleState, NotificappStyles.innerPanelStyle)
        StatTileVariant.OnBrand ->
            Modifier
                .background(tokens.colors.onBrandContainer, shape)
                .padding(tokens.spacing.md)
    }
}

/** Primary (value) and secondary (label, chevron) content colors for the variant. */
@Composable
private fun StatTileVariant.contentColors(): Pair<Color, Color> {
    val tokens = NotificappTheme.tokens
    return if (this == StatTileVariant.OnBrand) {
        tokens.colors.onBrand to tokens.colors.onBrandSecondary
    } else {
        MaterialTheme.colorScheme.onSurface to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun StatTileTopRow(icon: ImageVector?, showChevron: Boolean, variant: StatTileVariant, chevronTint: Color) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            icon == null -> Spacer(Modifier)
            variant == StatTileVariant.OnBrand -> Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.colors.onBrand,
                modifier = Modifier.size(tokens.sizes.iconSmall),
            )
            else -> IconBadge(
                icon = icon,
                style = NotificappStyles.iconBadgeSubtleStyle,
                modifier = Modifier.size(tokens.sizes.iconBadgeSmall),
                iconSize = tokens.sizes.iconSmall,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = chevronTint,
                modifier = Modifier.size(tokens.sizes.iconSmall),
            )
        }
    }
}

@Composable
private fun StatTilePreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            StatTile(value = "128", label = "Captured", icon = Icons.Outlined.Inbox, onClick = {})
            StatTile(
                value = "42",
                label = "Actions run",
                icon = Icons.Outlined.Bolt,
                supportingText = "3 failed",
                supportingTone = StatTileTone.Error,
                onClick = {},
            )
            StatTile(value = "0", label = "Last 7 days", variant = StatTileVariant.Inset)
            BrandHeroContainer {
                StatTile(
                    value = "1,204",
                    label = "Captured",
                    icon = Icons.Outlined.Inbox,
                    onClick = {},
                    variant = StatTileVariant.OnBrand,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StatTilePreview() = StatTilePreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatTilePreviewDark() = StatTilePreviewContent()

@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun StatTilePreviewLargeFont() = StatTilePreviewContent()
