package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * A toned status row with a switch: a circular [icon] badge, a [title] coloured by [tone], a
 * [subtitle] and a switch. The whole row is one toggleable target (role switch, 48dp minimum
 * height); the switch itself is display-only. The switch is green when [checked] and amber when
 * not, independent of [tone] (which only colours the badge and title).
 */
@Composable
fun StatusToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tone: StatusPillTone = StatusPillTone.Neutral,
) {
    val tokens = NotificappTheme.tokens
    val colors = tokens.colors
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (tone) {
        StatusPillTone.Error -> scheme.errorContainer to scheme.onErrorContainer
        StatusPillTone.Warning -> colors.warningContainer to colors.onWarningContainer
        StatusPillTone.Positive -> colors.successContainer to colors.onSuccessContainer
        StatusPillTone.Neutral -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = tokens.sizes.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
    ) {
        Box(
            modifier = Modifier.size(tokens.sizes.minTouchTarget).background(container, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = content)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.success,
                checkedThumbColor = scheme.onPrimary,
                checkedBorderColor = colors.success,
                uncheckedTrackColor = colors.warningContainer,
                uncheckedThumbColor = colors.warning,
                uncheckedBorderColor = colors.warning,
            ),
        )
    }
}

@Composable
private fun StatusToggleRowPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            StatusToggleRow(
                icon = Icons.Default.CheckCircle,
                title = "Active",
                subtitle = "3 apps monitored",
                tone = StatusPillTone.Positive,
                checked = true,
                onCheckedChange = {},
            )
            StatusToggleRow(
                icon = Icons.Default.PauseCircle,
                title = "Paused",
                tone = StatusPillTone.Warning,
                checked = false,
                onCheckedChange = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun StatusToggleRowPreview() = StatusToggleRowPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatusToggleRowPreviewDark() = StatusToggleRowPreviewContent()
