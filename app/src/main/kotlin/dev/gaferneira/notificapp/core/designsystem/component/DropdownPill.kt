package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** The spinner's stroke, in hairline units: thin enough to read at the chevron's size. */
private const val SPINNER_STROKE_UNITS = 2

/**
 * A pill-shaped picker ("April ▾", "Weekly ▾"): the [selected] option's label plus a chevron that
 * opens a dropdown of [options]. It is a 48dp-minimum dropdown-list control whose state
 * description is the selected label. While [loading] the chevron is replaced by a small spinner of
 * the same size (a refresh in progress); the spinner announces itself as an indeterminate progress.
 */
@Composable
fun <T> DropdownPill(
    selected: T,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    loading: Boolean = false,
) {
    val tokens = NotificappTheme.tokens
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedLabel = optionLabel(selected)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = tokens.sizes.minTouchTarget)
                .clip(CircleShape)
                .background(tokens.tileContainer, CircleShape)
                .clickable(role = Role.DropdownList) { expanded = true }
                .semantics { stateDescription = selectedLabel }
                .padding(horizontal = tokens.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(tokens.sizes.iconSmall),
                )
            }
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(tokens.sizes.iconSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    strokeWidth = tokens.border.hairline * SPINNER_STROKE_UNITS,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(tokens.sizes.iconSmall),
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun DropdownPillPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            DropdownPill(selected = "7 days", options = listOf("7 days", "30 days", "All time"), optionLabel = { it }, onSelect = {})
            DropdownPill(
                selected = "Rule runs",
                options = listOf("Rule runs", "Captured"),
                optionLabel = { it },
                onSelect = {},
                leadingIcon = Icons.Outlined.Bolt,
            )
            DropdownPill(selected = "30 days", options = listOf("7 days", "30 days"), optionLabel = { it }, onSelect = {}, loading = true)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DropdownPillPreview() = DropdownPillPreviewContent()

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DropdownPillPreviewDark() = DropdownPillPreviewContent()

@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun DropdownPillPreviewLargeFont() = DropdownPillPreviewContent()
