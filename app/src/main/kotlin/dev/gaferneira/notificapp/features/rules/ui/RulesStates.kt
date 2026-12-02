package dev.gaferneira.notificapp.features.rules.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.EmptyStateMessage
import dev.gaferneira.notificapp.core.designsystem.component.ErrorStateCard
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.ShimmerState
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonCircle
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import kotlinx.coroutines.delay

/** Fast Room loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val SKELETON_ROWS = 4

// Placeholder line widths, as fractions of the available width.
private const val HEADER_LINE_WIDTH = 0.3f
private const val ROW_TITLE_LINE_WIDTH = 0.55f
private const val ROW_DETAIL_LINE_WIDTH = 0.8f

/** Chip pill widths in spacing units (xxl): "All", "Active", "Dry run", "Off". */
private val CHIP_WIDTH_UNITS = listOf(2, 3, 3, 2)

/** A pill-shaped switch is a little wider than a touch target. */
private const val SWITCH_WIDTH_UNITS = 3

/**
 * Layout-matched skeleton: the search pill, the chip row, a section header and a grouped card of
 * rows, all lit by one shimmer sweep. The loading description is announced at once; the blocks
 * appear only after [SKELETON_DELAY_MS] so fast loads don't flash.
 */
@Composable
internal fun RulesLoadingState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.rules_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
    ) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
                SkeletonBlock(
                    modifier = Modifier.fillMaxWidth().height(tokens.sizes.minTouchTarget),
                    shimmer = shimmer,
                    cornerRadius = tokens.sizes.minTouchTarget / 2,
                )
                ChipRowSkeleton(shimmer)
            }
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
                SkeletonTextLine(MaterialTheme.typography.labelMedium, HEADER_LINE_WIDTH, shimmer)
                GroupedListCard(items = List(SKELETON_ROWS) { it }) { RowSkeleton(shimmer) }
            }
        }
    }
}

@Composable
private fun ChipRowSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        CHIP_WIDTH_UNITS.forEach { units ->
            SkeletonBlock(
                modifier = Modifier.width(tokens.spacing.xxl * units).height(tokens.sizes.iconBadgeSmall),
                shimmer = shimmer,
                cornerRadius = tokens.sizes.iconBadgeSmall / 2,
            )
        }
    }
}

@Composable
private fun RowSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        SkeletonCircle(tokens.sizes.iconBadge, shimmer)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            SkeletonTextLine(MaterialTheme.typography.titleSmall, ROW_TITLE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, ROW_DETAIL_LINE_WIDTH, shimmer)
        }
        SkeletonBlock(
            modifier = Modifier.width(tokens.spacing.xxl * SWITCH_WIDTH_UNITS / 2).height(tokens.sizes.iconBadgeSmall),
            shimmer = shimmer,
            cornerRadius = tokens.sizes.iconBadgeSmall / 2,
        )
    }
}

/** The error card where the list would start. No skeleton under it: that would claim content is still coming. */
@Composable
internal fun RulesErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ErrorStateCard(
        title = stringResource(R.string.rules_load_error_title),
        message = stringResource(R.string.rules_load_error_message),
        retryLabel = stringResource(R.string.rules_retry),
        onRetry = onRetry,
        isRetrying = false,
        modifier = modifier.padding(top = NotificappTheme.tokens.spacing.sm),
    )
}

/** Rules exist, but the current search/filters hide all of them. */
@Composable
internal fun NoResultsState(onClearFilters: () -> Unit, modifier: Modifier = Modifier) {
    EmptyStateMessage(
        title = stringResource(R.string.rules_no_results_title),
        message = stringResource(R.string.rules_no_results_message),
        modifier = modifier,
        icon = Icons.Default.FilterListOff,
        actionLabel = stringResource(R.string.rules_clear_filters),
        onAction = onClearFilters,
    )
}
