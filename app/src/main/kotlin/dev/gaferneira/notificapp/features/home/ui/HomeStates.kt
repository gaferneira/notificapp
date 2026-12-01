package dev.gaferneira.notificapp.features.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.Style
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.ShimmerState
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import kotlinx.coroutines.delay

/** Fast Room loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val ACTIVITY_SKELETON_ROWS = 3

/** Tile placeholders are as tall as three spacing units, like the real stat tiles. */
private const val TILE_SKELETON_UNITS = 3

// Placeholder line widths, as fractions of the available width.
private const val TITLE_LINE_WIDTH = 0.55f
private const val SUBTITLE_LINE_WIDTH = 0.4f
private const val HEADER_LINE_WIDTH = 0.35f
private const val ROW_TITLE_LINE_WIDTH = 0.5f
private const val ROW_DETAIL_LINE_WIDTH = 0.85f

/** The hero's radius on a plain card: the loading and error states hold the hero's place. */
private val heroCardStyle = Style { shape(RoundedCornerShape(tokens.radius.hero)) }

/**
 * Layout-matched skeleton: a hero (status lines + two stat tiles), a section header and a grouped
 * card of activity rows, all lit by one shimmer sweep. The loading description is announced at
 * once; the blocks appear only after [SKELETON_DELAY_MS] so fast loads don't flash.
 */
@Composable
internal fun HomeLoadingState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.home_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(
        modifier = modifier
            .padding(top = tokens.spacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
    ) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            HeroSkeleton(shimmer)
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
                SkeletonLine(MaterialTheme.typography.labelMedium, HEADER_LINE_WIDTH, shimmer)
                ActivitySkeleton(shimmer)
            }
        }
    }
}

@Composable
private fun HeroSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    NotificappCard(style = heroCardStyle) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            SkeletonCircle(tokens.sizes.iconBadgeSmall, shimmer)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                SkeletonLine(MaterialTheme.typography.titleLarge, TITLE_LINE_WIDTH, shimmer)
                SkeletonLine(MaterialTheme.typography.bodyMedium, SUBTITLE_LINE_WIDTH, shimmer)
            }
        }
        Row(
            modifier = Modifier.padding(top = tokens.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            repeat(2) {
                SkeletonBlock(
                    modifier = Modifier.weight(1f).height(tokens.spacing.xxl * TILE_SKELETON_UNITS),
                    shimmer = shimmer,
                    cornerRadius = tokens.radius.tile,
                )
            }
        }
    }
}

@Composable
private fun ActivitySkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    NotificappCard {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)) {
            repeat(ACTIVITY_SKELETON_ROWS) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                    SkeletonCircle(tokens.sizes.appIcon, shimmer)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                        SkeletonLine(MaterialTheme.typography.titleSmall, ROW_TITLE_LINE_WIDTH, shimmer)
                        SkeletonLine(MaterialTheme.typography.bodyMedium, ROW_DETAIL_LINE_WIDTH, shimmer)
                    }
                }
            }
        }
    }
}

/** A text-line placeholder as tall as [style]'s glyphs, so the skeleton matches the real type scale. */
@Composable
private fun SkeletonLine(style: TextStyle, widthFraction: Float, shimmer: ShimmerState) {
    val height = with(LocalDensity.current) { style.fontSize.toDp() }
    SkeletonBlock(
        modifier = Modifier.fillMaxWidth(widthFraction).height(height),
        shimmer = shimmer,
        cornerRadius = height / 2,
    )
}

@Composable
private fun SkeletonCircle(size: Dp, shimmer: ShimmerState) {
    SkeletonBlock(modifier = Modifier.size(size), shimmer = shimmer, cornerRadius = size / 2)
}

/**
 * The error sits where the hero would, at the hero's shape, so the screen keeps its structure.
 * No placeholder blocks below it: a skeleton under an error would claim content is still coming.
 */
@Composable
internal fun HomeErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.padding(top = tokens.spacing.sm)) {
        NotificappCard(style = heroCardStyle) {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(tokens.sizes.icon),
                    )
                    Text(
                        text = stringResource(R.string.home_error_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = stringResource(R.string.home_error_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.textSecondary,
                )
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = tokens.sizes.minTouchTarget)) {
                    Text(stringResource(R.string.home_error_retry))
                }
            }
        }
    }
}
