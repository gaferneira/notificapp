package dev.gaferneira.notificapp.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme

/**
 * Only the inner 72dp of an adaptive icon's 108dp layers is visible inside the launcher mask, so
 * the layers are scaled up by 108/72 to show exactly what the launcher shows.
 */
private const val ADAPTIVE_ICON_VISIBLE_SCALE = 108f / 72f

/**
 * The Notificapp brand mark: the launcher icon's own background and foreground layers, clipped to
 * a circle. Rendering the real adaptive-icon layers keeps in-app branding in sync with the
 * launcher icon (`painterResource` can't load the `mipmap-anydpi` adaptive icon itself).
 *
 * Purely decorative: pair it with the app name text, which carries the semantics.
 */
@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val layerModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = ADAPTIVE_ICON_VISIBLE_SCALE
            scaleY = ADAPTIVE_ICON_VISIBLE_SCALE
        }
    Box(modifier = modifier.size(size).clip(CircleShape)) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = layerModifier,
        )
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = layerModifier,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppLogoPreview() {
    NotificappTheme(dynamicColor = false) {
        AppLogo(size = 64.dp)
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AppLogoPreviewDark() {
    NotificappTheme(dynamicColor = false) {
        AppLogo(size = 64.dp)
    }
}
