package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.style.Style
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.gaferneira.notificapp.core.designsystem.component.HairlineDivider
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.ShimmerState
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonCircle
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens

/*
 * Placeholder cards laid out like the dashboard (stats, activity, breakdown). The loading state lights
 * them with one shimmer; the empty state draws the same shapes with a static shimmer as a ghost.
 */

internal const val BREAKDOWN_SKELETON_ROWS = 4
private const val STAT_SKELETON_CELLS = 4
private const val CHART_SKELETON_UNITS = 3

private const val STAT_VALUE_WIDTH = 0.5f
private const val STAT_LABEL_WIDTH = 0.8f
private const val ACTIVITY_TITLE_WIDTH = 0.5f
private const val ACTIVITY_SUMMARY_WIDTH = 0.7f
private const val ROW_TITLE_WIDTH = 0.5f
private const val ROW_DETAIL_WIDTH = 0.8f

/** Pill-shaped metric dropdown placeholder, in spacing units wide. */
private const val PILL_WIDTH_UNITS = 3

/** Trailing value placeholder, in spacing units wide. */
private const val TRAILING_WIDTH_UNITS = 2

/** Bar heights as fractions of the chart height: varied so the skeleton reads as a chart, not a block. */
private val BAR_HEIGHT_FRACTIONS = listOf(0.4f, 0.7f, 0.5f, 0.9f, 0.6f, 0.35f, 0.8f)

private val flushCardStyle = Style { contentPadding(tokens.spacing.none) }

/** Same card, dividers and padding as the real stat strip, with two placeholder lines per cell. */
@Composable
internal fun StatStripSkeleton(shimmer: ShimmerState, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier, style = flushCardStyle) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            repeat(STAT_SKELETON_CELLS) { index ->
                if (index > 0) VerticalDivider(color = tokens.colors.hairline, modifier = Modifier.fillMaxHeight())
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.sizes.minTouchTarget)
                        .padding(horizontal = tokens.spacing.sm, vertical = tokens.spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs, Alignment.CenterVertically),
                ) {
                    SkeletonTextLine(MaterialTheme.typography.headlineSmall, STAT_VALUE_WIDTH, shimmer)
                    SkeletonTextLine(MaterialTheme.typography.labelMedium, STAT_LABEL_WIDTH, shimmer)
                }
            }
        }
    }
}

/** Title line and a pill (the metric dropdown) in the header, then bars of varied height on a common baseline. */
@Composable
internal fun ActivitySkeleton(shimmer: ShimmerState, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val chartHeight = tokens.spacing.xxl * CHART_SKELETON_UNITS
    NotificappCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SkeletonTextLine(MaterialTheme.typography.titleMedium, ACTIVITY_TITLE_WIDTH, shimmer)
            }
            SkeletonBlock(
                modifier = Modifier.width(tokens.spacing.xxl * PILL_WIDTH_UNITS).height(tokens.sizes.minTouchTarget),
                shimmer = shimmer,
                cornerRadius = tokens.sizes.minTouchTarget / 2,
            )
        }
        SkeletonTextLine(MaterialTheme.typography.bodySmall, ACTIVITY_SUMMARY_WIDTH, shimmer, Modifier.padding(bottom = tokens.spacing.md))
        Row(
            modifier = Modifier.fillMaxWidth().height(chartHeight),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
            verticalAlignment = Alignment.Bottom,
        ) {
            BAR_HEIGHT_FRACTIONS.forEach { fraction ->
                SkeletonBlock(
                    modifier = Modifier.weight(1f).fillMaxHeight(fraction),
                    shimmer = shimmer,
                    cornerRadius = tokens.radius.tile,
                )
            }
        }
    }
}

/** A segmented-track block and [rows] list rows (icon circle, two lines, trailing value) split by inset hairlines. */
@Composable
internal fun BreakdownSkeleton(shimmer: ShimmerState, modifier: Modifier = Modifier, rows: Int = BREAKDOWN_SKELETON_ROWS) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier, style = flushCardStyle) {
        SkeletonBlock(
            modifier = Modifier
                .padding(tokens.spacing.sm)
                .fillMaxWidth()
                .height(tokens.sizes.minTouchTarget),
            shimmer = shimmer,
            cornerRadius = tokens.sizes.minTouchTarget / 2,
        )
        repeat(rows) {
            HairlineDivider(modifier = Modifier.padding(horizontal = tokens.spacing.cardPadding))
            BreakdownRowSkeleton(shimmer)
        }
    }
}

@Composable
private fun BreakdownRowSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.minTouchTarget)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        SkeletonCircle(tokens.sizes.iconBadgeSmall, shimmer)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            SkeletonTextLine(MaterialTheme.typography.bodyLarge, ROW_TITLE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, ROW_DETAIL_WIDTH, shimmer)
        }
        SkeletonTextLine(MaterialTheme.typography.titleSmall, 1f, shimmer, Modifier.width(tokens.spacing.xxl * TRAILING_WIDTH_UNITS))
    }
}
