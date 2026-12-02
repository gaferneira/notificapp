package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

private const val DISABLED_ALPHA = 0.38f

/**
 * Color family of a selected [QuickFilterChip]. Use a different tone for each filter group sharing a
 * row, so groups read as distinct: [Primary] is the default, [Accent] is the secondary group.
 */
enum class QuickFilterChipTone { Primary, Accent }

/**
 * A compact pill used as a quick filter. [selected] fills it with the primary container and
 * bolds the label, so state never relies on color alone. An optional [count] follows the label;
 * [showDismissIcon] adds a trailing close glyph for chips whose tap removes them. The chip keeps a
 * 48dp touch target around its slimmer visual pill. [role] says how the chip behaves to screen
 * readers (radio for single-select groups, checkbox for toggles, button for dismissible chips).
 * A chip that is not [enabled] is dimmed and ignores taps. [tone] picks the selected color family.
 */
@Composable
fun QuickFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    showDismissIcon: Boolean = false,
    role: Role = Role.Checkbox,
    enabled: Boolean = true,
    tone: QuickFilterChipTone = QuickFilterChipTone.Primary,
) {
    val tokens = NotificappTheme.tokens
    val accent = tone == QuickFilterChipTone.Accent
    val selectedContent = if (accent) tokens.colors.onAccentContainer else tokens.colorScheme.onPrimaryContainer
    val selectedContainer = if (accent) tokens.colors.accentContainer else tokens.colorScheme.primaryContainer
    val selectedBorder = if (accent) tokens.colors.accent else tokens.colorScheme.primary
    val contentColor = if (selected) selectedContent else tokens.colors.textSecondary
    val containerColor = if (selected) selectedContainer else tokens.colors.card
    // Unselected accent chips keep an accent outline, so the group stays distinct before any is picked.
    val borderColor = if (selected || accent) selectedBorder else tokens.colors.hairline
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = tokens.sizes.iconBadgeSmall)
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .border(BorderStroke(tokens.border.hairline, borderColor), CircleShape)
            .selectable(selected = selected, enabled = enabled, role = role, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) contentColor else tokens.colors.textMuted,
                maxLines = 1,
            )
        }
        if (showDismissIcon) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(tokens.sizes.iconSmall - tokens.spacing.xs),
            )
        }
    }
}

@Composable
private fun QuickFilterChipPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm), modifier = Modifier.padding(tokens.spacing.lg)) {
            Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                QuickFilterChip(label = "All", count = 12, selected = true, onClick = {})
                QuickFilterChip(label = "Dry run", count = 2, selected = false, onClick = {})
                QuickFilterChip(label = "2 apps", selected = true, onClick = {}, showDismissIcon = true, role = Role.Button)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                QuickFilterChip(label = "Banking", count = 4, selected = true, onClick = {}, tone = QuickFilterChipTone.Accent)
                QuickFilterChip(label = "Social", count = 3, selected = false, onClick = {}, tone = QuickFilterChipTone.Accent)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun QuickFilterChipPreview() = QuickFilterChipPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun QuickFilterChipPreviewDark() = QuickFilterChipPreviewContent()

@Preview(showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun QuickFilterChipPreviewLargeFont() = QuickFilterChipPreviewContent()
