package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
private const val ROW_TITLE_LINE_WIDTH = 0.5f
private const val ROW_VALUE_LINE_WIDTH = 0.35f
private const val ROW_DETAIL_LINE_WIDTH = 0.8f

/**
 * Layout-matched skeleton: a day header and a grouped card of record rows, lit by one shimmer sweep.
 * The loading description is announced at once; the blocks appear only after [SKELETON_DELAY_MS] so fast
 * loads don't flash.
 */
@Composable
internal fun DataLoadingState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.data_loading_description)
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
            GroupedListCard(items = List(SKELETON_ROWS) { it }) { RecordSkeleton(shimmer) }
        }
    }
}

@Composable
private fun RecordSkeleton(shimmer: ShimmerState) {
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
            SkeletonTextLine(MaterialTheme.typography.titleMedium, ROW_VALUE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, ROW_DETAIL_LINE_WIDTH, shimmer)
        }
    }
}

/** The error card where the list would start. No skeleton under it: that would claim content is still coming. */
@Composable
internal fun DataListError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ErrorStateCard(
        title = stringResource(R.string.data_list_error_title),
        message = stringResource(R.string.data_list_error_message),
        retryLabel = stringResource(R.string.data_list_error_retry),
        onRetry = onRetry,
        isRetrying = false,
        modifier = modifier.padding(top = NotificappTheme.tokens.spacing.sm),
    )
}

/** No extracted data exists at all: explains how Data fills up and links to Rules. */
@Composable
internal fun NoDataState(onGoToRules: () -> Unit, modifier: Modifier = Modifier) {
    EmptyStateMessage(
        title = stringResource(R.string.data_empty_title),
        message = stringResource(R.string.data_empty_explanation),
        modifier = modifier,
        actionLabel = stringResource(R.string.data_empty_go_to_rules),
        onAction = onGoToRules,
    )
}
