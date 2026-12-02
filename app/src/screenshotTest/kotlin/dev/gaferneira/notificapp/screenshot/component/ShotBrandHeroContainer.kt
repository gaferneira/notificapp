@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.BrandHeroContainer
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark

@PreviewTest
@LightDark
@Composable
fun ShotBrandHeroContainer() = BrandHeroContainerPreview()

@Composable
private fun BrandHeroContainerPreviewContent() {
    NotificappTheme {
        BrandHeroContainer(modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg)) {
            Text("Monitoring active", style = MaterialTheme.typography.titleLarge)
            Text("12 apps · 8 rules", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BrandHeroContainerPreview() = BrandHeroContainerPreviewContent()

@Composable
private fun BrandHeroContainerPreviewDark() = BrandHeroContainerPreviewContent()
