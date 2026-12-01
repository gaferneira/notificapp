package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * A rounded, determinate progress track (e.g. "2 of 4 setup steps"). [progress] is clamped to
 * 0..1 and animates between values. Callers describe the progress in nearby text; Material's
 * indicator already exposes progress semantics.
 */
@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val animated by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "progress")
    LinearProgressIndicator(
        progress = { animated },
        modifier = modifier
            .fillMaxWidth()
            .height(tokens.sizes.indicatorDot)
            .clip(CircleShape),
        color = tokens.colorScheme.primary,
        trackColor = tokens.colors.tile,
        strokeCap = StrokeCap.Round,
        gapSize = tokens.spacing.none,
        drawStopIndicator = {},
    )
}

@Composable
private fun ProgressBarPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(
            modifier = Modifier.padding(tokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            ProgressBar(progress = 0f)
            ProgressBar(progress = 0.5f)
            ProgressBar(progress = 1f)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProgressBarPreview() = ProgressBarPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProgressBarPreviewDark() = ProgressBarPreviewContent()
