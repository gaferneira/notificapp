package dev.gaferneira.notificapp.core.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.InlineGlyphHint
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** "Or tap (+) anytime to create a rule your way", with a miniature of the coral create button inline. */
@Composable
fun CreateButtonHint(modifier: Modifier = Modifier) {
    InlineGlyphHint(
        template = stringResource(R.string.home_create_hint),
        contentDescription = stringResource(R.string.home_create_hint_a11y),
        modifier = modifier.padding(top = NotificappTheme.tokens.spacing.xs),
    )
}
