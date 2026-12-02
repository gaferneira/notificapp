package dev.gaferneira.notificapp.features.webhook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Language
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
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonCircle
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import kotlinx.coroutines.delay

/** Fast loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val SKELETON_ROWS = 3

// Placeholder line widths, as fractions of the available width.
private const val NAME_LINE_WIDTH = 0.45f
private const val HOST_LINE_WIDTH = 0.7f

/**
 * Layout-matched skeleton of the webhook list: one grouped card of rows, lit by a single shimmer.
 * The loading description is announced at once; the blocks appear only after [SKELETON_DELAY_MS].
 */
@Composable
internal fun WebhookListLoadingState(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.webhook_list_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            val tokens = NotificappTheme.tokens
            GroupedListCard(items = List(SKELETON_ROWS) { it }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
                ) {
                    SkeletonCircle(tokens.sizes.iconBadgeSmall, shimmer)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
                    ) {
                        SkeletonTextLine(MaterialTheme.typography.titleSmall, NAME_LINE_WIDTH, shimmer)
                        SkeletonTextLine(MaterialTheme.typography.bodySmall, HOST_LINE_WIDTH, shimmer)
                    }
                }
            }
        }
    }
}

/** First-run explainer: what a webhook is, that data leaves the device only through rules, and the add action. */
@Composable
internal fun WebhookListEmptyState(onAddClick: () -> Unit, modifier: Modifier = Modifier) {
    EmptyStateMessage(
        title = stringResource(R.string.webhook_list_empty_title),
        message = stringResource(R.string.webhook_list_empty_message),
        modifier = modifier,
        icon = Icons.Outlined.Language,
        actionLabel = stringResource(R.string.webhook_list_add),
        onAction = onAddClick,
    )
}

/** The list could not load: reassurance in place of the list (the load has no retry event). */
@Composable
internal fun WebhookListErrorState(modifier: Modifier = Modifier) {
    EmptyStateMessage(
        title = stringResource(R.string.webhook_list_error_title),
        message = stringResource(R.string.webhook_list_error_message),
        modifier = modifier,
        icon = Icons.Outlined.CloudOff,
    )
}
