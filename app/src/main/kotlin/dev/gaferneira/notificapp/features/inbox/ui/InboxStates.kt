package dev.gaferneira.notificapp.features.inbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.NotificationsNone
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
import dev.gaferneira.notificapp.core.designsystem.component.AttentionRow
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
private const val SKELETON_ROWS = 6

// Placeholder line widths, as fractions of the available width.
private const val HEADER_LINE_WIDTH = 0.25f
private const val ROW_TITLE_LINE_WIDTH = 0.6f
private const val ROW_DETAIL_LINE_WIDTH = 0.85f

/** The trailing outcome indicator, in spacing units (xxl). */
private const val OUTCOME_WIDTH_UNITS = 2

/**
 * Layout-matched skeleton: a day header and a grouped card of compact rows, lit by one shimmer
 * sweep. The loading description is announced at once; the blocks appear only after
 * [SKELETON_DELAY_MS] so fast loads don't flash.
 */
@Composable
internal fun LoadingState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.inbox_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap),
    ) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            SkeletonTextLine(MaterialTheme.typography.labelMedium, HEADER_LINE_WIDTH, shimmer)
            GroupedListCard(items = List(SKELETON_ROWS) { it }) { RowSkeleton(shimmer) }
        }
    }
}

@Composable
private fun RowSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.minTouchTarget + tokens.spacing.xl)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        SkeletonCircle(tokens.sizes.iconBadge, shimmer)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            SkeletonTextLine(MaterialTheme.typography.titleSmall, ROW_TITLE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, ROW_DETAIL_LINE_WIDTH, shimmer)
        }
        SkeletonBlock(
            modifier = Modifier.width(tokens.spacing.xxl * OUTCOME_WIDTH_UNITS).heightIn(min = tokens.sizes.iconSmall),
            shimmer = shimmer,
            cornerRadius = tokens.sizes.iconSmall / 2,
        )
    }
}

/** The error card where the list would start. No skeleton under it: that would claim content is still coming. */
@Composable
internal fun ErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ErrorStateCard(
        title = stringResource(R.string.inbox_load_error_title),
        message = stringResource(R.string.inbox_load_error_message),
        retryLabel = stringResource(R.string.inbox_retry),
        onRetry = onRetry,
        isRetrying = false,
        modifier = modifier.padding(top = NotificappTheme.tokens.spacing.sm),
    )
}

/**
 * Nothing captured, and no filter or search to blame. Distinguishes the two possible causes: listener
 * access revoked (with a way to turn it on), versus access granted but nothing captured yet.
 */
@Composable
internal fun EmptyState(
    isNotificationListenerActive: Boolean,
    onEnableAccessClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isNotificationListenerActive) {
        EmptyStateMessage(
            title = stringResource(R.string.inbox_empty_title),
            message = stringResource(R.string.inbox_empty_message),
            modifier = modifier,
            icon = Icons.Outlined.NotificationsNone,
        )
    } else {
        EmptyStateMessage(
            title = stringResource(R.string.inbox_empty_no_access_title),
            message = stringResource(R.string.inbox_empty_no_access_message),
            modifier = modifier,
            icon = Icons.Default.NotificationsOff,
            actionLabel = stringResource(R.string.inbox_empty_enable_access),
            onAction = onEnableAccessClick,
        )
    }
}

/** One skeleton row under the list while the next page loads. */
@Composable
internal fun AppendLoading(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.inbox_loading_description)
    val shimmer = rememberShimmerState()
    GroupedListCard(
        items = listOf(0),
        modifier = modifier
            .padding(top = tokens.spacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) { RowSkeleton(shimmer) }
}

/** The next page failed: one tappable row, so the notifications already shown stay put. */
@Composable
internal fun AppendError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    AttentionRow(
        text = stringResource(R.string.inbox_load_more_error),
        onClick = onRetry,
        modifier = modifier.padding(top = NotificappTheme.tokens.spacing.sm),
    )
}
