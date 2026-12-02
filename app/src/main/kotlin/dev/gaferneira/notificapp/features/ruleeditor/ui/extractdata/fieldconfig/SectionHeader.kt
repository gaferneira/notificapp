package dev.gaferneira.notificapp.features.ruleeditor.ui.extractdata.fieldconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Small labeled header used at the top of each extraction method's configuration UI.
 */
@Composable
fun SectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NotificappTheme.tokens.colorScheme.primary,
            modifier = Modifier.padding(vertical = NotificappTheme.tokens.spacing.xs),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = NotificappTheme.tokens.colors.textPrimary,
        )
    }
}
