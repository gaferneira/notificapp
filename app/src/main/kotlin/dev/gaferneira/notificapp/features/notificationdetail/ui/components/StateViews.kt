package dev.gaferneira.notificapp.features.notificationdetail.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.ShimmerState
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonCircle
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.notificationdetail.ui.NotificationDetailTestTags
import kotlinx.coroutines.delay

/** Fast Room loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val RULE_ROWS = 2

// Placeholder line widths, as fractions of the available width.
private const val APP_LINE_WIDTH = 0.4f
private const val TIME_LINE_WIDTH = 0.3f
private const val TITLE_LINE_WIDTH = 0.7f
private const val TEXT_LINE_WIDTH = 0.95f
private const val TEXT_SHORT_LINE_WIDTH = 0.6f
private const val SUMMARY_LINE_WIDTH = 0.65f
private const val HEADER_LINE_WIDTH = 0.35f
private const val ROW_TITLE_LINE_WIDTH = 0.5f
private const val ROW_DETAIL_LINE_WIDTH = 0.8f

/** The action chip placeholder is a little wider than a touch target: three spacing units. */
private const val CHIP_WIDTH_UNITS = 3

/**
 * Layout-matched skeleton of the loaded screen: the notification card, the outcome summary and a grouped card of
 * rule rows, lit by one shimmer. The loading description is announced at once; the blocks appear only after
 * [SKELETON_DELAY_MS] so fast loads don't flash.
 */
@Composable
internal fun NotificationDetailSkeleton(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.notification_detail_loading_cd)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(
        modifier = modifier
            .padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.lg)
            .testTag(NotificationDetailTestTags.SKELETON)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap),
    ) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap)) {
                HeaderSkeleton(shimmer)
                SummarySkeleton(shimmer)
            }
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
                SkeletonTextLine(MaterialTheme.typography.labelMedium, HEADER_LINE_WIDTH, shimmer)
                RuleRowsSkeleton(shimmer)
            }
        }
    }
}

@Composable
private fun HeaderSkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    NotificappCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            SkeletonCircle(tokens.sizes.appIcon, shimmer)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                SkeletonTextLine(MaterialTheme.typography.titleSmall, APP_LINE_WIDTH, shimmer)
                SkeletonTextLine(MaterialTheme.typography.labelMedium, TIME_LINE_WIDTH, shimmer)
            }
        }
        Column(modifier = Modifier.padding(top = tokens.spacing.md), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            SkeletonTextLine(MaterialTheme.typography.titleMedium, TITLE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodyMedium, TEXT_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodyMedium, TEXT_SHORT_LINE_WIDTH, shimmer)
        }
    }
}

@Composable
private fun SummarySkeleton(shimmer: ShimmerState) {
    val tokens = NotificappTheme.tokens
    NotificappCard {
        SkeletonTextLine(MaterialTheme.typography.titleMedium, SUMMARY_LINE_WIDTH, shimmer)
        Row(modifier = Modifier.padding(top = tokens.spacing.md), horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            repeat(2) {
                SkeletonBlock(
                    modifier = Modifier.width(tokens.spacing.xxl * CHIP_WIDTH_UNITS).height(tokens.sizes.iconBadgeSmall),
                    shimmer = shimmer,
                    cornerRadius = tokens.sizes.iconBadgeSmall / 2,
                )
            }
        }
    }
}

/** Two placeholder rows in a grouped card, shaped like the "Rules that ran" / "didn't run" rows. */
@Composable
internal fun RuleRowsSkeleton(shimmer: ShimmerState, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    GroupedListCard(items = List(RULE_ROWS) { it }, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(tokens.spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
        ) {
            SkeletonTextLine(MaterialTheme.typography.bodyMedium, ROW_TITLE_LINE_WIDTH, shimmer)
            SkeletonTextLine(MaterialTheme.typography.bodySmall, ROW_DETAIL_LINE_WIDTH, shimmer)
        }
    }
}

/** The notification is gone (never existed, or removed while open): nothing to retry, so only a way back. */
@Composable
internal fun NotificationGoneState(onGoBack: () -> Unit, modifier: Modifier = Modifier) {
    EmptyStateMessage(
        title = stringResource(R.string.notification_detail_gone_title),
        message = stringResource(R.string.notification_detail_gone_message),
        modifier = modifier.testTag(NotificationDetailTestTags.GONE),
        icon = Icons.Filled.SearchOff,
        actionLabel = stringResource(R.string.notification_detail_go_back),
        onAction = onGoBack,
    )
}

/** Reading from storage failed: the data may well still exist, so offer Retry. */
@Composable
internal fun NotificationLoadErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ErrorStateCard(
        title = stringResource(R.string.notification_detail_error_title),
        message = stringResource(R.string.notification_detail_error_message),
        retryLabel = stringResource(R.string.notification_detail_retry),
        onRetry = onRetry,
        isRetrying = false,
        modifier = modifier
            .padding(NotificappTheme.tokens.spacing.gutter)
            .testTag(NotificationDetailTestTags.LOAD_ERROR),
    )
}
