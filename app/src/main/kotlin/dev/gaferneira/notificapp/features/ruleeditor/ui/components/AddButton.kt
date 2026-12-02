package dev.gaferneira.notificapp.features.ruleeditor.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * Full-width button for adding items in the rule editor ("+ Add condition", "+ Add action"). It
 * uses the accent colors of the create action ([dev.gaferneira.notificapp.core.designsystem.component.AccentActionButton])
 * in a tonal container, so every "add" affordance of the app reads the same.
 */
@Composable
fun AddButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val tokens = NotificappTheme.tokens
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = tokens.sizes.minTouchTarget),
        shape = RoundedCornerShape(tokens.radius.tile),
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.colors.accentContainer,
            contentColor = tokens.colors.onAccentContainer,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = tokens.elevation.none,
            pressedElevation = tokens.elevation.none,
            focusedElevation = tokens.elevation.none,
            hoveredElevation = tokens.elevation.none,
        ),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(tokens.sizes.iconSmall),
            )
            Spacer(modifier = Modifier.width(tokens.spacing.sm))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AddButtonPreview() {
    NotificappTheme {
        AddButton(
            text = "Add action",
            onClick = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AddButtonPreviewDark() {
    NotificappTheme {
        AddButton(
            text = "Add action",
            onClick = {},
            modifier = Modifier.padding(NotificappTheme.tokens.spacing.lg),
        )
    }
}
