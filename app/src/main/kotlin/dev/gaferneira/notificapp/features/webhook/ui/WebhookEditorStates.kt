package dev.gaferneira.notificapp.features.webhook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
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
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonBlock
import dev.gaferneira.notificapp.core.designsystem.component.SkeletonTextLine
import dev.gaferneira.notificapp.core.designsystem.component.rememberShimmerState
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens
import kotlinx.coroutines.delay

/** Fast loads finish before this, so the skeleton never flashes for a frame or two. */
private const val SKELETON_DELAY_MS = 150L
private const val SKELETON_FIELDS = 3
private const val HEADER_LINE_WIDTH = 0.3f

/** Layout-matched skeleton of the editor while an existing webhook loads: a section header over a card of fields. */
@Composable
internal fun WebhookEditorLoadingState(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val description = stringResource(R.string.webhook_editor_loading_description)
    var showBlocks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        showBlocks = true
    }
    Column(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description }) {
        if (showBlocks) {
            val shimmer = rememberShimmerState()
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap)) {
                SkeletonTextLine(MaterialTheme.typography.labelMedium, HEADER_LINE_WIDTH, shimmer)
                NotificappCard {
                    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                        repeat(SKELETON_FIELDS) {
                            SkeletonBlock(
                                modifier = Modifier.fillMaxWidth().height(tokens.sizes.actionButton),
                                shimmer = shimmer,
                            )
                        }
                    }
                }
            }
        }
    }
}
