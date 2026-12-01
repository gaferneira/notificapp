package dev.gaferneira.notificapp.core.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import kotlinx.coroutines.launch

/**
 * True while the user has no rules yet. The app shell provides it, and [MainBottomNav] then points an
 * arrow at its create button on every tab. It defaults to false, so previews and screen tests that
 * render the bar without the shell never show the arrow.
 */
val LocalShowCreateHint = compositionLocalOf { false }

private const val BOUNCES = 3
private const val FADE_IN_MS = 250
private const val BOUNCE_HALF_MS = 380

/**
 * Decorative down arrow above the create button. It fades in, bounces [BOUNCES] times and then
 * settles, so it catches the eye on each tab without looping forever. Every tab draws its own
 * bottom bar, so switching tabs plays it again. It is hidden from screen readers; the create
 * button keeps its own description. With system animations off, it appears at rest.
 */
@Composable
internal fun CreateButtonArrow(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val alpha = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(FADE_IN_MS)) }
        val bounceHeight = tokens.spacing.sm.value
        repeat(BOUNCES) {
            lift.animateTo(-bounceHeight, tween(BOUNCE_HALF_MS, easing = FastOutSlowInEasing))
            lift.animateTo(0f, tween(BOUNCE_HALF_MS, easing = FastOutSlowInEasing))
        }
    }
    Icon(
        imageVector = Icons.Rounded.ArrowDownward,
        contentDescription = null,
        tint = tokens.colors.accent,
        modifier = modifier
            .clearAndSetSemantics {}
            .graphicsLayer {
                this.alpha = alpha.value
                translationY = lift.value * density
            },
    )
}
