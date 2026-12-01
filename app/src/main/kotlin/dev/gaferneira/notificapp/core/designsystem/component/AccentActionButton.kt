package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * The app's primary create action: a coral circle (the icon's notification dot) with a deep
 * indigo glyph, ~4.2:1 contrast (ADR 017). The only element in the system with a shadow.
 * Fires a confirm haptic on tap.
 */
@Composable
fun AccentActionButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Add,
) {
    val tokens = NotificappTheme.tokens
    val haptics = LocalHapticFeedback.current
    FloatingActionButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        modifier = modifier.size(tokens.sizes.actionButton),
        shape = CircleShape,
        containerColor = tokens.colors.accent,
        contentColor = tokens.colors.onAccent,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = tokens.elevation.raised,
            pressedElevation = tokens.elevation.none,
            focusedElevation = tokens.elevation.raised,
            hoveredElevation = tokens.elevation.raised,
        ),
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(tokens.sizes.icon))
    }
}

@Composable
private fun AccentActionButtonPreviewContent() {
    NotificappTheme {
        AccentActionButton(
            contentDescription = "Create rule",
            onClick = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AccentActionButtonPreview() = AccentActionButtonPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AccentActionButtonPreviewDark() = AccentActionButtonPreviewContent()
