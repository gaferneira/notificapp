package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.style.MutableStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappStyles
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * The app icon's indigo gradient as a container: a screen's single headline element (ADR 017).
 * Content defaults to the on-brand (white) color; size changes animate.
 */
@Composable
fun BrandHeroContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = NotificappTheme.tokens
    val styleState = remember { MutableStyleState(null) }
    CompositionLocalProvider(LocalContentColor provides tokens.colors.onBrand) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .styleable(styleState, NotificappStyles.brandHeroStyle)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg),
            content = content,
        )
    }
}

@Composable
private fun BrandHeroContainerPreviewContent() {
    NotificappTheme {
        BrandHeroContainer(modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg)) {
            Text("Monitoring active", style = MaterialTheme.typography.titleLarge)
            Text("12 apps · 8 rules", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BrandHeroContainerPreview() = BrandHeroContainerPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BrandHeroContainerPreviewDark() = BrandHeroContainerPreviewContent()
