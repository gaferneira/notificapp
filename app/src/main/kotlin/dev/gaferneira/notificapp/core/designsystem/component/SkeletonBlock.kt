package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

private const val SWEEP_DURATION_MS = 1200
private const val SWEEP_DELAY_MS = 300

/** Width of the highlight band, as a fraction of the window width. */
private const val BAND_FRACTION = 0.5f

/**
 * One shimmer clock shared by every [SkeletonBlock] on a screen, so the highlight sweeps across
 * the whole layout as a single beam. Disabled (static blocks) when the system "remove animations"
 * setting is on.
 */
@Stable
class ShimmerState internal constructor(
    internal val progress: State<Float>,
    internal val enabled: Boolean,
)

@Composable
fun rememberShimmerState(): ShimmerState {
    val context = LocalContext.current
    val enabled = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    if (!enabled) return remember { ShimmerState(mutableStateOf(0f), enabled = false) }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(SWEEP_DURATION_MS, delayMillis = SWEEP_DELAY_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerProgress",
    )
    return remember(progress) { ShimmerState(progress, enabled = true) }
}

/** A shimmer that never moves: blocks drawn with it are plain static placeholders (e.g. a dimmed ghost layout). */
@Composable
fun rememberStaticShimmerState(): ShimmerState = remember { ShimmerState(mutableStateOf(0f), enabled = false) }

/**
 * A placeholder block for layout-matched loading skeletons, with a left-to-right highlight sweep
 * positioned in window coordinates (blocks sharing a [shimmer] light up as one beam). Purely
 * decorative: the caller sets a single loading description on the skeleton's container.
 */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shimmer: ShimmerState = rememberShimmerState(),
    cornerRadius: Dp = NotificappTheme.tokens.radius.tile,
) {
    val colors = NotificappTheme.tokens.colors
    val windowWidth = LocalWindowInfo.current.containerSize.width.toFloat()
    var originX by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .onGloballyPositioned { originX = it.positionInRoot().x }
            .clip(RoundedCornerShape(cornerRadius))
            .drawBehind {
                if (!shimmer.enabled) {
                    drawRect(colors.skeleton)
                    return@drawBehind
                }
                val band = windowWidth * BAND_FRACTION
                // Sweep from fully off-screen left to fully off-screen right, in window space.
                val beamStart = -band + (windowWidth + 2 * band) * shimmer.progress.value - originX
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(colors.skeleton, colors.skeletonHighlight, colors.skeleton),
                        start = Offset(beamStart, 0f),
                        end = Offset(beamStart + band, 0f),
                    ),
                )
            },
    )
}

/** A text-line placeholder as tall as [style]'s glyphs, so a skeleton matches the real type scale. */
@Composable
fun SkeletonTextLine(
    style: TextStyle,
    widthFraction: Float,
    shimmer: ShimmerState,
    modifier: Modifier = Modifier,
) {
    val height = with(LocalDensity.current) { style.fontSize.toDp() }
    SkeletonBlock(
        modifier = modifier.fillMaxWidth(widthFraction).height(height),
        shimmer = shimmer,
        cornerRadius = height / 2,
    )
}

/** A round placeholder (avatar, app icon, icon badge). */
@Composable
fun SkeletonCircle(size: Dp, shimmer: ShimmerState, modifier: Modifier = Modifier) {
    SkeletonBlock(modifier = modifier.size(size), shimmer = shimmer, cornerRadius = size / 2)
}

@Composable
private fun SkeletonBlockPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        val shimmer = rememberShimmerState()
        Column(modifier = Modifier.padding(tokens.spacing.lg), verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            SkeletonBlock(modifier = Modifier.fillMaxWidth().height(tokens.sizes.actionButton), shimmer = shimmer)
            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f).height(tokens.sizes.iconSmall), shimmer = shimmer)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SkeletonBlockPreview() = SkeletonBlockPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SkeletonBlockPreviewDark() = SkeletonBlockPreviewContent()
