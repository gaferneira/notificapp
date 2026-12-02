package dev.gaferneira.notificapp.features.appselection.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import dev.gaferneira.notificapp.core.designsystem.component.ErrorStateCard
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.ShimmerState
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonCircle
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import kotlinx.coroutines.delay

/** Fast loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val SKELETON_ROWS = 7

// Placeholder line widths, as fractions of the available width.
private const val ROW_TITLE_LINE_WIDTH = 0.5f
private const val ROW_DETAIL_LINE_WIDTH = 0.3f

/**
 * Layout-matched skeleton: one grouped card of app rows, lit by a single shimmer sweep. The loading
 * description is announced at once; the blocks appear only after [SKELETON_DELAY_MS].
 */
@Composable
internal fun AppSelectionLoading(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.app_selection_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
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
            .heightIn(min = tokens.sizes.minTouchTarget + tokens.spacing.md)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        SkeletonCircle(tokens.sizes.iconBadge, shimmer)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            SkeletonTextLine(MaterialTheme.typography.titleSmall, ROW_TITLE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, ROW_DETAIL_LINE_WIDTH, shimmer)
        }
        SkeletonBlock(
            modifier = Modifier.width(tokens.sizes.icon).heightIn(min = tokens.sizes.icon),
            shimmer = shimmer,
            cornerRadius = tokens.spacing.xs,
        )
    }
}

/** The error card where the list would start; its message is the failure the ViewModel reported. */
@Composable
internal fun AppSelectionError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        ErrorStateCard(
            title = stringResource(R.string.app_selection_error_title),
            message = message,
            retryLabel = stringResource(R.string.app_selection_retry),
            onRetry = onRetry,
            isRetrying = false,
            modifier = Modifier.padding(top = NotificappTheme.tokens.spacing.sm),
        )
    }
}
