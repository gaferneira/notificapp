package dev.gaferneira.notificapp.features.ruletrace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.EmptyStateMessage
import dev.gaferneira.notificapp.core.designsystem.component.ErrorStateCard
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.ShimmerState
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonCircle
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import kotlinx.coroutines.delay

/** Fast Room loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val TIMELINE_SKELETON_ROWS = 4

// Placeholder line widths, as fractions of the available width.
private const val VERDICT_LINE_WIDTH = 0.8f
private const val SUBTITLE_LINE_WIDTH = 0.5f
private const val HEADER_LINE_WIDTH = 0.3f
private const val STEP_TITLE_LINE_WIDTH = 0.45f
private const val STEP_DETAIL_LINE_WIDTH = 0.85f

/**
 * Layout-matched skeleton: the verdict card, a section header and the step timeline (a badge and two lines per
 * step), lit by one shimmer. The loading description is announced at once; the blocks appear only after
 * [SKELETON_DELAY_MS] so fast loads don't flash.
 */
@Composable
internal fun RuleTraceSkeleton(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.rule_trace_loading_cd)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(
        modifier = modifier
            .padding(tokens.spacing.gutter)
            .testTag(RuleTraceTestTags.SKELETON)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap),
    ) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            VerdictSkeleton(shimmer)
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
                SkeletonTextLine(MaterialTheme.typography.labelMedium, HEADER_LINE_WIDTH, shimmer)
                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)) {
                    repeat(TIMELINE_SKELETON_ROWS) { StepSkeleton(shimmer) }
                }
            }
        }
    }
}

@Composable
private fun VerdictSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    NotificappCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            SkeletonCircle(tokens.sizes.actionButton, shimmer)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                SkeletonTextLine(MaterialTheme.typography.titleMedium, VERDICT_LINE_WIDTH, shimmer)
                SkeletonTextLine(MaterialTheme.typography.bodySmall, SUBTITLE_LINE_WIDTH, shimmer)
            }
        }
    }
}

@Composable
private fun StepSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
        SkeletonCircle(tokens.sizes.iconBadgeSmall, shimmer)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            SkeletonTextLine(MaterialTheme.typography.titleSmall, STEP_TITLE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, STEP_DETAIL_LINE_WIDTH, shimmer)
        }
    }
}

/** The rule or the notification is gone: nothing to retry, so only a way back. */
@Composable
internal fun RuleTraceNotFoundState(title: String, message: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    EmptyStateMessage(
        title = title,
        message = message,
        modifier = modifier.testTag(RuleTraceTestTags.NOT_FOUND),
        icon = Icons.Filled.SearchOff,
        actionLabel = stringResource(R.string.rule_trace_go_back),
        onAction = onBack,
    )
}

/** The trace could not be built: the data may well still exist, so offer Retry. */
@Composable
internal fun RuleTraceErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ErrorStateCard(
        title = stringResource(R.string.rule_trace_error_title),
        message = stringResource(R.string.rule_trace_error_message),
        retryLabel = stringResource(R.string.rule_trace_retry),
        onRetry = onRetry,
        isRetrying = false,
        modifier = modifier
            .padding(NotificappTheme.tokens.spacing.gutter)
            .testTag(RuleTraceTestTags.LOAD_ERROR),
    )
}
