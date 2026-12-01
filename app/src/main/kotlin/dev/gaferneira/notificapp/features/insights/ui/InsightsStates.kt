package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.ErrorStateCard
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import kotlinx.coroutines.delay

/** Fast Room loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L

/**
 * Layout-matched skeleton: stat strip, activity card and breakdown card, lit by one shimmer sweep.
 * The loading description is announced at once; the blocks appear only after [SKELETON_DELAY_MS].
 */
@Composable
internal fun InsightsLoadingState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.insights_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(
        modifier = modifier
            .padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.sm)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.cardGap),
    ) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            StatStripSkeleton(shimmer)
            ActivitySkeleton(shimmer)
            BreakdownSkeleton(shimmer)
        }
    }
}

/** A full-screen failure on the first load. While [isRetrying] the card stays and its button spins. */
@Composable
internal fun InsightsErrorState(onRetry: () -> Unit, isRetrying: Boolean, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier.padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.sm)) {
        ErrorStateCard(
            title = stringResource(R.string.insights_error_title),
            message = stringResource(R.string.insights_error_body),
            retryLabel = stringResource(R.string.insights_error_retry),
            onRetry = onRetry,
            isRetrying = isRetrying,
        )
    }
}
