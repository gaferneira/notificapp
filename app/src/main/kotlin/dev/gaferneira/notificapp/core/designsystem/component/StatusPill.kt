@file:Suppress("MatchingDeclarationName") // Compose component file; the composable shares the file with its small tone enum

package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.MutableStyleState
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.styleable
import androidx.compose.foundation.style.then
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappStyles
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.designsystem.theme.tokens

/** Semantic tone of a [StatusPill]; [Neutral] is the default grey look. */
enum class StatusPillTone { Neutral, Positive, Warning, Error }

private val positivePillStyle = Style { background(tokens.colors.successContainer) }
private val warningPillStyle = Style { background(tokens.colors.warningContainer) }
private val errorPillStyle = Style { background(tokens.colorScheme.errorContainer) }

/**
 * A small icon + label pill used for non-interactive status readouts (e.g. "Enabled in system
 * settings"), optionally toned ([tone]) green, amber or red, replacing the repeated `Surface(shape = RoundedCornerShape(...))` + `Row` pattern.
 */
@Composable
fun StatusPill(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    style: Style = Style,
    tone: StatusPillTone = StatusPillTone.Neutral,
) {
    val tokens = NotificappTheme.tokens
    val toneStyle = when (tone) {
        StatusPillTone.Neutral -> Style
        StatusPillTone.Positive -> positivePillStyle
        StatusPillTone.Warning -> warningPillStyle
        StatusPillTone.Error -> errorPillStyle
    }
    val contentColor = when (tone) {
        StatusPillTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        StatusPillTone.Positive -> tokens.colors.onSuccessContainer
        StatusPillTone.Warning -> tokens.colors.onWarningContainer
        StatusPillTone.Error -> MaterialTheme.colorScheme.onErrorContainer
    }
    val styleState = remember { MutableStyleState(null) }
    Row(
        modifier = modifier.styleable(styleState, NotificappStyles.statusPillStyle then toneStyle then style),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StatusPillPreview() {
    NotificappTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp)) {
            StatusPill(icon = Icons.Default.Settings, text = "Enabled")
            StatusPill(icon = Icons.Default.Settings, text = "Active", tone = StatusPillTone.Positive)
            StatusPill(icon = Icons.Default.Settings, text = "Paused", tone = StatusPillTone.Warning)
            StatusPill(icon = Icons.Default.Settings, text = "No access", tone = StatusPillTone.Error)
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatusPillPreviewDark() {
    NotificappTheme {
        StatusPill(icon = Icons.Default.Settings, text = "Enabled")
    }
}
